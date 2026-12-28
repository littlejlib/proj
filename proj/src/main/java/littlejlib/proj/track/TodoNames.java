package littlejlib.proj.track;

import java.io.IOException;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/**
 * What a todo is called where it is shown: {@code billing-2J#37}, or {@code billing#37} without a PRP.
 * The PRP number (base34) comes from the list, else from that project's files. The todo number is decimal.
 */
public final class TodoNames {

    private final Map<String, String> listed = new HashMap<>();
    private final Map<Path, PrpRefs> read = new HashMap<>();

    public static TodoNames load() throws IOException {
        var out = new TodoNames();
        for (var l : GlobalIndex.read()) if (l.uuid() != null) out.listed.put(l.uuid(), l.number());
        return out;
    }

    public static String of(String project, long id, String prpNumber) {
        return project + (prpNumber == null ? "" : "-" + prpNumber.replaceFirst("^0+(?=.)", "")) + "#" + id;
    }

    /** Of one folder, whose PRPs are at hand. */
    public static String of(String project, long id, Map<Long, Item> all, PrpRefs prps) {
        var i = all.get(id);
        var e = i == null ? null : prps.get(i.prp());
        return of(project, id, e == null ? null : e.getIndex());
    }

    public String of(String project, Path prpDir, Item item) {
        return of(project, item.id(), number(prpDir, item.prp()));
    }

    synchronized String number(Path prpDir, String uuid) {
        if (uuid == null) return null;
        var n = listed.get(uuid);
        if (n != null) return n;
        var e = read.computeIfAbsent(prpDir, d -> {
            try {
                return PrpRefs.of(d);
            } catch (IOException x) {
                return new PrpRefs();
            }
        }).get(uuid);
        return e == null ? null : e.getIndex();
    }
}
