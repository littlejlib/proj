package littlejlib.proj.cli;

import littlejlib.proj.SettingsManager;
import littlejlib.proj.group.Groups;
import picocli.CommandLine;
import picocli.CommandLine.Command;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@code proj workspace}: the base folders (a code folder, a Drive folder, a home folder, a journal
 * graph) and their {@code wsinfo.json}, which gives each a name, a kind and an icon.
 */
@Command(name = "workspace", mixinStandardHelpOptions = true,
        description = "Workspace folders and their wsinfo.json (init, list, show, icons)",
        subcommands = {WorkspaceInitCmd.class, WorkspaceListCmd.class, WorkspaceShowCmd.class,
                WorkspaceIconsCli.class},
        synopsisSubcommandLabel = "COMMAND")
public final class WorkspaceCli implements Runnable {

    @Override
    public void run() {
        new CommandLine(this).usage(System.err);
    }

    /** Every workspace known: the code bases, the paths of the plain groups, then the extra folders. Folder to the kind it implies. */
    static Map<Path, String> known(List<String> extra) {
        var settings = new SettingsManager().loadSettings();
        var out = new LinkedHashMap<Path, String>();
        settings.getCodeRepoBases().forEach(b -> out.putIfAbsent(norm(b.getPath()), "coding"));
        Groups.plain(settings).forEach(g -> g.paths().forEach(p -> out.putIfAbsent(norm(p), "office")));
        extra.forEach(p -> out.putIfAbsent(norm(p), null));
        return out;
    }

    static Path norm(String p) {
        return Path.of(p).toAbsolutePath().normalize();
    }
}
