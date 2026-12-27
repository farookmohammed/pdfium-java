package io.github.farookmohammed.pdfium;

import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.invoke.MethodHandle;
import java.util.Objects;
import java.util.function.Supplier;

/**
 * Low-level access to every function exported by the configured PDFium library.
 *
 * <p>PDFium's native API evolves independently of this Java wrapper. This class
 * allows applications to bind newer, experimental, optional, or otherwise
 * not-yet-wrapped PDFium functions directly using the FFM API.</p>
 *
 * <p>Function descriptors must exactly match the PDFium C declaration and
 * platform C ABI. PDFium functions are not thread-safe; invoke native handles
 * inside {@link #withExclusiveAccess(Supplier)}. The application's PDFium
 * library must export the requested function and be built with any optional
 * feature (such as XFA) that the function requires.</p>
 */
public final class PdfiumNativeApi {
    private static final PdfiumNativeApi INSTANCE = new PdfiumNativeApi();

    private PdfiumNativeApi() {
    }

    /**
     * Returns the process-wide FFM access point for the library selected by
     * {@code -Dpdfium.library} (or the default native library name {@code pdfium}).
     *
     * @return PDFium native API access
     */
    public static PdfiumNativeApi getInstance() {
        return INSTANCE;
    }

    /**
     * Returns the platform's native linker for constructing C-compatible
     * function descriptors and callbacks.
     *
     * @return native linker
     */
    public Linker linker() {
        return Linker.nativeLinker();
    }

    /**
     * Checks whether the configured PDFium shared library exports a symbol.
     * Initializing this API also initializes PDFium, if it has not already
     * been initialized by this library.
     *
     * @param functionName exported C function name
     * @return true if the symbol is exported
     */
    public boolean hasFunction(String functionName) {
        Objects.requireNonNull(functionName, "functionName");
        return NativePdfium.get().hasFunction(functionName);
    }

    /**
     * Resolves an exported PDFium function and creates a downcall handle.
     *
     * <p>Use the corresponding PDFium public header to define the descriptor.
     * For example, {@code FPDF_GetPageCount(FPDF_DOCUMENT)} can be bound using
     * {@code FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS)}.</p>
     *
     * @param functionName exported C function name
     * @param descriptor exact C ABI function descriptor
     * @return downcall handle for the function
     * @throws PdfiumException if the configured library does not export the symbol
     */
    public MethodHandle bindFunction(String functionName, FunctionDescriptor descriptor) {
        Objects.requireNonNull(functionName, "functionName");
        Objects.requireNonNull(descriptor, "descriptor");
        return NativePdfium.get().bindFunction(functionName, descriptor);
    }

    /**
     * Runs an operation while holding the same process-wide lock used by this
     * library's high-level API. Use this around direct native-handle calls.
     *
     * @param <T> result type
     * @param operation native operation to run
     * @return operation result
     */
    public <T> T withExclusiveAccess(Supplier<T> operation) {
        Objects.requireNonNull(operation, "operation");
        NativePdfium.LOCK.lock();
        try {
            return operation.get();
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Runs an operation while holding the process-wide PDFium lock.
     *
     * @param operation native operation to run
     */
    public void withExclusiveAccess(Runnable operation) {
        Objects.requireNonNull(operation, "operation");
        NativePdfium.LOCK.lock();
        try {
            operation.run();
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }
}
