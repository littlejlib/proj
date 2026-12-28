package littlejlib.proj.track;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;

/**
 * Todos are shown with their PRP and can be typed that way; a changed PRP is in the find list at once.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.track.SmokeTodoNames" -Dexec.classpathScope=test
 */
public class SmokeTodoNames {

    public static void main(String[] args) throws Exception {
        var work = Files.createTempDirectory("todonames");
        System.setProperty("user.home", work.resolve("home").toString());
        try {
            var code = work.resolve("code");
            var settings = Files.createDirectories(work.resolve("home/littlejlib/proj")).resolve("Settings.toml");
            Files.writeString(settings, "codebase.primary = ['" + code + "']\ncodebase.mirror = ['" + work.resolve("m")
                    + "']\ncodebase.auxiliary = ['" + work.resolve("a") + "']\n");
            var prp = Files.createDirectories(code.resolve("billing/prp"));
            var dir = prp.getParent();
            Files.writeString(dir.resolve("pom.xml"), "<project></project>\n");
            var file = prp.resolve("000400-export.md");
            Files.writeString(file, "---\nprp_number: 4\nprp_name: export\nprp_status: new\n---\n");
            GlobalIndex.write(GlobalIndex.build(List.of(new GlobalIndex.Root(code, 2))));
            var d = dir.toString();

            var out = run("add", "one", "-p", "4", "-d", d);
            check(out.startsWith("billing-4#1  todo  one"), "add: " + out);
            check(run("add", "two", "-d", d).startsWith("billing#2  "), "without a PRP");
            check(run("set", "billing-4#1", "-s", "doing", "-d", d).startsWith("billing-4#1  todo  doing"), "set typed with its PRP");
            check(run("set", "2", "--after", "billing-4#1", "-d", d).startsWith("billing#2"), "--after with its PRP");
            check(Workplan.current(prp).get(2L).deps().equals(List.of(1L)), "waits for 1");
            var list = run("list", "-d", d);
            check(list.contains("billing-4#1 ") && list.contains("(after billing-4#1)"), "list: " + list);
            check(run("show", "#1", "-d", d).startsWith("billing-4#1  todo"), "show");
            check(run("show", "billing#1", "-d", d).contains("token:   billing-4#1"), "show by the bare name");

            var age = Files.getLastModifiedTime(GlobalIndex.file());
            littlejlib.proj.prp.PrpHead.setStatus(file, littlejlib.proj.prp.PrpState.CLOSED);
            check("closed".equals(line("0004").state()), "closed is in the list: " + line("0004").state());
            check(age.equals(Files.getLastModifiedTime(GlobalIndex.file())), "the age of the list stays");
            littlejlib.proj.prp.PrpHead.onWork(file, "note");
            var made = littlejlib.proj.prp.PrpCreator.create(prp, "import", null, new littlejlib.proj.SettingsManager().loadSettings());
            check(GlobalIndex.read().size() == 2 && line(made.index()).name().equals("import"), "a new PRP is in the list: " + GlobalIndex.read().size());
            System.out.println("ok");
        } finally {
            try (var all = Files.walk(work)) {
                all.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
            }
        }
        System.exit(0);
    }

    static GlobalLine line(String number) throws Exception {
        return GlobalIndex.read().stream().filter(l -> l.number().equals(number)).findFirst().orElseThrow();
    }

    /** proj itself, in a process of its own with this scratch home. */
    static String run(String... args) throws Exception {
        var all = new java.util.ArrayList<>(List.of(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-XX:+UseSerialGC", "-Xmx200m",
                "-Duser.home=" + System.getProperty("user.home"), "-cp", System.getProperty("java.class.path"), "littlejlib.proj.Main", "prp", "plan"));
        all.addAll(List.of(args));
        var p = new ProcessBuilder(all).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        var out = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        p.waitFor();
        return out;
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
