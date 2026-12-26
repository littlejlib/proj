package littlejlib.proj.cli;

import littlejlib.proj.track.Now;
import littlejlib.proj.track.Session;
import littlejlib.proj.track.Timeline;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

import java.util.List;

/** Adds one line to a PRP's timeline. This is how an agent records status now, instead of editing NN-prp.status.md. */
@Command(name = "note", header = {"Use this when something happened that a later session must know. One line; details go into a file named with --ref.",
                    "Something still to be done, or a question for the user, is not a note: proj prp plan add",
                    "",
                    "  proj prp note 4 \"Totals are rounded once, at the end\" -k decision",
                    "  proj prp note 4 \"Import of 200 files runs\" -k tested --ref prp/000402-test.md",
                    "  proj prp note 4 \"PDF export is in use\" -k closed          closes the PRP",
                    ""})
public class PrpNoteCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<prp>", description = PrpHelp.PRP)
    String index;

    @Parameters(index = "1..*", arity = "1..*", paramLabel = "<text>", description = "The note, one line of at most " + Timeline.MAX_TEXT + " characters")
    List<String> text;

    @Option(names = {"-k", "--kind"}, paramLabel = "<kind>", description = {
            "decision  the user decided or answered something",
            "scope     the user made the PRP larger, smaller or different",
            "built     you built it",
            "tested    you ran it for real and it worked",
            "confirmed the user said that it works",
            "stalled   it cannot go on",
            "handover  what the next session must do first",
            "closed    the PRP is done; this closes it",
            "Left out: note. All kinds: ${sys:proj.note.kinds}"})
    String kind;

    @Option(names = "--ref", paramLabel = "<ref>", description = "A file, commit, todo or PRP with the details; may be repeated")
    List<String> refs;

    @Option(names = "--session", paramLabel = "<session>", description = PrpHelp.SESSION)
    String session;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            PrpCommands.sayProject(prpDir);
            var n = Timeline.add(prpDir, entry.getIndex(), TrackCli.uuid(entry), kind, String.join(" ", text), refs,
                    Session.current(session));
            littlejlib.proj.prp.PrpHead.onWork(entry.getMainFile(), n.kind());
            PrpCommands.OUT.println(entry.getIndex() + "  " + Now.shown(n.at()) + "  " + n.kind() + "  " + n.text());
            if ("question".equals(n.kind())) PrpCommands.ERR.println("nobody is shown this question. For the user to be asked: proj prp plan add \"<question>\" -t discuss -p " + entry.getIndex());
            if ("closed".equals(n.kind())) PrpCommands.ERR.println("PRP " + entry.getIndex() + " is closed. If not done in this session yet: proj prp logs " + entry.getIndex() + " and proj prp instructions " + entry.getIndex());
            if ("closed".equals(n.kind())) PlanCli.sayOpenSent(prpDir, TrackCli.uuid(entry), java.util.Set.of());
        });
    }
}
