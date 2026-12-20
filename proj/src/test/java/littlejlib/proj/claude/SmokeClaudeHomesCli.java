package littlejlib.proj.claude;

import module java.base;

/**
 * Sessions of a second Claude home, seen from outside: every check starts proj as its own process, with a made-up
 * user.home, because CLAUDE_CONFIG_DIR is an environment variable. Uses nothing of proj's own classes, so it also
 * runs against an older build (put that build's classes first on the class path), where it has to fail.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.claude.SmokeClaudeHomesCli" -Dexec.classpathScope=test
 */
public class SmokeClaudeHomesCli {

    static final String
            FIRST = "aaaaaaaa-1111-2222-3333-444444444444",
            SECOND = "bbbbbbbb-1111-2222-3333-444444444444",
            PLAIN = "cccccccc-1111-2222-3333-444444444444",
            NOWHERE = "dddddddd-1111-2222-3333-444444444444";

    record Run(int code, String out, String err) {
        boolean says(String s) { return out.contains(s) || err.contains(s); }
    }

    static Path user, project, standard, work, homes;
    static int failures;

    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("claudehomes").toRealPath();
        user = Files.createDirectories(root.resolve("user"));
        standard = user.resolve(".claude");
        homes = root.resolve("homes");
        work = homes.resolve("work");
        project = root.resolve("code").resolve("billing");
        Files.createDirectories(project.resolve("prp"));
        Files.createDirectories(homes.resolve("not-a-home"));
        Files.writeString(project.resolve("prp").resolve("000100-csv_export.md"), "# csv export\n");

