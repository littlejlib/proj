package littlejlib.proj.cli;

import littlejlib.proj.prp.PrpHead;
import littlejlib.proj.prp.PrpState;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/** Sets {@code prp_status} in a PRP's head. Closing a PRP is this, never a rename. */
@Command(name = "set-status", header = {"Use this when the user pauses a PRP, takes it up again or drops it. Most other changes proj makes by itself from your notes.",
                    "A PRP that is done is closed with a note that says why: proj prp note 4 \"<why>\" -k closed",
                    "",
                    "  proj prp set-status 4 on_hold             paused",
                    "  proj prp set-status 4 in_progress         taken up again",
                    "  proj prp set-status 4 cancelled           will not be done",
                    ""})
public class PrpSetStatusCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<prp>", description = PrpHelp.PRP)
    String index;

    @Parameters(index = "1", paramLabel = "<status>", description = {"One of: ${sys:proj.prp.statuses}", "in_review = built, the user has yet to confirm; blocked = something outside is missing"})
    String value;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var state = PrpState.require(value);
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            PrpHead.setStatus(entry.getMainFile(), state);
            PrpCommands.OUT.println(entry.getIndex() + "  prp_status: " + state.key());
            if (state == PrpState.CLOSED) PrpCommands.ERR.println("Say why it is done: proj prp note " + entry.getIndex() + " \"<why>\" -k closed. If not done in this session yet: proj prp logs "
                    + entry.getIndex() + " and proj prp instructions " + entry.getIndex());
            if ("closed".equals(state.key()) || "cancelled".equals(state.key()))
                PlanCli.sayOpenSent(prpDir, TrackCli.uuid(entry), java.util.Set.of());
        });
    }
}
