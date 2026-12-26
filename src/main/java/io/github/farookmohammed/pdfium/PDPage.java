package io.github.farookmohammed.pdfium;

import java.lang.foreign.MemorySegment;

/**
 * A page in a {@link PDDocument}.
 */
public final class PDPage {
    private final PDDocument document;
    private final NativePdfium pdfium;
    private final int pageIndex;
    private MemorySegment page;

    PDPage(PDDocument document, NativePdfium pdfium, int pageIndex, MemorySegment page) {
        this.document = document;
        this.pdfium = pdfium;
        this.pageIndex = pageIndex;
        this.page = page;
    }

    /**
     * Returns this page's zero-based document index.
     *
     * @return page index
     */
    public int getIndex() {
        return pageIndex;
    }

    /**
     * Returns page width in PDF points.
     *
     * @return page width
     */
    public float getWidth() {
        NativePdfium.LOCK.lock();
        try {
            ensureOpen();
            return pdfium.pageWidth(page);
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Returns page height in PDF points.
     *
     * @return page height
     */
    public float getHeight() {
        NativePdfium.LOCK.lock();
        try {
            ensureOpen();
            return pdfium.pageHeight(page);
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Returns the effective page bounds, similar to PDFBox's media box.
     *
     * @return page bounds in PDF points
     */
    public PDRectangle getMediaBox() {
        return new PDRectangle(getWidth(), getHeight());
    }

    /**
     * Extracts the page's text in PDFium character-stream order.
     *
     * @return page text
     */
    public String getText() {
        NativePdfium.LOCK.lock();
        try {
            ensureOpen();
            MemorySegment textPage = pdfium.openTextPage(page);
            if (textPage.equals(MemorySegment.NULL)) {
                throw new PdfiumException("PDFium could not load text for page " + pageIndex + ".");
            }
            try {
                int count = pdfium.textCharCount(textPage);
                if (count < 0) {
                    throw new PdfiumException("PDFium could not count text on page " + pageIndex + ".");
                }
                StringBuilder text = new StringBuilder(count);
                for (int i = 0; i < count; i++) {
                    int codePoint = pdfium.unicodeAt(textPage, i);
                    if (!Character.isValidCodePoint(codePoint)
                            || (codePoint >= Character.MIN_SURROGATE
                                    && codePoint <= Character.MAX_SURROGATE)) {
                        text.append('\ufffd');
                    } else {
                        text.appendCodePoint(codePoint == 0 ? 0xfffd : codePoint);
                    }
                }
                return text.toString();
            } finally {
                pdfium.closeTextPage(textPage);
            }
        } finally {
            NativePdfium.LOCK.unlock();
        }
    }

    void ensureOpen() {
        document.ensureOpen();
        if (page.equals(MemorySegment.NULL)) {
            throw new IllegalStateException("The PDF page is closed.");
        }
    }

    void closeNative() {
        if (!page.equals(MemorySegment.NULL)) {
            pdfium.closePage(page);
            page = MemorySegment.NULL;
        }
    }

    MemorySegment nativeHandle() {
        ensureOpen();
        return page;
    }
}
