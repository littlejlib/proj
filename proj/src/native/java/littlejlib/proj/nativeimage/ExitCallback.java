package littlejlib.proj.nativeimage;

import org.graalvm.nativeimage.c.function.CFunctionPointer;
import org.graalvm.nativeimage.c.function.InvokeCFunctionPointer;

/** jr's {@code void(*)(void)}, called when the app exits through System.exit (GraalVM's exit skips jr's own exit hook). */
public interface ExitCallback extends CFunctionPointer {
    @InvokeCFunctionPointer
    void invoke();
}
