package littlejlib.proj.cli;

import picocli.CommandLine;
import picocli.CommandLine.Command;

/** {@code proj prp icons}: the icon objects of proj.json files. */
@Command(name = "icons", mixinStandardHelpOptions = true,
        header = {"Upkeep: turns the old form of project icons in proj.json into the new one.",
                    ""},
        subcommands = {PrpIconsMigrateCmd.class}, synopsisSubcommandLabel = "COMMAND")
public final class PrpIconsCli implements Runnable {

    @Override
    public void run() {
        new CommandLine(this).usage(System.err);
    }
}
