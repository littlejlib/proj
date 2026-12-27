package littlejlib.proj.cli;

import littlejlib.proj.report.Jq;
import littlejlib.proj.report.ReportBuilder;
import littlejlib.proj.report.ReportQuery;
import littlejlib.proj.report.ReportText;
import littlejlib.proj.track.WorkGraph;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

import java.util.LinkedHashMap;
import java.util.List;

/** The work items of one or several projects as one graph: what waits on the user, what can start, the path to a goal. */
@Command(name = "report", header = {"Use this to see the plans of several projects as one picture: what waits for the user, what can start now, the way to a goal. For one project, plan list is enough.",
                    "",
                    "  proj prp plan report --with billing,exporter",
                    "  proj prp plan report --with billing,exporter --goal billing#31",
                    "  proj prp plan report --with billing,exporter --format json --jq '.items[] | select(.startNow) | .key'",
                    "  proj prp plan report --with billing,exporter --url        the page where the user can read and answer it",
                    ""})
public class PlanReportCmd implements Runnable {

    @Option(names = "--with", paramLabel = "<projects>", description = "Names of projects, with commas between. Left out: this project")
    List<String> with;

    @Option(names = "--no-follow", description = "Leave out the projects that todos point at")
    boolean noFollow;

    @Option(names = "--prp", paramLabel = "<prps>", description = "Only todos of these PRPs, written with the project: billing-4")
    List<String> prp;

    @Option(names = "--goal", paramLabel = "<todo>", description = "Show the way to this todo: billing#31")
    String goal;

    @Option(names = "--tag", paramLabel = "<tags>", description = "Only these: ${sys:proj.todo.tags}")
    List<String> tag;

    @Option(names = "--done", description = "Also todos that are done or dropped")
    boolean done;

    @Option(names = "--panel", paramLabel = "<parts>", description = "With md, only these parts: waiting, ready, doing, path, resources, problems, loose")
    List<String> panel;

    @Option(names = "--format", defaultValue = "md", paramLabel = "<format>", description = "md (when left out), json, jsonl (one todo per line), html (a copy for the record; --url gives the live page)")
    String format;

    @Option(names = "--jq", paramLabel = "<program>", description = "Filter the json with a jq program; no separate jq is needed")
    String jq;

    @Option(names = "--pretty", description = "Indent the json")
    boolean pretty;

    @Option(names = "--url", description = "Print the address of the live page")
    boolean url;

    @Option(names = "--open", description = "Open the live page in the browser")
    boolean open;

    @Option(names = {"-d", "--dir"}, paramLabel = "<folder>", description = PrpHelp.DIR)
    String dir;

    @Override
    public void run() {
        TrackCli.run(() -> {
            var params = new LinkedHashMap<String, String>();
            if (with != null) params.put("with", String.join(",", with));
            if (noFollow) params.put("follow", "0");
            if (prp != null) params.put("prp", String.join(",", prp));
            if (goal != null) params.put("goal", goal);
            if (tag != null) params.put("tag", String.join(",", tag));
            if (done) params.put("done", "1");
            if (panel != null) params.put("panel", String.join(",", panel));
            var q = ReportQuery.of(params);
            var here = with == null ? PrpCommands.prpDir(dir).getParent() : null;
            if (url || open) {
                if (with == null) params.put("with", littlejlib.proj.track.ProjectScope.resolve(here.toString()).name());
                var port = new littlejlib.proj.SettingsManager().loadSettings().getReportPort();
                var link = "http://127.0.0.1:" + port + littlejlib.proj.report.ReportPage.url("/report", ReportQuery.of(params).params());
                PrpCommands.OUT.println(link);
                try (var s = new java.net.Socket()) {
                    s.connect(new java.net.InetSocketAddress(java.net.InetAddress.getLoopbackAddress(), port), 500);
                } catch (java.io.IOException e) {
                    PrpCommands.ERR.println("nothing answers on port " + port + ": start the daemon (proj daemon start), or check reportPort in settings");
                    return;
                }
                if (open) new ProcessBuilder(System.getProperty("os.name").startsWith("Windows")
                        ? List.of("cmd", "/c", "start", "", link) : List.of("open", link)).start();
                return;
            }
            var data = ReportBuilder.build(q, here, WorkGraph::readPrps);
            if (jq != null) {
                for (var line : Jq.run(ReportText.json(data, false), jq)) PrpCommands.OUT.println(line);
                return;
            }
            PrpCommands.OUT.print(switch (format) {
                case "json" -> ReportText.json(data, pretty) + "\n";
                case "jsonl" -> ReportText.jsonl(data);
                case "md" -> ReportText.markdown(data, q.panels());
                case "html" -> littlejlib.proj.report.ReportPage.render(data, q, null);
                default -> throw new IllegalArgumentException("--format is md, json, jsonl or html");
            });
        });
    }
}
