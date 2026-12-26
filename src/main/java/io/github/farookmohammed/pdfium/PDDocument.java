package io.github.farookmohammed.pdfium;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * A PDFium-backed PDF document, with a PDFBox-inspired loading and page API.
 */
public final class PDDocument implements AutoCloseable {
    private final NativePdfium pdfium;
    private final MemorySegment document;
    private final Arena inputArena;
    private final Map<Integer, PDPage> pages = new HashMap<>();
    private volatile boolean closed;

    private PDDocument(NativePdfium pdfium, MemorySegment document, Arena inputArena) {
        this.pdfium = pdfium;
        this.document = document;
        this.inputArena = inputArena;
    }

    /**
     * Opens a PDF from a filesystem path.
     *
     * @param path PDF file path
     * @return loaded document
     */
    public static PDDocument load(Path path) {
        return load(path, null);
    }

    /**
     * Opens a PDF from a filesystem path, optionally using a password.
     *
     * @param path PDF file path
     * @param password PDF password, or {@code null} for an unprotected PDF
     * @return loaded document
     */
    public static PDDocument load(Path path, String password) {
        Objects.requireNonNull(path, "path");
        NativePdfium.LOCK.lock();
        try (Arena arena = Arena.ofConfined()) {
            NativePdfium pdfium = NativePdfium.get();
            MemorySegment pathString = arena.allocateFrom(path.toAbsolutePath().toString());
            MemorySegment passwordString = password == null
                    ? MemorySegment.NULL : arena.allocateFrom(password);
            MemorySegment nativeDocument = pdfium.openDocument(pathString, passwordString);
            if (nativeDocument.equals(MemorySegment.NULL)) {
                throw loadFailure(pdfium, path.toString());
            }
            return new PDDocument(pdfium, nativeDocument, null);
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Opens a PDF from a file.
     *
     * @param file PDF file
     * @return loaded document
     */
    public static PDDocument load(File file) {
        return load(file, null);
    }

    /**
     * Opens a PDF from a file, optionally using a password.
     *
     * @param file PDF file
     * @param password PDF password, or {@code null} for an unprotected PDF
     * @return loaded document
     */
    public static PDDocument load(File file, String password) {
        Objects.requireNonNull(file, "file");
        return load(file.toPath(), password);
    }

    /**
     * Reads a PDF stream without closing the supplied stream.
     *
     * @param input PDF input stream
     * @return loaded document
     * @throws IOException if reading the stream fails
     */
    public static PDDocument load(InputStream input) throws IOException {
        return load(input, null);
    }

    /**
     * Reads a PDF stream without closing the supplied stream.
     *
     * @param input PDF input stream
     * @param password PDF password, or {@code null} for an unprotected PDF
     * @return loaded document
     * @throws IOException if reading the stream fails
     */
    public static PDDocument load(InputStream input, String password) throws IOException {
        Objects.requireNonNull(input, "input");
        return load(input.readAllBytes(), password);
    }

    /**
     * Opens a PDF held in a byte array. The document keeps a native copy until closed.
     *
     * @param bytes PDF bytes
     * @return loaded document
     */
    public static PDDocument load(byte[] bytes) {
        return load(bytes, null);
    }

    /**
     * Opens a PDF held in a byte array, optionally using a password.
     *
     * @param bytes PDF bytes
     * @param password PDF password, or {@code null} for an unprotected PDF
     * @return loaded document
     */
    public static PDDocument load(byte[] bytes, String password) {
        Objects.requireNonNull(bytes, "bytes");
        if (bytes.length == 0) {
            throw new IllegalArgumentException("PDF data must not be empty.");
        }
        Arena inputArena = Arena.ofShared();
        NativePdfium.LOCK.lock();
        try {
            NativePdfium pdfium = NativePdfium.get();
            MemorySegment nativeBytes = inputArena.allocate(bytes.length);
            nativeBytes.copyFrom(MemorySegment.ofArray(bytes));
            MemorySegment nativeDocument;
            try (Arena passwordArena = Arena.ofConfined()) {
                MemorySegment passwordString = password == null
                        ? MemorySegment.NULL : passwordArena.allocateFrom(password);
                nativeDocument = pdfium.openMemoryDocument(nativeBytes, bytes.length, passwordString);
            }
            if (nativeDocument.equals(MemorySegment.NULL)) {
                throw loadFailure(pdfium, "in-memory PDF");
            }
            return new PDDocument(pdfium, nativeDocument, inputArena);
        } catch (RuntimeException error) {
            inputArena.close();
            throw error;
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Returns the number of pages.
     *
     * @return number of pages in the PDF
     */
    public int getNumberOfPages() {
        NativePdfium.LOCK.lock();
        try {
            ensureOpen();
            return pdfium.pageCount(document);
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Returns the page at a zero-based index, loading and caching its native handle.
     *
     * @param pageIndex zero-based page index
     * @return page wrapper
     */
    public PDPage getPage(int pageIndex) {
        NativePdfium.LOCK.lock();
        try {
            ensureOpen();
            int pageCount = pdfium.pageCount(document);
            if (pageIndex < 0 || pageIndex >= pageCount) {
                throw new IndexOutOfBoundsException(
                        "Page index " + pageIndex + " outside [0, " + pageCount + ").");
            }
            return pages.computeIfAbsent(pageIndex, index -> {
                MemorySegment nativePage = pdfium.openPage(document, index);
                if (nativePage.equals(MemorySegment.NULL)) {
                    throw new PdfiumException("PDFium could not load page " + index + ".");
                }
                return new PDPage(this, pdfium, index, nativePage);
            });
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Returns whether this document has been closed.
     *
     * @return true if closed
     */
    public boolean isClosed() {
        return closed;
    }

    @Override
    public void close() {
        NativePdfium.LOCK.lock();
        try {
            if (closed) {
                return;
            }
            closed = true;
            for (PDPage page : new ArrayList<>(pages.values())) {
                page.closeNative();
            }
            pages.clear();
            pdfium.closeDocument(document);
            if (inputArena != null) {
                inputArena.close();
            }
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    void ensureOpen() {
        if (closed) {
            throw new IllegalStateException("The PDF document is closed.");
        }
    }

    private static PdfiumException loadFailure(NativePdfium pdfium, String source) {
        int error = pdfium.lastError();
        String reason = switch (error) {
            case 1 -> "unknown error";
            case 2 -> "file not found or could not be opened";
            case 3 -> "invalid PDF format";
            case 4 -> "incorrect password or unsupported security";
            case 5 -> "unsupported security scheme";
            case 6 -> "page loading error";
            default -> "PDFium error " + error;
        };
        return new PdfiumException("Could not load " + source + ": " + reason + ".");
    }
}
