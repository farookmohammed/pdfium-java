package io.github.farookmohammed.pdfium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class PdfiumNativeApiTest {
    private final PdfiumNativeApi api = PdfiumNativeApi.getInstance();

    @Test
    void rejectsNullSymbolWithoutLoadingNativeLibrary() {
        assertThrows(NullPointerException.class, () -> api.hasFunction(null));
    }

    @Test
    void rejectsNullFunctionArgumentsWithoutLoadingNativeLibrary() {
        assertThrows(NullPointerException.class, () -> api.bindFunction(null, null));
    }

    @Test
    void runsBothOperationShapesUnderThePublicLockApi() {
        assertEquals("bound", api.withExclusiveAccess(() -> "bound"));
        api.withExclusiveAccess(() -> { });
    }
}
