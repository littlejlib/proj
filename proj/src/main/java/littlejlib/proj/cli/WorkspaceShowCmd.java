package littlejlib.proj.cli;

import littlejlib.proj.prp.ProjIcon;
import littlejlib.proj.prp.WsInfo;
import littlejlib.proj.prp.WsInfoFile;
import picocli.CommandLine.Command;
import picocli.CommandLine.Parameters;

import java.nio.file.Path;

/** What wsinfo.json says about one workspace folder, and the icon file shown for it. */
@Command(name = "show", mixinStandardHelpOptions = true, description = "Show the wsinfo.json of a workspace folder")
public final class WorkspaceShowCmd implements Runnable {

    @Parameters(index = "0", paramLabel = "<dir>", description = "The workspace folder")
    String dir;

    @Override
    public void run() {
        var path = WorkspaceCli.norm(dir);
        var w = WsInfoFile.read(path);
        if (w == null) {
            PrpCommands.ERR.println("no " + WsInfoFile.NAME + " in " + path + " (proj workspace init creates it)");
            System.exit(1);
            return;
        }
        print(path, w);
    }

    static void print(Path path, WsInfo w) {
        var shown = ProjIcon.current(path, w);
        PrpCommands.OUT.println("folder     " + path);
        PrpCommands.OUT.println("uuid       " + nz(w.uuid()));
        PrpCommands.OUT.println("name       " + nz(w.name()));
        PrpCommands.OUT.println("shortName  " + nz(w.shortName()));
        PrpCommands.OUT.println("kind       " + nz(w.kind()));
        PrpCommands.OUT.println("style      " + nz(w.style()));
        PrpCommands.OUT.println("icon       " + (w.icon() == null ? "" : w.icon().toString()));
        PrpCommands.OUT.println("shown      " + (shown == null ? "none" : shown));
    }

    static String nz(String s) {
        return s == null ? "" : s;
    }
}
