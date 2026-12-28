package littlejlib.proj.cli;

import littlejlib.proj.claude.ClaudeHomes;
import littlejlib.proj.track.Budget;
import littlejlib.proj.track.Conversation;
import littlejlib.proj.track.MetaFile;
import littlejlib.proj.track.Now;
import littlejlib.proj.track.PrpRefs;
import littlejlib.proj.track.Recall;
import littlejlib.proj.track.RecallSource;
import littlejlib.proj.track.Session;
import littlejlib.proj.track.Timeline;
import littlejlib.proj.track.Views;
import littlejlib.proj.track.Waiting;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Parameters;

/**
 * What a new session needs from the previous one, within a token budget: where the PRP stands, then
 * the previous session's conversation (the human's words and Claude's text replies, no tool calls,
 * no tool output, no code). Replaces "read the last 10 percent of the log".
 */
@Command(name = "recall", header = {"Use this first when you begin or go on with a PRP: it prints where the PRP stands, its open todos and what was said in the session before yours.",
                    "",
                    "  proj prp recall 4",
                    "  proj prp recall 4 --list          its sessions with the time of the last sign of life; this also shows whether an agent you started has begun",
                    ""})
public class PrpRecallCmd implements Runnable {

    @Parameters(arity = "0..1", paramLabel = "<prp>", description = PrpHelp.PRP_OR_LATEST)
    String index;

    @Option(names = "--budget", paramLabel = "<tokens>", description = "How much to print at most. Left out: " + Recall.DEFAULT_BUDGET + " tokens")
    long budget = Recall.DEFAULT_BUDGET;

    @Option(names = "--session", paramLabel = "<session>", description = "Another session than the one before yours: its id or the first symbols of it")
    String session;

    @Option(names = "--list", description = "Only list the sessions of this PRP that have a conversation, newest first")
    boolean list;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var prpDir = PrpCommands.prpDir(dir);
            var entry = PrpCommands.resolve(prpDir, index);
            var all = RecallSource.of(prpDir, entry);
            var current = Session.current(null);
            if (list) {
                if (all.isEmpty()) PrpCommands.OUT.println("no session of PRP " + entry.getIndex() + " has a conversation yet. An agent started a minute ago and not here: ask the user to look at its tab");
                all.forEach(s -> PrpCommands.OUT.println(s.sessionId() + "  " + Now.shown(s.modified())
                        + "  " + s.file() + (s.sessionId().equals(current) ? "  (this session)" : "")));
                return;
            }
            var statusShare = Math.max(500, budget / 10);
            var b = new Budget(PrpCommands.OUT, statusShare);
            var notes = Timeline.read(prpDir, entry.getIndex());
            Views.timeline(b, entry, TrackCli.uuid(entry), MetaFile.read(prpDir, entry.getIndex()),
                    notes, false, PrpRefs.of(prpDir));
            b.end();
            var open = Waiting.open(prpDir, TrackCli.uuid(entry));
            if (!open.isEmpty()) {
                var ib = new Budget(PrpCommands.OUT, statusShare);
                var forUser = open.stream().filter(Waiting::forUser).count();
                ib.line("open todos of this PRP: " + open.size() + (forUser > 0 ? ", " + forUser + " waiting for the user (ask them)" : ""));
                var plan = littlejlib.proj.track.Workplan.current(prpDir);
                var prps = PrpRefs.of(prpDir);
                var project = PlanCli.projectName(prpDir);
                for (var i : open) ib.line("  " + littlejlib.proj.track.TodoNames.of(project, i.id(), plan, prps) + "  " + i.type() + "  " + i.status() + "  " + Budget.cut(i.title(), Views.TITLE_SHOWN));
                ib.end();
            }
            PlanCli.sayOpenSent(prpDir, TrackCli.uuid(entry), open.stream().map(i -> i.id()).collect(java.util.stream.Collectors.toSet()));
            var source = RecallSource.pick(all, current, session);
            if (source == null) {
                PrpCommands.OUT.println("(no earlier session of this PRP found" + (all.isEmpty() ? "" : "; only this one")
                        + "; " + ClaudeHomes.searched() + ")");
                return;
            }
            var lost = session != null ? null : RecallSource.lostSince(notes, all, source.sessionId(), current);
            if (lost != null) PrpCommands.OUT.println("(session " + lost + " wrote to this PRP later, but its transcript was not found; "
                    + ClaudeHomes.searched() + ")");
            var c = Conversation.read(source.file());
            PrpCommands.OUT.println();
            PrpCommands.OUT.println("# previous session " + source.sessionId() + "  " + Now.shown(c.first()) + " to " + Now.shown(c.last())
                    + "  (" + c.turns().size() + " turns; tool calls and code left out)");
            Recall.render(c, Math.max(1000, budget - statusShare)).forEach(PrpCommands.OUT::println);
        });
    }
}
