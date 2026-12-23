package littlejlib.proj.hib;

import module java.base;

import littlejlib.proj.Settings;
import littlejlib.proj.cct.action.ShellKind;
import littlejlib.proj.cct.export.SessionRead;
import littlejlib.proj.claude.ClaudeHomes;
import littlejlib.proj.prp.AgentExe;
import littlejlib.proj.prp.PrpPrompt;
import littlejlib.proj.terminal.RunOutcome;
import littlejlib.proj.terminal.TerminalRunner;

/**
 * A new tab in the conversation's folder running {@code claude --resume <id> --name "<name>"}, in the
 * permission mode the conversation last had - never a wider one taken from settings - and with
 * CLAUDE_CONFIG_DIR set when its transcript is in another Claude home than {@code ~/.claude}.
 */
public final class Restorer {

    private Restorer() { }

    static final Pattern MODE = Pattern.compile("\"permissionMode\":\"([A-Za-z]+)\"");
    static final int TAIL = 1 << 20;

    public static String command(HibRecord r, Settings settings) {
        return command(r, settings, null);
    }

    /** @param model haiku, sonnet, opus or a model id to restore ON; null keeps the user's default */
    public static String command(HibRecord r, Settings settings, String model) {
        return command(r, settings, model, null);
    }

    /** @param exe the program to restore ON (fclaude ...); null keeps the template's own */
    public static String command(HibRecord r, Settings settings, String model, String exe) {
        var line = new StringBuilder(PrpPrompt.program(settings, exe)).append(" --resume ").append(r.sessionId());
        var flag = PrpPrompt.modelFlag(model);
        if (!flag.isEmpty()) line.append(' ').append(flag);
        var mode = r.permissionMode() != null ? r.permissionMode() : transcript(r).map(Restorer::lastPermissionMode).orElse(null);
        if ("bypassPermissions".equals(mode)) line.append(' ').append(PrpPrompt.SKIP_PERMISSIONS);
        else if (mode != null && !mode.isBlank() && !"default".equals(mode)) line.append(" --permission-mode ").append(mode);
        if (r.name() != null && !r.name().isBlank()) line.append(" --name \"").append(r.name()).append('"');
        var home = !AgentExe.isDefault(exe) ? null : r.claudeHome() != null ? Path.of(r.claudeHome()) : ClaudeHomes.toSet(transcript(r).orElse(null));
        return ShellKind.script().in(home, line.toString());
    }

    /** claude-code prunes old transcripts; without one, --resume has nothing to resume and the log is all there is. */
    public static boolean transcriptExists(HibRecord r) {
        return transcript(r).isPresent();
    }

    static Optional<Path> transcript(HibRecord r) {
        if (r.cwd() == null) return Optional.empty();
        return SessionRead.sessionsOfDirectory(Path.of(r.cwd())).stream()
                .filter(p -> r.sessionId().equals(SessionRead.sessionIdOf(p))).findFirst();
    }

    public static RunOutcome restore(HibRecord r, Settings settings) {
        return restore(r, settings, null);
    }

    public static RunOutcome restore(HibRecord r, Settings settings, String model) {
        return restore(r, settings, model, null);
    }

    public static RunOutcome restore(HibRecord r, Settings settings, String model, String exe) {
        var outcome = TerminalRunner.outcomeOf(null, Path.of(r.cwd()), command(r, settings, model, exe), "hib-restore",
                settings, r.name(), true);
        if (outcome != RunOutcome.FAILED) {
            r.state(HibRecord.RESTORED).restoredAt(System.currentTimeMillis());
            HibStore.append(r);
        }
        return outcome;
    }

    /** The last permission mode written into the transcript, from its final megabyte. */
    public static String lastPermissionMode(Path transcript) {
        try (var ch = FileChannel.open(transcript, StandardOpenOption.READ)) {
            var from = Math.max(0, ch.size() - TAIL);
            var buf = ByteBuffer.allocate((int) (ch.size() - from));
            ch.read(buf, from);
            var m = MODE.matcher(new String(buf.array(), 0, buf.position(), StandardCharsets.UTF_8));
            String last = null;
            while (m.find()) last = m.group(1);
            return last;
        } catch (IOException e) {
            return null;
        }
    }
}
