package littlejlib.proj.prp;

import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * The old string form of {@code icon}: a path relative to the project root, an absolute path, or an
 * http(s) URL. {@link #toSpec} says what object it becomes; it is read for one release and never written.
 */
public final class IconLegacy {

    private IconLegacy() { }

    static final Pattern AVATAR = Pattern.compile("^https?://github\\.com/([^/?#]+)\\.png(\\?.*)?$");

    /** The org that was renamed; its old avatar address becomes the new owner. */
    static final String OLD_ORG = "prosemirrorfx", NEW_ORG = "prosefx";

    /**
     * @param project    the project root, which the old relative paths were relative to
     * @param jsonFolder the folder of the json file the object will be written to (its prp folder)
     * @return the object, or null when the string has no place in the new form (an absolute path
     *         outside the project, a blank)
     */
    public static IconSpec toSpec(String old, Path project, Path jsonFolder) {
        var s = IconSpec.clean(old);
        if (s == null) return null;
        var m = AVATAR.matcher(s);
        if (m.matches()) {
            var owner = m.group(1);
            return new IconSpec().githubslug(OLD_ORG.equalsIgnoreCase(owner) ? NEW_ORG : owner);
        }
        if (s.startsWith("http://") || s.startsWith("https://")) return new IconSpec().url(s);
        try {
            var root = project.toAbsolutePath().normalize();
            var base = jsonFolder.toAbsolutePath().normalize();
            if (IconSpec.absolute(s) && !Path.of(s).isAbsolute()) return null;
            var file = Path.of(s).isAbsolute() ? Path.of(s).normalize() : root.resolve(s).normalize();
            if (Path.of(s).isAbsolute() && !file.startsWith(root)) return null;
            return new IconSpec().relpath(base.relativize(file).toString().replace('\\', '/'));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
