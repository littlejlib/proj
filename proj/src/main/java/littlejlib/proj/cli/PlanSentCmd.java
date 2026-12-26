package littlejlib.proj.cli;

import littlejlib.proj.track.Session;
import littlejlib.proj.track.Todos;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

@Command(name = "sent", header = {"Use this to see what your PRP gave away: every todo it sent, in all projects, unfinished and longest untouched first.",
                    "",
                    "  proj prp plan sent",
                    "  proj prp plan sent 4",
                    ""})
public class PlanSentCmd implements Runnable {

    @Parameters(arity = "0..1", paramLabel = "<prp>", description = "The sending PRP: 4, exporter-4 or a uuid. Left out: the PRP this session works on")
    String prp;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var here = PrpCommands.prpDir(dir);
            var uuid = prp != null ? PlanCli.sender(here, prp) : Todos.prpOfSession(Session.current(null), here);
            if (uuid == null) throw new IllegalArgumentException("this session is on no PRP: proj prp plan sent <PRP>");
            var labels = Todos.prpLabels(here);
            var sent = Todos.sent(Todos.all(here), uuid);
            PrpCommands.OUT.println(sent.size() + " sent by " + Todos.label(labels, uuid) + ", "
                    + sent.stream().filter(r -> Todos.live(r.item())).count() + " unfinished (token, status, untouched, done by, title)");
            sent.forEach(r -> PrpCommands.OUT.println(Todos.line(r, labels)));
        });
    }
}
