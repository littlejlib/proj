package littlejlib.proj.cli;

import littlejlib.proj.prp.ProjIcon;
import littlejlib.proj.prp.WsInfoFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.util.List;

/** The workspaces known: code bases and plain-group paths of the settings, plus any folders given. */
@Command(name = "list", mixinStandardHelpOptions = true,
        description = "Every known workspace folder: kind, whether it has wsinfo.json, whether it has an icon")
public final class WorkspaceListCmd implements Runnable {

    @Parameters(arity = "0..*", paramLabel = "<dir>", description = "More folders to include")
    List<String> dirs = List.of();

    @Override
    public void run() {
        WorkspaceCli.known(dirs).forEach((path, implied) -> {
            var w = WsInfoFile.read(path);
            var kind = w != null && w.kind() != null ? w.kind() : implied == null ? "?" : implied + " (implied)";
            var icon = w == null ? "-" : ProjIcon.current(path, w) != null ? "icon" : "no icon";
            PrpCommands.OUT.println("%-18s %-9s %-8s %s%s".formatted(kind, w != null ? "wsinfo" : "no wsinfo", icon, path,
                    java.nio.file.Files.isDirectory(path) ? "" : "   (not reachable)"));
        });
    }
}
