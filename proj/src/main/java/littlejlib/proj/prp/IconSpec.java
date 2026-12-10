package littlejlib.proj.prp;

import datapotter.datahelper.Data;

/**
 * The {@code icon} object of proj.json and wsinfo.json: any one or several of the four sources.
 * Order tried: relpath, gdriveid, githubslug, url. Nothing else is read.
 */
@Data
public final class IconSpec extends IconSpec_A {

    String relpath;     // relative to the folder of the json file itself; never absolute
    String gdriveid;    // id of an image on Google Drive, shared by link
    String githubslug;  // owner or owner/repo: the avatar of the OWNER
    String url;         // https, a DIRECT link to an image

    public boolean empty() {
        return relpath == null && gdriveid == null && githubslug == null && url == null;
    }

    /** Null when the value is blank, so an unset field is not written. */
    public static String clean(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }

    /** What comes out of a hand edit: blanks dropped, an absolute relpath dropped, a bad slug dropped. */
    public IconSpec normalized() {
        var r = clean(relpath);
        if (r != null && (absolute(r) || r.contains("\\"))) r = r.replace('\\', '/');
        if (r != null && absolute(r)) r = null;
        var s = clean(githubslug);
        if (s != null && !s.matches("[A-Za-z0-9][A-Za-z0-9-]*(/[A-Za-z0-9._-]+)?")) s = null;
        var u = clean(url);
        return new IconSpec().relpath(r).gdriveid(clean(gdriveid)).githubslug(s).url(u);
    }

    public static boolean absolute(String p) {
        return p.startsWith("/") || p.startsWith("\\") || p.matches("^[A-Za-z]:.*") || p.startsWith("~");
    }

    /** The owner part of the slug. */
    public String owner() {
        return githubslug == null ? null : githubslug.split("/")[0];
    }

    @Override
    public String toString() {
        return ProjFile.GSON.toJson(this).replaceAll("\\s*\\n\\s*", " ");
    }
}
