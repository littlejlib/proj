package littlejlib.proj.prp;

import com.sun.net.httpserver.HttpServer;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

/**
 * The icon object of proj.json and wsinfo.json: round trip, the old string, the order of sources,
 * the base of relpath, owner and owner/repo, refusal of what is not an image, GitHub's made-up avatar,
 * wsinfo.json, and the migration of the nine existing strings. No internet: a local server and temp
 * folders; user.home is a temp folder too, so the real icon cache is never touched.
 *
 * mvn test-compile exec:java -Dexec.mainClass="littlejlib.proj.prp.SmokeIconObject" -Dexec.classpathScope=test
 */
public class SmokeIconObject {

    public static void main(String[] args) throws Exception {
        var work = Files.createTempDirectory("iconobject");
        System.setProperty("user.home", work.resolve("home").toString());
        try {
            objectRoundTrip(work);
            legacyString(work);
            orderAndBase(work);
            refusals();
            madeUp();
            wsinfo(work);
            migration(work);
        } finally {
            try (var walk = Files.walk(work)) {
                walk.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(java.io.File::delete);
            }
        }
        System.out.println("ok");
    }

    static void objectRoundTrip(Path work) throws Exception {
        var dir = Files.createDirectories(work.resolve("rt"));
        var spec = new IconSpec().relpath("../brand/x.png").gdriveid("1AbC_d-9").githubslug("acme/billing")
                .url("https://example.org/logo.png");
        ProjFile.save(dir, new ProjJson().uuid(ProjId.mint()).name("billing").icon(spec));
        var text = Files.readString(ProjFile.file(dir));
        check(text.contains("\"icon\": {") && text.contains("\"relpath\": \"../brand/x.png\""), "icon is written as an object");
        check(spec.equals(ProjFile.read(dir).icon()), "object round trip");
        ProjFile.save(dir, new ProjJson().uuid(ProjId.mint()).name("billing").icon(new IconSpec().githubslug("acme")));
        check(!Files.readString(ProjFile.file(dir)).contains("relpath"), "unset parts are not written");
    }

    static void legacyString(Path work) throws Exception {
        var dir = Files.createDirectories(work.resolve("legacy").resolve("prp"));
        var project = dir.getParent();
        var file = dir.resolve("proj.json");
        var cases = new String[][] {
            {"brand/x.png", "relpath", "../brand/x.png"},
            {"prp/brand-logo.png", "relpath", "brand-logo.png"},
            {"https://example.org/a.png", "url", "https://example.org/a.png"},
            {"https://github.com/acme.png?size=64", "githubslug", "acme"},
        };
        for (var c : cases) {
            Files.writeString(file, "{\"uuid\":\"" + ProjId.mint() + "\",\"name\":\"x\",\"icon\":\"" + c[0] + "\"}");
            var icon = ProjFile.read(project).icon();
            var got = switch (c[1]) {
                case "relpath" -> icon.relpath();
                case "url" -> icon.url();
                default -> icon.githubslug();
            };
            check(c[2].equals(got), "old string " + c[0] + " is read as " + c[1] + " " + c[2]);
        }
        Files.writeString(file, "{\"uuid\":\"" + ProjId.mint() + "\",\"name\":\"x\"}");
        check(ProjFile.read(project).icon() == null, "no icon, no object");
    }

    static void orderAndBase(Path work) throws Exception {
        var project = Files.createDirectories(work.resolve("order"));
        var png = png(64, 64, (x, y) -> new Color(x * 3, y * 3, 100));
        Files.createDirectories(project.resolve("brand"));
        Files.write(project.resolve("brand").resolve("x.png"), png);
        var spec = new IconSpec().relpath("../brand/x.png").gdriveid("DRIVEID").githubslug("acme/billing")
                .url("https://example.org/l.png");
        var p = new ProjJson().uuid(ProjId.mint()).name("order").icon(spec);
        ProjFile.save(project, p);

        var found = ProjIcon.local(ProjIcon.base(project), spec);
        check(found != null && found.equals(project.resolve("brand").resolve("x.png").normalize()),
                "relpath is relative to the folder of proj.json (prp), so ../brand/x.png is the project's brand folder");
        check(ProjIcon.local(ProjIcon.base(project), new IconSpec().relpath("brand/x.png")) == null,
                "the same path without ../ would look inside prp and finds nothing");
        check(ProjIcon.local(ProjIcon.base(project), new IconSpec().relpath(project.resolve("brand/x.png").toString())) == null,
                "an absolute path is ignored");

        var urls = ProjIcon.candidates(spec, project).stream().map(ProjIcon.Candidate::url).toList();
        check(urls.equals(java.util.List.of("https://drive.google.com/thumbnail?id=DRIVEID&sz=w64",
                "https://github.com/acme.png?size=64", "https://example.org/l.png")), "order after relpath: gdriveid, githubslug, url: " + urls);
        check(ProjIcon.candidates(new IconSpec().githubslug("acme"), project).get(0).url().equals("https://github.com/acme.png?size=64"),
                "githubslug owner");
        check(ProjIcon.candidates(new IconSpec().githubslug("acme/billing"), project).get(0).url().equals("https://github.com/acme.png?size=64"),
                "githubslug owner/repo gives the avatar of the owner; the json never holds a size");
        check(ProjIcon.candidates(new IconSpec().url("http://example.org/l.png"), project).isEmpty(), "plain http is not fetched");
        check(ProjIcon.candidates(new IconSpec().githubslug("a/b/c"), project).size() <= 1, "odd slug is not a path");
        check(ProjIcon.candidates(new IconSpec().githubslug("bad owner"), project).isEmpty(), "a slug with a space is dropped");

        ProjIcon.refresh(project, p, false);
        check(java.util.Arrays.equals(png, Files.readAllBytes(ProjIcon.cache(p.uuid()))),
                "a relpath file is put into the cache as <uuid>.png, with no network (the other sources are never asked)");
        check(!Files.exists(ProjIcon.marker(p.uuid())), "no failure marker after a local success");
        check(ProjIcon.current(project, p).equals(ProjIcon.cache(p.uuid())), "current is the cache file");
    }

