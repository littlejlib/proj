package littlejlib.proj.daemon;

import littlejlib.proj.Settings;
import littlejlib.proj.group.Groups;
import littlejlib.proj.group.ProjectGroup;
import littlejlib.proj.track.GlobalIndex;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Keeps the list behind {@code proj prp find} fresh while the daemon runs, so that no command has to walk
 * folders: the code folders hourly, the others (network drives) once a day, one after the other on a
 * thread of the lowest priority.
 */
final class PrpListRefresh {

    static final int CHECK_MINUTES = 5, CODE_MINUTES = 60, OTHER_MINUTES = 24 * 60;

    /** Per group, when it was last read or tried: a failing drive waits for its next turn like any other. */
    final Map<String, Long> readAt = new ConcurrentHashMap<>();

    final ScheduledExecutorService pool = Executors.newSingleThreadScheduledExecutor(r -> {
        var t = new Thread(r, "Prp-List-Refresh");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    void start() {
        pool.scheduleWithFixedDelay(this::tick, 4, CHECK_MINUTES, TimeUnit.MINUTES);
    }

    void stop() {
        pool.shutdownNow();
    }

    void tick() {
        var settings = new littlejlib.proj.SettingsManager().loadSettings();
        if (settings != null) tick(settings, System.currentTimeMillis());
    }

    void tick(Settings settings, long now) {
        var code = Groups.code(settings);
        if (GlobalIndex.ageMinutes() >= CODE_MINUTES && due(code, now, CODE_MINUTES) && read(code, now)) GlobalIndex.codeWasRead();
        for (var g : Groups.plain(settings)) if (due(g, now, OTHER_MINUTES)) read(g, now);
    }

    boolean due(ProjectGroup g, long now, int minutes) {
        var last = readAt.containsKey(g.slug()) ? readAt.get(g.slug()) : GlobalIndex.readAt(g.slug());
        return now - last >= minutes * 60_000L;
    }

    boolean read(ProjectGroup g, long now) {
        readAt.put(g.slug(), now);
        var whole = true;
        for (var base : g.existingBasePaths()) {
            try {
                if (!GlobalIndex.refresh(base, g.depth())) {
                    whole = false;
                    Server.log("prp list: " + base + " came back nearly empty, kept what was known");
                }
            } catch (Exception e) {
                whole = false;
                Server.log("prp list: " + base + ": " + e);
            }
        }
        if (whole) GlobalIndex.markRead(g.slug());
        return whole;
    }
}
