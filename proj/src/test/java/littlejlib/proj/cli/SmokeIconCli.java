package littlejlib.proj.cli;

import littlejlib.proj.prp.*;
import picocli.CommandLine;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/**
 * {@code proj workspace init} and the icon options of {@code proj prp key}, on temp folders with a temp
 * user.home. No network: the icons used are files.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.cli.SmokeIconCli" -Dexec.classpathScope=test
 */
public class SmokeIconCli {

    public static void main(String[] args) throws Exception {
        var work = Files.createTempDirectory("iconcli");
        System.setProperty("user.home", work.resolve("home").toString());
        try {
            var dir = Files.createDirectories(work.resolve("journal"));
            var pic = new BufferedImage(64, 64, BufferedImage.TYPE_INT_RGB);
            for (var i = 0; i < 64; i++) pic.setRGB(i, i, i * 4);
            ImageIO.write(pic, "png", dir.resolve("pic.png").toFile());

            var code = new CommandLine(new WorkspaceInitCmd()).execute(dir.toString(), "--kind", "journal",
                    "--style", "logseq", "--name", "Journal", "--short", "jn", "--icon-relpath", "pic.png");
            check(code == 0, "init succeeds");
            var w = WsInfoFile.read(dir);
            check("journal".equals(w.kind()) && "logseq".equals(w.style()) && "jn".equals(w.shortName())
                    && "pic.png".equals(w.icon().relpath()), "init writes wsinfo.json");
            check(Files.isRegularFile(ProjIcon.cache(w.uuid())), "init puts the icon into the cache");

            new CommandLine(new WorkspaceInitCmd()).execute(dir.toString(), "--name", "Journal 2");
            var again = WsInfoFile.read(dir);
            check(again.uuid().equals(w.uuid()) && "Journal 2".equals(again.name()) && "logseq".equals(again.style()),
                    "init again updates and never changes the uuid");
            var other = Files.createDirectories(work.resolve("o"));
            check(new CommandLine(new WorkspaceInitCmd()).execute(other.toString(), "--kind", "journal") != 0
                    && WsInfoFile.read(other) == null, "a journal without a style is refused");

            var key = new PrpKeyCmd();
            key.iconRelpath = "../brand/x.png";
            key.iconGithub = "acme";
            var spec = key.newIcon(work, null);
            check("../brand/x.png".equals(spec.relpath()) && "acme".equals(spec.githubslug()), "several icon options at once");
            key = new PrpKeyCmd();
            key.icon = "brand/x.png";
            check("../brand/x.png".equals(key.newIcon(work, null).relpath()), "--icon (old) keeps working, mapped to the object");
            key = new PrpKeyCmd();
            key.icon = "https://example.org/l.png";
            check("https://example.org/l.png".equals(key.newIcon(work, null).url()), "--icon https goes to url");
            key = new PrpKeyCmd();
            key.iconClear = true;
            check(key.newIcon(work, spec) == null, "--icon-clear");
            key = new PrpKeyCmd();
            key.iconRelpath = "C:\\x\\y.png";
            check(key.newIcon(work, null) == null, "an absolute relpath is ignored");
        } finally {
            try (var walk = Files.walk(work)) {
                walk.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(java.io.File::delete);
            }
        }
        System.out.println("ok");
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("  pass  " + what);
    }
}