    static void refusals() throws Exception {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        var png = png(8, 8, (x, y) -> Color.RED);
        server.createContext("/ok.png", e -> reply(e, 200, png));
        server.createContext("/page.html", e -> reply(e, 200, "<html><body>sign in</body></html>".getBytes()));
        server.createContext("/gone.png", e -> reply(e, 404, png));
        server.createContext("/big.png", e -> {
            var big = new byte[(4 << 20) + 10];
            System.arraycopy(png, 0, big, 0, png.length);
            reply(e, 200, big);
        });
        server.start();
        try {
            var base = "http://127.0.0.1:" + server.getAddress().getPort();
            check(ProjIcon.download(base + "/ok.png") != null, "an image answering 200 is taken");
            check(ProjIcon.download(base + "/page.html") == null, "HTML answering 200 is refused");
            check(ProjIcon.download(base + "/gone.png") == null, "404 is refused");
            check(ProjIcon.download(base + "/big.png") == null, "more than 4 MB is refused");
        } finally {
            server.stop(0);
        }
        check(ProjIcon.isImage(png) && !ProjIcon.isImage("<html>".getBytes()), "an image is told by its first bytes");
    }

    static void madeUp() throws Exception {
        // GitHub's pattern: 5x5 cells, symmetric, one flat colour on a light background, as GitHub answers, at 420 px.
        var out = new ByteArrayOutputStream();
        ImageIO.write(ImageIO.read(new java.io.ByteArrayInputStream(
                png(420, 420, (x, y) -> {
                    var cx = Math.min(x / 84, 4 - x / 84);
                    var cy = y / 84;
                    return (cx * 3 + cy * 5 + cx * cy) % 2 == 0 ? new Color(0x2d, 0x7f, 0xd1) : new Color(0xf0, 0xf0, 0xf0);
                }))), "png", out);
        check(AvatarCheck.madeUp(out.toByteArray()), "a flat 5x5 pattern is the made-up avatar");
        var logo = png(64, 64, (x, y) -> new Color((x * 37 + y * 11) % 256, (x * 5 + y * 91) % 256, (x * y) % 256));
        check(!AvatarCheck.madeUp(logo), "an image of many colours is a real picture");
        check(!AvatarCheck.madeUp("not an image".getBytes()), "unreadable bytes are not called made-up");
    }

    static void wsinfo(Path work) throws Exception {
        var dir = Files.createDirectories(work.resolve("ws"));
        check(WsInfoFile.read(dir) == null, "no wsinfo.json, no value");
        var w = WsInfoFile.ensure(dir, "journal");
        check(ProjId.valid(w.uuid()) && "journal".equals(w.kind()) && "ws".equals(w.name()), "ensure mints uuid, name, kind");
        w.style("logseq").shortName("jn").icon(new IconSpec().relpath("pic.png").githubslug("acme"));
        WsInfoFile.save(dir, w);
        var back = WsInfoFile.read(dir);
        check(w.equals(back), "wsinfo.json round trip");
        check(Files.readString(WsInfoFile.file(dir)).contains("\"style\": \"logseq\""), "style is written for a journal");
        check(WsInfoFile.ensure(dir, "coding").uuid().equals(w.uuid()), "ensure never changes a uuid or a kind");

        Files.write(dir.resolve("pic.png"), png(64, 64, (x, y) -> new Color(x * 3, y * 3, 9)));
        ProjIcon.refresh(dir, back, false);
        check(Files.isRegularFile(ProjIcon.cache(back.uuid())), "workspace icon lands in the same cache, by uuid");
        check(ProjIcon.current(dir, back).equals(ProjIcon.cache(back.uuid())), "current for a workspace");
        check(ProjIcon.local(dir, back.icon()).equals(dir.resolve("pic.png")), "relpath of wsinfo.json is relative to the workspace folder");
    }