        oldWay();
        environment();
        setting();
        twoCopies();
        running();
        claims();
        index();
        resume();
        ownPrompt();
        System.out.println(failures == 0 ? "ok" : failures + " FAILED");
        System.exit(failures == 0 ? 0 : 1);
    }

    static void oldWay() throws Exception {
        var file = transcript(standard, PLAIN, "export the ledger as plain csv files", 0);
        var byId = proj(null, PLAIN, "prp", "logs", "1", "--dry-run");
        check("nothing set: the session of this process, from ~/.claude", byId.code == 0 && byId.out.contains(file.toString()), byId);
        var newest = proj(null, null, "prp", "logs", "1", "--dry-run");
        check("nothing set, no session id: the newest of this directory", newest.code == 0 && newest.out.contains(file.toString()), newest);
    }

    static void environment() throws Exception {
        var file = transcript(work, FIRST, "write the invoice exporter with a header row", 0);
        var logs = proj(work, FIRST, "prp", "logs", "1", "--dry-run");
        check("CLAUDE_CONFIG_DIR: prp logs finds its own session", logs.code == 0 && logs.out.contains(file.toString()), logs);
        var newest = proj(work, null, "prp", "logs", "1", "--dry-run");
        check("CLAUDE_CONFIG_DIR, no session id: the newest of this directory over both homes", newest.code == 0 && newest.out.contains(file.toString()), newest);
        var told = proj(work, FIRST, "prp", "instructions", "1", "--dry-run");
        check("CLAUDE_CONFIG_DIR: prp instructions collects from it", told.out.contains("write the invoice exporter with a header row"), told);
        var old = proj(work, PLAIN, "prp", "logs", "1", "--dry-run");
        check("CLAUDE_CONFIG_DIR: a session of ~/.claude is found as well", old.code == 0 && old.out.contains(standard.toString()), old);
        var none = proj(work, NOWHERE, "prp", "logs", "1", "--dry-run");
        check("not found: exit 4, and both folders are named", none.code == 4 && none.err.contains(work.resolve("projects").toString())
                && none.err.contains(standard.resolve("projects").toString()), none);
        var nothing = proj(work, NOWHERE, "prp", "instructions", "1", "--dry-run");
        check("instructions, not found: both folders are named", nothing.code == 4 && nothing.err.contains(work.resolve("projects").toString())
                && nothing.err.contains(standard.resolve("projects").toString()), nothing);
    }

    static void setting() throws Exception {
        settings();
        var unknown = proj(null, FIRST, "prp", "logs", "1", "--dry-run");
        check("without the variable or the setting it stays unfound", unknown.code == 4, unknown);
        var added = proj(null, null, "config", "add", "claudeHomes", work.toString());
        check("config add claudeHomes", added.code == 0, added);
        var listed = proj(null, FIRST, "prp", "logs", "1", "--dry-run");
        check("a folder of the setting", listed.code == 0 && listed.out.contains(work.toString()), listed);
        settings(homes + File.separator + "*", homes.resolve("missing").toString(), work.toString());
        var star = proj(null, FIRST, "prp", "logs", "1", "--dry-run");
        check("an entry ending in *", star.code == 0 && star.out.contains(work.toString()), star);
        var none = proj(null, NOWHERE, "prp", "logs", "1", "--dry-run");
        check("missing folders, folders without projects and a home named twice are dropped", count(none.err, work.toString()) == 1
                && !none.err.contains("missing") && !none.err.contains("not-a-home"), none);
        var note = proj(null, FIRST, "prp", "note", "1", "the header row is written");
        var recall = proj(null, SECOND, "prp", "recall", "1");
        check("prp recall replays the session of the other home", note.code == 0 && recall.out.contains("write the invoice exporter with a header row"), recall);
        proj(null, NOWHERE, "prp", "note", "1", "a later session that left no transcript");
        var lost = proj(null, SECOND, "prp", "recall", "1");
        check("prp recall says when the latest session has no transcript", lost.out.contains(NOWHERE) && lost.out.contains("not found"), lost);
    }

    static void twoCopies() throws Exception {
        var there = transcript(work, SECOND, "round every amount to two decimals", 60);
        var here = transcript(standard, SECOND, "round every amount", 600);
        var logs = proj(null, SECOND, "prp", "logs", "1", "--dry-run");
        check("one id in two homes: the newest file wins", logs.code == 0 && logs.out.contains(there.toString()), logs);
        check("one id in two homes: it says which", logs.err.contains("2 transcripts") && logs.err.contains(there.toString()), logs);
        age(here, 0);
        var swapped = proj(null, SECOND, "prp", "logs", "1", "--dry-run");
        check("the same when the other one is the newer", swapped.code == 0 && swapped.out.contains(here.toString()), swapped);
        Files.delete(here);
    }

    /** This test's own process plays the running claude: the registry names its pid and its start time. */
    static void running() throws Exception {
        var started = ProcessHandle.current().info().startInstant().orElseThrow().toEpochMilli();
        Files.createDirectories(work.resolve("sessions"));
        Files.writeString(work.resolve("sessions").resolve("1.json"), "{\"pid\":" + ProcessHandle.current().pid() + ",\"procStart\":\""
                + (started + 11_644_473_600_000L) * 10_000 + "\",\"sessionId\":\"" + FIRST + "\",\"name\":\"billing-1-exporter\",\"status\":\"idle\",\"cwd\":\""
                + project.toString().replace("\\", "\\\\") + "\",\"updatedAt\":" + System.currentTimeMillis() + "}");
        var ls = proj(null, null, "hib", "ls", "--json");
        check("hib ls lists a conversation of the other home, with its turns", ls.out.contains("billing-1-exporter") && ls.out.contains("\"turns\": \"1\""), ls);
    }

    /** With no transcript found a claim counts as live for hours; with one that is quiet, it does not. */
    static void claims() throws Exception {
        age(work.resolve("projects").resolve(encoded()).resolve(FIRST + ".jsonl"), 2 * 3600);
        proj(null, FIRST, "prp", "plan", "add", "rename the columns", "--uses", "git:billing");
        proj(null, SECOND, "prp", "plan", "add", "sort the rows", "--uses", "git:billing");
        var first = proj(null, FIRST, "prp", "plan", "set", "1", "-s", "doing");
        var second = proj(null, SECOND, "prp", "plan", "set", "2", "-s", "doing");
        check("a claim of a session in the other home is judged by its transcript", first.code == 0 && second.code == 0, second);
    }

    static void index() throws Exception {
        transcript(standard, SECOND, "this older copy speaks of zebras", 6000);
        var indexed = proj(null, null, "cct", "index", "--quiet");
        var found = proj(null, null, "cct", "find", "invoice exporter");
        check("the search index covers the other home", indexed.code == 0 && found.code == 0 && found.out.contains(FIRST), found);
        check("the resume command it prints sets that home", found.out.contains("CLAUDE_CONFIG_DIR=" + (windows() ? "" : "'") + work), found);
        var stale = proj(null, null, "cct", "find", "zebras");
        check("of two copies only the newest is indexed", stale.out.contains("no sessions matched") && stale.err.contains(work.toString()), stale);
        transcript(standard, SECOND, "this newer copy speaks of giraffes", 0);
        proj(null, null, "cct", "index", "--quiet");
        var moved = proj(null, null, "cct", "find", "giraffes");
        var before = proj(null, null, "cct", "find", "two decimals");
        check("a copy that became the newer one replaces the other", moved.out.contains(SECOND) && before.out.contains("no sessions matched"), moved);
        settings();
        proj(null, null, "cct", "index", "--quiet");
        var kept = proj(null, null, "cct", "find", "invoice exporter");
        check("a pass that does not know the other home keeps its sessions", kept.out.contains(FIRST), kept);
        settings(work.toString());
    }

    static void resume() throws Exception {
        proj(null, null, "prp", "resume", "1", "--remember", FIRST);
        var there = proj(null, null, "prp", "resume", "1", "--session", FIRST, "--print");
        check("prp resume sets the home of the conversation", there.out.contains("CLAUDE_CONFIG_DIR=" + (windows() ? "" : "'") + work) && there.out.contains("--resume " + FIRST), there);
        proj(null, null, "prp", "resume", "1", "--remember", PLAIN);
        var here = proj(null, null, "prp", "resume", "1", "--session", PLAIN, "--print");
        check("and leaves an ordinary one as it was", here.out.contains("--resume " + PLAIN) && !here.out.contains("CLAUDE_CONFIG_DIR"), here);
    }

    static void ownPrompt() throws Exception {
        var installed = proj(work, null, "claude", "install");
        check("claude install writes into the caller's home", installed.code == 0 && Files.isRegularFile(work.resolve("proj.md"))
                && installed.out.contains(work.resolve("proj.md").toString()), installed);
        check("and into no other", !Files.exists(standard.resolve("proj.md")), installed);
        proj(null, null, "claude", "install");
        check("without the variable: ~/.claude", Files.isRegularFile(standard.resolve("proj.md")), installed);
    }

    static Run proj(Path configDir, String session, String... args) throws Exception {
        var command = new ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "--enable-native-access=ALL-UNNAMED",
                "-Duser.home=" + user, "-cp", System.getProperty("java.class.path"), "littlejlib.proj.Main"));
        command.addAll(List.of(args));
        var out = Files.createTempFile("out", ".txt");
        var err = Files.createTempFile("err", ".txt");
        var pb = new ProcessBuilder(command).directory(project.toFile()).redirectOutput(out.toFile()).redirectError(err.toFile())
                .redirectInput(ProcessBuilder.Redirect.from(Files.createTempFile("in", ".txt").toFile()));
        var env = pb.environment();
        env.keySet().removeIf(k -> k.startsWith("CLAUDE"));
        if (configDir != null) env.put("CLAUDE_CONFIG_DIR", configDir.toString());
        if (session != null) env.put("CLAUDE_CODE_SESSION_ID", session);
        var p = pb.start();
        if (!p.waitFor(60, TimeUnit.SECONDS)) p.destroyForcibly().waitFor();
        return new Run(p.exitValue(), Files.readString(out), Files.readString(err));
    }

    static Path transcript(Path home, String id, String said, long secondsOld) throws IOException {
        var dir = Files.createDirectories(home.resolve("projects").resolve(encoded()));
        var common = "\"sessionId\":\"" + id + "\",\"cwd\":\"" + project.toString().replace("\\", "\\\\") + "\",\"timestamp\":\"2026-11-21T08:00:0";
        var f = Files.write(dir.resolve(id + ".jsonl"), List.of(
                "{\"type\":\"user\",\"promptSource\":\"typed\",\"uuid\":\"u1\"," + common + "1Z\",\"message\":{\"role\":\"user\",\"content\":\"" + said + "\"}}",
                "{\"type\":\"assistant\",\"uuid\":\"a1\"," + common + "2Z\",\"message\":{\"role\":\"assistant\",\"content\":[{\"type\":\"text\",\"text\":\"done\"}]}}"));
        age(f, secondsOld);
        return f;
    }

    static void age(Path f, long seconds) throws IOException {
        Files.setLastModifiedTime(f, FileTime.from(Instant.now().minusSeconds(seconds)));
    }

    static void settings(String... claudeHomes) throws IOException {
        var f = user.resolve("littlejlib").resolve("proj").resolve("Settings.toml");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "codebase.primary = ['" + project.getParent() + "']\n" + (claudeHomes.length == 0 ? ""
                : "claudeHomes = ['" + String.join("', '", claudeHomes) + "']\n"));
    }

    static String encoded() {
        return project.toString().replaceAll("[^A-Za-z0-9]", "-");
    }

    static boolean windows() {
        return File.separatorChar == '\\';
    }

    static int count(String s, String part) {
        return (s.length() - s.replace(part, "").length()) / part.length();
    }

    static void check(String what, boolean ok, Run r) {
        System.out.println((ok ? "ok    " : "FAIL  ") + what);
        if (ok) return;
        failures++;
        System.out.println("        exit " + r.code + "\n        out " + r.out.strip().replace("\n", "\n            ")
                + "\n        err " + r.err.strip().replace("\n", "\n            "));
    }
}
