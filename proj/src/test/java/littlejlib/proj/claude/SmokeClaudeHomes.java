package littlejlib.proj.claude;

import module java.base;

import com.google.gson.Gson;
import littlejlib.proj.cct.action.ShellKind;
import littlejlib.proj.daemon.Request;

/**
 * The list of Claude homes, and the daemon's side of it: a request is answered with the caller's CLAUDE_CONFIG_DIR.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.claude.SmokeClaudeHomes" -Dexec.classpathScope=test
 */
public class SmokeClaudeHomes {

    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("homes").toRealPath();
        var user = root.resolve("user");
        System.setProperty("user.home", user.toString());
        var standard = Files.createDirectories(user.resolve(".claude"));
        var one = home(root.resolve("many").resolve("one"));
        var two = home(root.resolve("many").resolve("two"));
        Files.createDirectories(root.resolve("many").resolve("empty"));

        check(asCaller(null).equals(List.of(standard)), "nothing set: ~/.claude alone, " + asCaller(null));
        check(asCaller(two.toString()).equals(List.of(two, standard)), "the caller's first, then ~/.claude");
        check(asCaller(root.resolve("gone").toString()).equals(List.of(standard)), "a folder that does not exist is dropped");
        check(asCaller(standard + File.separator).equals(List.of(standard)), "CLAUDE_CONFIG_DIR naming ~/.claude is no second home");

        settings(user, root.resolve("many") + File.separator + "*", "~/.claude", two + File.separator, "relative", "bad\0name");
        check(asCaller(null).equals(List.of(standard, one, two)), "an entry ending in *: folders with projects, each once, " + asCaller(null));
        check(asCaller(two.toString()).equals(List.of(two, standard, one)), "order: caller, ~/.claude, setting");
        check(ClaudeHomes.asCaller(two.toString(), () -> ClaudeHomes.own()).equals(two), "own home");
        check(ClaudeHomes.asCaller(null, () -> ClaudeHomes.own()).equals(standard), "own home without the variable");
        check(ClaudeHomes.asCaller(null, () -> ClaudeHomes.each(ClaudeHomes.PROJECTS)).equals(List.of(one.resolve("projects"), two.resolve("projects"))),
                "only the homes that have the folder");

        var transcript = two.resolve("projects").resolve("C--work").resolve("x.jsonl");
        check(ClaudeHomes.of(transcript).equals(two) && ClaudeHomes.toSet(transcript).equals(two), "home of a transcript");
        check(ClaudeHomes.toSet(standard.resolve("projects").resolve("C--work").resolve("x.jsonl")) == null, "nothing to set for ~/.claude");
        check(ShellKind.CMD_STRICT.in(two, "claude --resume x").equals("set \"CLAUDE_CONFIG_DIR=" + two + "\" && claude --resume x"), "cmd");
        check(ShellKind.BASH.in(two, "claude --resume x").equals("CLAUDE_CONFIG_DIR='" + two + "' claude --resume x"), "sh");
        check(ShellKind.BASH.in(null, "claude --resume x").equals("claude --resume x"), "no home to set");

        var gson = new Gson();
        var sent = gson.fromJson(gson.toJson(new Request("stamp", "C:\\work", two.toString(), List.of("open"))), Request.class);
        check(asCaller(sent.claudeConfigDir).getFirst().equals(two), "the variable travels with the request");
        System.out.println("ok");
        System.exit(0);
    }

    static List<Path> asCaller(String configDir) {
        return ClaudeHomes.asCaller(configDir, ClaudeHomes::all);
    }

    static Path home(Path dir) throws IOException {
        Files.createDirectories(dir.resolve("projects"));
        return dir;
    }

    static void settings(Path user, String... entries) throws IOException {
        var f = user.resolve("littlejlib").resolve("proj").resolve("Settings.toml");
        Files.createDirectories(f.getParent());
        Files.writeString(f, "claudeHomes = ['" + String.join("', '", entries) + "']\n");
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("  pass  " + what);
    }
}
