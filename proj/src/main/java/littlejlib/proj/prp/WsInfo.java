package littlejlib.proj.prp;

import datapotter.datahelper.Data;

/** {@code wsinfo.json} at the root of a workspace folder: what the workspace is called and looks like. */
@Data
public final class WsInfo extends WsInfo_A {

    public static final java.util.List<String> KINDS = java.util.List.of("coding", "office", "journal"),
            STYLES = java.util.List.of("logseq", "obsidian");

    String uuid;       // same form as the uuid of proj.json
    String name;
    String shortName;
    IconSpec icon;     // relpath is relative to the workspace folder
    String kind;       // coding, office or journal
    String style;      // for a journal: logseq or obsidian
}
