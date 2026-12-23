package littlejlib.proj.prp;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * PRP 002F: a module of a project with PRPs must not get a prp folder of its own unasked.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.prp.SmokeProjectAbove" -Dexec.classpathScope=test
 */
public class SmokeProjectAbove {

    public static void main(String[] args) throws Exception {
        var root = Files.createTempDirectory("above").resolve("termapp");
        var rootPrp = root.resolve("prp");
        var module = root.resolve("tabs");
        Files.createDirectories(rootPrp);
        Files.createDirectories(module.resolve("src"));
        check(ProjectAbove.of(module.resolve("prp")) == null, "an empty prp folder above is not a project");

        PrpCreator.create(rootPrp, "first one", null, null);
        check(same(ProjectAbove.of(module.resolve("prp")), root), "module of a project");
        check(same(ProjectAbove.of(module.resolve("src").resolve("prp")), root), "two levels down");
        check(ProjectAbove.of(rootPrp) == null, "the project itself");
        check(ProjectAbove.refusal(module.resolve("prp"), root).contains("--dir " + root), "the refusal names the folder");
        check(!Files.exists(module.resolve("prp")), "asking creates nothing");

        PrpCreator.create(module.resolve("prp"), "own one", null, null);
        check(ProjectAbove.of(module.resolve("prp")) == null, "once it has PRPs it is a project");
        check(same(ProjectAbove.of(module.resolve("src").resolve("prp")), module), "the nearest one wins");
        System.out.println("ok");
        System.exit(0);
    }

    static boolean same(Path a, Path b) {
        return a != null && a.equals(b.toAbsolutePath().normalize());
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
