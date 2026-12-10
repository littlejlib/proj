package littlejlib.proj.prp;

import littlejlib.proj.util.AppPaths;

import javax.imageio.ImageIO;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;

/**
 * An icon as ONE local square PNG per project or workspace, at {@code ~/littlejlib/proj/icons/<uuid>.png}:
 * the only file other apps read.
 * <p>
 * Sources, from the {@link IconSpec} of proj.json or wsinfo.json, in this order: {@code relpath}
 * (a file, relative to the folder of the json file itself; no network), {@code gdriveid} (Google's
 * public thumbnail address, which works only for an image shared by link), {@code githubslug} (the
 * avatar of the owner, {@code https://github.com/<owner>.png?size=64}), {@code url} (https, a DIRECT
 * link to an image). With none of the network ones, the avatar of the GitHub organisation of the
 * folder's {@code origin}. GitHub's made-up pattern for an owner without a picture is never kept.
 * Whatever is fetched must answer 200, be an image by its first bytes, and be at most 4 MB. A failed
 * fetch leaves a {@code .none} marker, so nothing is asked again for a day.
 */
public final class ProjIcon {

    private ProjIcon() { }

    static final int SIZE = 64;
    static final Duration RETRY = Duration.ofDays(1), TIMEOUT = Duration.ofSeconds(10);
    static final int MAX_BYTES = 4 << 20;

    public static Path cache(String uuid) {
        return AppPaths.home().resolve("icons").resolve(uuid + ".png");
    }

    static Path marker(String uuid) {
        return AppPaths.home().resolve("icons").resolve(uuid + ".none");
    }

    /** The folder the project's relpath is relative to: the folder of its proj.json. */
    static Path base(Path project) {
        return ProjFile.file(project).getParent();
    }

    /** The file to show for this project now, or null. Does no network. */
    public static Path current(Path project, ProjJson p) {
        return current(base(project), p.uuid(), p.icon());
    }

    public static Path current(Path workspace, WsInfo w) {
        return current(workspace, w.uuid(), w.icon());
    }

    static Path current(Path base, String uuid, IconSpec spec) {
        if (uuid != null && Files.isRegularFile(cache(uuid))) return cache(uuid);
        return local(base, spec);
    }

    static Path local(Path base, IconSpec spec) {
        var rel = spec == null ? null : IconSpec.clean(spec.relpath());
        if (rel == null || IconSpec.absolute(rel)) return null;
        var f = base.resolve(rel).normalize();
        return Files.isRegularFile(f) ? f : null;
    }

    public static void refresh(Path project, ProjJson p, boolean force) {
        refresh(base(project), project, p.uuid(), p.icon(), force);
    }

    public static void refresh(Path workspace, WsInfo w, boolean force) {
        refresh(workspace, workspace, w.uuid(), w.icon(), force);
    }

