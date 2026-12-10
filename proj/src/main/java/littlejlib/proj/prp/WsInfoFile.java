package littlejlib.proj.prp;

import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Reading and writing {@code <workspace>/wsinfo.json}, the way {@link ProjFile} does for proj.json. */
public final class WsInfoFile {

    private WsInfoFile() { }

    public static final String NAME = "wsinfo.json";

    public static Path file(Path dir) {
        return dir.resolve(NAME);
    }

    /** What is on disk, or null when there is no readable file. */
    public static WsInfo read(Path dir) {
        try {
            var f = file(dir);
            if (!Files.isRegularFile(f)) return null;
            var json = JsonParser.parseString(Files.readString(f, StandardCharsets.UTF_8));
            if (json.isJsonObject() && json.getAsJsonObject().get("icon") instanceof com.google.gson.JsonPrimitive old) {
                // Not an object: read it as the old string would be, relative to the workspace folder.
                var spec = IconLegacy.toSpec(old.getAsString(), dir, dir);
                json.getAsJsonObject().remove("icon");
                if (spec != null) json.getAsJsonObject().add("icon", ProjFile.GSON.toJsonTree(spec));
            }
            return ProjFile.GSON.fromJson(json, WsInfo.class);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static void save(Path dir, WsInfo w) {
        try {
            Files.createDirectories(dir);
            Files.writeString(file(dir), ProjFile.GSON.toJson(w) + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("cannot write " + file(dir), e);
        }
    }

    /** The folder's wsinfo.json with a uuid and a name guaranteed; written when something was missing. */
    public static WsInfo ensure(Path dir, String kind) {
        var w = read(dir);
        if (w == null) w = new WsInfo();
        var changed = !Files.isRegularFile(file(dir));
        // An id someone already wrote is never replaced, even when its length differs from the 26 proj mints.
        if (w.uuid() == null || !w.uuid().matches("[0-9a-z]{16,40}")) {
            w.uuid(ProjId.mint());
            changed = true;
        }
        if (w.name() == null || w.name().isBlank()) {
            w.name(dir.toAbsolutePath().normalize().getFileName() == null ? dir.toString()
                    : dir.toAbsolutePath().normalize().getFileName().toString());
            changed = true;
        }
        if (w.kind() == null && kind != null) {
            w.kind(kind);
            changed = true;
        }
        if (changed) save(dir, w);
        return w;
    }
}
