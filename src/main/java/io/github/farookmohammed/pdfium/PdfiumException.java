package io.github.farookmohammed.pdfium;

/**
 * Signals a PDFium loading, processing, or native-library failure.
 */
public final class PdfiumException extends RuntimeException {
    /**
     * Creates an exception with a descriptive message.
     *
     * @param message failure description
     */
    public PdfiumException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a descriptive message and underlying cause.
     *
     * @param message failure description
     * @param cause underlying native or runtime failure
     */
    public PdfiumException(String message, Throwable cause) {
        super(message, cause);
    }
}
