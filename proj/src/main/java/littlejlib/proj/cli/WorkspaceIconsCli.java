package littlejlib.proj.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

/** {@code proj workspace icons}: the icon cache of workspaces and projects. */
@Command(name = "icons", mixinStandardHelpOptions = true, description = "Icons of projects and workspaces (refresh)",
        subcommands = {WorkspaceIconsRefreshCmd.class}, synopsisSubcommandLabel = "COMMAND")
public final class WorkspaceIconsCli implements Runnable {

    @Override
    public void run() {
        new CommandLine(this).usage(System.err);
    }
}
