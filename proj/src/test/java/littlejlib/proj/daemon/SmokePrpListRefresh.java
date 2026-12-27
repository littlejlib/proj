package littlejlib.proj.daemon;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.track.GlobalIndex;
import littlejlib.proj.util.AppPaths;

import java.nio.file.Files;
import java.nio.file.Path;

/** The daemon renews the list behind prp find: code hourly, not in between. Needs a scratch -Duser.home. */
public class SmokePrpListRefresh {

    static final long MINUTE = 60_000;

    public static void main(String[] args) throws Exception {
        var home = Path.of(System.getProperty("user.home"));
        check(!Files.exists(AppPaths.home()), "needs an empty -Duser.home, not " + home);
        var code = Files.createDirectories(home.resolve("code"));
        Files.createDirectories(AppPaths.home());
        Files.writeString(AppPaths.settings(), "codebase.primary = ['" + code + "']\n");
        prp(code, "billing");
        var settings = new SettingsManager().loadSettings();
        var r = new PrpListRefresh();
        var now = System.currentTimeMillis();
        r.tick(settings, now);
        check(GlobalIndex.read().size() == 1 && GlobalIndex.ageMinutes() < 2, "first look reads the code folders");
        prp(code, "exporter");
        r.tick(settings, now + 30 * MINUTE);
        check(GlobalIndex.read().size() == 1, "not again after half an hour");
        GlobalIndex.file().toFile().setLastModified(now - 61 * MINUTE);
        r.tick(settings, now + 61 * MINUTE);
        check(GlobalIndex.read().size() == 2, "again after an hour: " + GlobalIndex.read().size());
        System.out.println("ok");
        System.exit(0);
    }

    static void prp(Path code, String name) throws Exception {
        var dir = Files.createDirectories(code.resolve("acme").resolve(name).resolve("prp"));
        Files.writeString(dir.resolve("000100-start.md"), "---\nprp_number: 1\nprp_name: start\n---\n");
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
