package littlejlib.proj.self;

import littlejlib.proj.util.Native;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;
import java.util.function.IntSupplier;

/**
 * Runs a self-management command (install, update, uninstall). Started from a terminal its text goes to the terminal as
 * always. Started without one (Win+R, a shortcut, Explorer) the text is collected and shown in a message box at the end,
 * because the console that Windows opens for such a start vanishes the moment the process exits.
 */
public final class Windowed {
    private Windowed() { }

    private static boolean windows() {
        return System.getProperty("os.name", "").toLowerCase().contains("win");
    }

    /** True when no terminal is showing this process's text: no console, or a console made just for this process. */
    static boolean noTerminal() {
        if (!windows()) return false;
        try {
            var linker = Linker.nativeLinker();
            var kernel32 = SymbolLookup.libraryLookup("kernel32", Arena.global());
            var window = (MemorySegment) linker.downcallHandle(kernel32.find("GetConsoleWindow").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.ADDRESS)).invokeExact();
            if (window.equals(MemorySegment.NULL)) return true;
            try (var arena = Arena.ofConfined()) {
                var ids = arena.allocate(ValueLayout.JAVA_INT, 4);
                var count = (int) linker.downcallHandle(kernel32.find("GetConsoleProcessList").orElseThrow(),
                        FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT))
                        .invokeExact(ids, 4);
                return count == 1;
            }
        } catch (Throwable t) {
            return false;
        }
    }

    /** Runs the command, shows its text in a window when there is no terminal, returns its exit code. */
    public static int run(String title, IntSupplier command) {
        if (!noTerminal()) return command.getAsInt();
        var out = System.out;
        var err = System.err;
        var text = new ByteArrayOutputStream();
        var sink = new PrintStream(text, true, StandardCharsets.UTF_8);
        System.setOut(sink);
        System.setErr(sink);
        int code;
        try {
            code = command.getAsInt();
        } catch (RuntimeException e) {
            sink.println("proj: " + e);
            code = 1;
        } finally {
            System.setOut(out);
            System.setErr(err);
        }
        var message = text.toString(StandardCharsets.UTF_8).strip();
        if (message.isEmpty()) message = code == 0 ? "Done." : "Failed.";
        show(title, message, code != 0);
        return code;
    }

    static void show(String title, String message, boolean error) {
        try (var arena = Arena.ofConfined()) {
            var user32 = SymbolLookup.libraryLookup("user32", arena);
            var box = Linker.nativeLinker().downcallHandle(user32.find("MessageBoxW").orElseThrow(),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS,
                            ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            // MB_OK | MB_ICONERROR (0x10) or MB_ICONINFORMATION (0x40) | MB_SETFOREGROUND (0x10000)
            var flags = (error ? 0x10 : 0x40) | 0x10000;
            var result = (int) box.invokeExact(MemorySegment.NULL, wide(arena, message), wide(arena, title), flags);
        } catch (Throwable t) {
            System.err.println("proj: could not show a window: " + t);
        }
    }

    private static MemorySegment wide(Arena arena, String s) {
        var bytes = (s + "\0").getBytes(StandardCharsets.UTF_16LE);
        return arena.allocate(bytes.length).copyFrom(MemorySegment.ofArray(bytes));
    }
}
