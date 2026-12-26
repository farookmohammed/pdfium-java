package io.github.farookmohammed.pdfium;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.io.InputStream;
import org.junit.jupiter.api.Test;

class PDDocumentTest {
    @Test
    void rejectsEmptyPdfBytesBeforeLoadingNativeLibrary() {
        assertThrows(IllegalArgumentException.class, () -> PDDocument.load(new byte[0]));
    }

    @Test
    void rejectsNullPdfBytes() {
        assertThrows(NullPointerException.class, () -> PDDocument.load((byte[]) null));
    }

    @Test
    void rejectsNullInputStream() {
        assertThrows(NullPointerException.class, () -> PDDocument.load((InputStream) null));
    }

    @Test
    void propagatesInputStreamReadFailure() {
        InputStream broken = new InputStream() {
            @Override
            public int read() throws IOException {
                throw new IOException("read failed");
            }
        };
        assertThrows(IOException.class, () -> PDDocument.load(broken));
    }

}
