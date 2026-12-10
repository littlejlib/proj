package littlejlib.proj.cli;

import littlejlib.proj.prp.IconSpec;
import picocli.CommandLine.Option;

/** The four icon sources of an icon object, as options (a picocli mixin). */
public final class WorkspaceIconOptions {

    @Option(names = "--icon-relpath", paramLabel = "<path>", description = "Icon file, relative to the workspace folder")
    String relpath;

    @Option(names = "--icon-github", paramLabel = "<owner[/repo]>", description = "Icon: the GitHub avatar of the owner")
    String github;

    @Option(names = "--icon-gdrive", paramLabel = "<id>", description = "Icon: id of an image on Google Drive, shared by link")
    String gdrive;

    @Option(names = "--icon-url", paramLabel = "<https-url>", description = "Icon: a DIRECT https link to an image")
    String url;

    boolean given() {
        return relpath != null || github != null || gdrive != null || url != null;
    }

    /** The old object with the given parts set. */
    IconSpec apply(IconSpec old) {
        var spec = old == null ? new IconSpec() : old;
        if (relpath != null) spec.relpath(relpath);
        if (github != null) spec.githubslug(github);
        if (gdrive != null) spec.gdriveid(gdrive);
        if (url != null) spec.url(url);
        spec = spec.normalized();
        return spec.empty() ? null : spec;
    }
}