    /** Fetches what is missing. {@code force} drops the cached copy first, after an edit. */
    static void refresh(Path base, Path gitFolder, String uuid, IconSpec spec, boolean force) {
        try {
            if (uuid == null) return;
            if (force) {
                Files.deleteIfExists(cache(uuid));
                Files.deleteIfExists(marker(uuid));
            }
            var file = local(base, spec);
            if (file != null && fresh(file, uuid) && copyLocal(file, cache(uuid))) return;
            if (Files.exists(cache(uuid)) || recentlyFailed(uuid)) return;
            for (var c : candidates(spec, gitFolder)) {
                var bytes = download(c.url());
                if (bytes != null && !(c.avatar() && AvatarCheck.madeUp(bytes)) && write(bytes, cache(uuid))) return;
            }
            touch(marker(uuid));
        } catch (IOException | RuntimeException e) {
            System.err.println("[ProjIcon] " + e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    /** A source to fetch; {@code avatar} marks the ones GitHub may have drawn itself. */
    record Candidate(String url, boolean avatar) { }

    static java.util.List<Candidate> candidates(IconSpec spec, Path gitFolder) {
        var out = new ArrayList<Candidate>();
        var s = spec == null ? new IconSpec() : spec;
        var drive = IconSpec.clean(s.gdriveid());
        if (drive != null && drive.matches("[A-Za-z0-9_-]+")) {
            out.add(new Candidate("https://drive.google.com/thumbnail?id=" + drive + "&sz=w" + SIZE, false));
        }
        if (s.owner() != null && s.owner().matches("[A-Za-z0-9][A-Za-z0-9-]*")) out.add(avatar(s.owner()));
        var url = IconSpec.clean(s.url());
        if (url != null && url.startsWith("https://")) out.add(new Candidate(url, false));
        var networked = !out.isEmpty() || drive != null || url != null || s.githubslug() != null;
        if (!networked) {
            var org = GitOrigin.org(gitFolder);
            if (org != null) out.add(avatar(org));
        }
        return out;
    }

    static Candidate avatar(String owner) {
        return new Candidate("https://github.com/" + owner + ".png?size=" + SIZE, true);
    }

    static boolean fresh(Path source, String uuid) throws IOException {
        var c = cache(uuid);
        return !Files.exists(c) || Files.getLastModifiedTime(source).compareTo(Files.getLastModifiedTime(c)) > 0;
    }

    static boolean copyLocal(Path source, Path to) throws IOException {
        var bytes = Files.readAllBytes(source);
        return bytes.length <= MAX_BYTES && isImage(bytes) && write(bytes, to);
    }

    static boolean recentlyFailed(String uuid) throws IOException {
        var m = marker(uuid);
        return Files.exists(m)
                && Files.getLastModifiedTime(m).toInstant().isAfter(java.time.Instant.now().minus(RETRY));
    }

    static void touch(Path marker) throws IOException {
        Files.createDirectories(marker.getParent());
        Files.writeString(marker, "");
    }

    /** The body when the address answers 200 with an image of at most 4 MB, else null (an HTML page included). */
    static byte[] download(String url) {
        try {
            var client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.ALWAYS)
                    .connectTimeout(TIMEOUT).build();
            var reply = client.send(HttpRequest.newBuilder(URI.create(url)).timeout(TIMEOUT).build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            var body = reply.body();
            return reply.statusCode() == 200 && body.length <= MAX_BYTES && isImage(body) ? body : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } catch (IOException | RuntimeException e) {
            System.err.println("[ProjIcon] " + e.getClass().getSimpleName() + ": " + url);
            return null;
        }
    }

    /** Writes a PNG as it is, any other format re-encoded; false when it cannot be read as an image. */
    static boolean write(byte[] body, Path to) throws IOException {
        Files.createDirectories(to.getParent());
        if (isPng(body)) {
            Files.write(to, body);
            return true;
        }
        return reencode(body, to);
    }

    /** By the first bytes, never by a file name or a content type. */
    static boolean isImage(byte[] b) {
        return isPng(b)
                || b.length > 3 && b[0] == (byte) 0xFF && b[1] == (byte) 0xD8 && b[2] == (byte) 0xFF
                || b.length > 4 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F' && b[3] == '8'
                || b.length > 2 && b[0] == 'B' && b[1] == 'M';
    }

    static boolean isPng(byte[] b) {
        return b.length > 8 && b[0] == (byte) 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G';
    }

    /** Any other image format, scaled to a SIZE square with AWT; the native exe has no AWT and skips these. */
    static boolean reencode(byte[] body, Path to) throws IOException {
        try {
            var image = ImageIO.read(new java.io.ByteArrayInputStream(body));
            if (image == null) return false;
            ImageIO.write(square(image), "png", to.toFile());
            return true;
        } catch (LinkageError e) {
            return false;
        }
    }

    /** Fitted into a SIZE square, centred, never stretched. */
    static BufferedImage square(BufferedImage in) {
        var out = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        var scale = Math.min((double) SIZE / in.getWidth(), (double) SIZE / in.getHeight());
        var w = (int) Math.round(in.getWidth() * scale);
        var h = (int) Math.round(in.getHeight() * scale);
        var g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(in, (SIZE - w) / 2, (SIZE - h) / 2, w, h, null);
        g.dispose();
        return out;
    }
}
