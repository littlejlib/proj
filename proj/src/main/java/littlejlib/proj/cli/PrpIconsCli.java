package littlejlib.proj.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

/** {@code proj prp icons}: the icon objects of proj.json files. */
@Command(name = "icons", mixinStandardHelpOptions = true,
        description = "The icon objects of proj.json files (migrate)",
        subcommands = {PrpIconsMigrateCmd.class}, synopsisSubcommandLabel = "COMMAND")
public final class PrpIconsCli implements Runnable {

    @Override
    public void run() {
        new CommandLine(this).usage(System.err);
    }
}
