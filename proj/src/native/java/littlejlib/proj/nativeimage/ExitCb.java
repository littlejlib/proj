package littlejlib.proj.nativeimage;

import org.graalvm.nativeimage.c.function.CFunctionPointer;
import org.graalvm.nativeimage.c.function.InvokeCFunctionPointer;

/** The host's C function called when the app ends the process with System.exit. */
public interface ExitCb extends CFunctionPointer {
    @InvokeCFunctionPointer
    void invoke();
}
