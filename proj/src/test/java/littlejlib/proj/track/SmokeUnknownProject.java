package littlejlib.proj.track;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.util.AppPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;

/**
 * An unknown project is answered at once: from the list or from the first two levels of the code folders, never by
 * walking all folders. Run with a scratch home: -Duser.home=(an empty folder).
 */
public class SmokeUnknownProject {

    static final long LIMIT = 2000;

    public static void main(String[] args) throws Exception {
        var home = Path.of(System.getProperty("user.home"));
        check(!Files.exists(AppPaths.home().resolve("prp-global.jsonl")), "needs an empty -Duser.home, not " + home);
        var code = Files.createDirectories(home.resolve("code"));
        Files.createDirectories(AppPaths.home());
        Files.writeString(AppPaths.settings(), "[codebase]\nprimary = '" + code + "'\n");
        System.out.println("  code folders: " + littlejlib.proj.group.Groups.code(new SettingsManager().loadSettings()).basePaths());

        project(code.resolve("acme/billing"), "billing", true);
        project(code.resolve("acme/exporter"), "exporter", false);
        project(code.resolve("a/b/c/deep"), "deep", true);
        GlobalIndex.write(List.of());
        var old = FileTime.fromMillis(System.currentTimeMillis() - 15L * 24 * 3600 * 1000);
        Files.setLastModifiedTime(GlobalIndex.file(), old);

        timed("a project the list does not have", () -> check(ProjectScope.resolve("billing").dir().endsWith("billing"), "found in the code folders"));
        check(GlobalIndex.read().size() == 1, "only that project was added: " + GlobalIndex.read().size());
        check(GlobalIndex.ageMinutes() > 14 * 24 * 60, "the list is still 15 days old");
        timed("a project with todos and no PRP", () -> check(ProjectScope.resolve("exporter").dir().endsWith("exporter"), "found"));
        check(ProjectScope.known().stream().anyMatch(p -> p.name().equals("exporter")), "remembered although it has no PRP");
        timed("a name nobody has", () -> {
            try {
                ProjectScope.resolve("nowhere");
                check(false, "refused");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("nowhere") && e.getMessage().contains("15 days") && e.getMessage().contains("--rescan"), e.getMessage());
            }
        });
        timed("a project deeper than two levels is not searched for", () -> {
            try {
                ProjectScope.resolve("deep");
                check(false, "a walk of all folders took place");
            } catch (IllegalArgumentException e) {
                check(true, "");
            }
        });
        timed("a uuid nobody has", () -> {
            try {
                Todos.find(code.resolve("acme/billing/prp"), "0rrbnvlnh1vtf9vpkwwrj76hnd");
                check(false, "refused");
            } catch (IllegalArgumentException e) {
                check(e.getMessage().contains("no todo with uuid"), e.getMessage());
            }
        });
        check(GlobalIndex.refresh(code, 5) && GlobalIndex.read().size() == 2, "the daemon's reading finds the deep one: " + GlobalIndex.read().size());
        check(GlobalIndex.ageMinutes() > 14 * 24 * 60, "one base alone does not make the list fresh");
        GlobalIndex.codeWasRead();
        check(GlobalIndex.ageMinutes() < 2, "all code folders read: fresh");
        System.out.println("ok");
        System.exit(0);
    }

    static void project(Path dir, String name, boolean withPrp) throws Exception {
        var prp = Files.createDirectories(dir.resolve("prp"));
        Files.writeString(prp.resolve("proj.json"), "{\"name\":\"" + name + "\"}");
        if (withPrp) Files.writeString(prp.resolve("000100-start.md"), "---\nprp_number: 1\nprp_number_b34str: \"0001\"\nprp_name: start\n---\n");
        Workplan.add(prp, new Item().type("todo").title("first"));
    }

    interface Step { void run() throws Exception; }

    static void timed(String what, Step s) throws Exception {
        var t = System.nanoTime();
        s.run();
        var ms = (System.nanoTime() - t) / 1_000_000;
        check(ms < LIMIT, what + " took " + ms + " ms");
        System.out.println("  pass  " + what + ": " + ms + " ms");
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
