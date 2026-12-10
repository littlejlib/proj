package littlejlib.proj.cli;

import littlejlib.proj.prp.ProjIcon;
import littlejlib.proj.prp.WsInfo;
import littlejlib.proj.prp.WsInfoFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** Creates or updates {@code <dir>/wsinfo.json}. An existing uuid is never changed. */
@Command(name = "init", mixinStandardHelpOptions = true,
        description = "Create or update wsinfo.json at the root of a workspace folder")
public final class WorkspaceInitCmd implements java.util.concurrent.Callable<Integer> {

    @Parameters(index = "0", paramLabel = "<dir>", description = "The workspace folder")
    String dir;

    @Option(names = "--kind", description = "coding, office or journal (needed the first time)")
    String kind;

    @Option(names = "--style", description = "For a journal: logseq or obsidian")
    String style;

    @Option(names = "--name", description = "The workspace's name")
    String name;

    @Option(names = "--short", description = "A short name")
    String shortName;

    @Mixin
    WorkspaceIconOptions icon = new WorkspaceIconOptions();

    @Override
    public Integer call() {
        var path = WorkspaceCli.norm(dir);
        if (!java.nio.file.Files.isDirectory(path)) {
            return fail("not a folder: " + path);
        }
        var w = WsInfoFile.read(path);
        var k = kind != null ? kind.strip().toLowerCase() : w == null ? null : w.kind();
        if (k == null || !WsInfo.KINDS.contains(k)) {
            return fail("--kind must be one of " + WsInfo.KINDS);
        }
        var s = style != null ? style.strip().toLowerCase() : w == null ? null : w.style();
        if (k.equals("journal") && (s == null || !WsInfo.STYLES.contains(s))) {
            return fail("a journal needs --style " + WsInfo.STYLES);
        }
        w = WsInfoFile.ensure(path, k);
        w.kind(k).style(k.equals("journal") ? s : null);
        if (name != null) w.name(name.isBlank() ? null : name.strip());
        if (shortName != null) w.shortName(shortName.isBlank() ? null : shortName.strip());
        if (icon.given()) w.icon(icon.apply(w.icon()));
        WsInfoFile.save(path, w);
        if (icon.given()) ProjIcon.refresh(path, w, true);
        WorkspaceShowCmd.print(path, w);
        return 0;
    }

    static int fail(String message) {
        PrpCommands.ERR.println(message);
        return 2;
    }
}
