package littlejlib.proj.cli;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.prp.IconMigration;
import littlejlib.proj.prp.ProjFile;
import littlejlib.proj.prp.ProjIcon;
import littlejlib.proj.prp.WsInfoFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;
import java.util.List;

/**
 * Resolves the icon of every project (a proj.json under the code bases) and every workspace (a
 * wsinfo.json) into {@code ~/littlejlib/proj/icons/<uuid>.png}. What is cached or recently failed is not fetched again.
 */
@Command(name = "refresh", mixinStandardHelpOptions = true,
        description = "Re-resolve the icons of all projects and workspaces into the icon cache")
public final class WorkspaceIconsRefreshCmd implements Runnable {

    @Parameters(arity = "0..*", paramLabel = "<dir>", description = "More workspace folders to include")
    List<String> dirs = List.of();

    @Option(names = "--force", description = "Drop the cached icons and failure markers first")
    boolean force;

    @Override
    public void run() {
        var workspaces = WorkspaceCli.known(dirs);
        var shown = 0;
        var missing = 0;
        for (var path : workspaces.keySet()) {
            var w = WsInfoFile.read(path);
            if (w == null || w.uuid() == null) continue;
            ProjIcon.refresh(path, w, force);
            if (ProjIcon.current(path, w) != null) shown++;
            else missing++;
        }
        var roots = new SettingsManager().loadSettings().getCodeRepoBases().stream()
                .map(b -> Path.of(b.getPath())).toList();
        for (var json : IconMigration.find(roots)) {
            var project = json.getParent().getParent();
            var p = ProjFile.read(project);
            if (p == null || p.uuid() == null) continue;
            ProjIcon.refresh(project, p, force);
            if (ProjIcon.current(project, p) != null) shown++;
            else missing++;
        }
        PrpCommands.OUT.println(shown + " with an icon, " + missing + " without");
    }
}