    static void migration(Path work) throws Exception {
        var root = Files.createDirectories(work.resolve("code").resolve("acme"));
        var cases = new String[][] {
            {"proj-a", "brand/proj-a-64.png", "../brand/proj-a-64.png"},
            {"proj-d", "brand/proj-d-64.png", "../brand/proj-d-64.png"},
            {"proj-e", "brand/w-64.png", "../brand/w-64.png"},
            {"proj-f", "brand/s-64.png", "../brand/s-64.png"},
            {"fxterm", "https://github.com/fxterm.png?size=64", "fxterm"},
            {"prosefx", "https://github.com/prosemirrorfx.png?size=64", "prosefx"},
            {"proj-c", ABS, "../icon.png"},
            {"proj-b", "prp/brand-logo.png", "brand-logo.png"},
            {"helper", "https://example.org/wp-content/favicon-192x192.png", "https://example.org/wp-content/favicon-192x192.png"},
        };
        for (var c : cases) {
            var project = Files.createDirectories(root.resolve(c[0]));
            var old = c[1] == ABS ? project.resolve("icon.png").toString().replace("\\", "\\\\") : c[1];
            Files.createDirectories(project.resolve("prp"));
            Files.writeString(project.resolve("prp").resolve("proj.json"),
                    "{\"uuid\":\"" + ProjId.mint() + "\",\"name\":\"" + c[0] + "\",\"icon\":\"" + old + "\"}");
        }
        var other = Files.createDirectories(root.resolve("modern").resolve("prp"));
        Files.writeString(other.resolve("proj.json"), "{\"name\":\"modern\",\"icon\":{\"githubslug\":\"acme\"}}");
        var outside = Files.createDirectories(root.resolve("outside").resolve("prp"));
        Files.writeString(outside.resolve("proj.json"), "{\"name\":\"outside\",\"icon\":\"/somewhere/else.png\"}");

        var files = IconMigration.find(java.util.List.of(root));
        check(files.size() == cases.length + 2, "every proj.json under the base is found: " + files.size());
        for (var c : cases) {
            var step = IconMigration.plan(root.resolve(c[0]).resolve("prp").resolve("proj.json"));
            var got = step.spec().relpath() != null ? step.spec().relpath()
                    : step.spec().githubslug() != null ? step.spec().githubslug() : step.spec().url();
            check(c[2].equals(got), "migration " + c[0] + " -> " + got);
        }
        check(IconMigration.plan(other.resolve("proj.json")) == null, "an icon that is already an object is left alone");
        check(IconMigration.plan(outside.resolve("proj.json")).spec() == null, "an absolute path outside the project has no place");

        var before = Files.readString(root.resolve("proj-d").resolve("prp").resolve("proj.json"));
        new picocli.CommandLine(new littlejlib.proj.cli.PrpIconsMigrateCmd()).execute(root.toString());
        check(before.equals(Files.readString(root.resolve("proj-d").resolve("prp").resolve("proj.json"))), "the dry run writes nothing");
        new picocli.CommandLine(new littlejlib.proj.cli.PrpIconsMigrateCmd()).execute(root.toString(), "--apply");
        var after = ProjFile.read(root.resolve("proj-d"));
        check("../brand/proj-d-64.png".equals(after.icon().relpath()) && "proj-d".equals(after.name()), "--apply writes the object and keeps the rest");
        check("prosefx".equals(ProjFile.read(root.resolve("prosefx")).icon().githubslug()), "prosemirrorfx became prosefx on disk");
        check(IconMigration.plan(root.resolve("proj-d").resolve("prp").resolve("proj.json")) == null, "nothing left to migrate");
    }

    static final String ABS = new String("ABS");

    interface Pixel {
        Color at(int x, int y);
    }

    static byte[] png(int w, int h, Pixel f) throws Exception {
        var img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (var y = 0; y < h; y++) for (var x = 0; x < w; x++) img.setRGB(x, y, f.at(x, y).getRGB());
        var out = new ByteArrayOutputStream();
        ImageIO.write(img, "png", out);
        return out.toByteArray();
    }

    static void reply(com.sun.net.httpserver.HttpExchange e, int code, byte[] body) throws java.io.IOException {
        e.sendResponseHeaders(code, body.length);
        try (var o = e.getResponseBody()) {
            o.write(body);
        }
    }

    static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
        System.out.println("  pass  " + what);
    }
}
