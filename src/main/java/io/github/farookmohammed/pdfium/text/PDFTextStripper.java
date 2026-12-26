package io.github.farookmohammed.pdfium.text;

import io.github.farookmohammed.pdfium.PDDocument;
import java.util.Objects;

/**
 * Extracts PDF text in page order.
 */
public final class PDFTextStripper {
    /**
     * Creates a text stripper.
     */
    public PDFTextStripper() {
    }

    /**
     * Extracts text from every page, separating pages with a line feed.
     *
     * @param document PDF document
     * @return extracted text
     */
    public String getText(PDDocument document) {
        Objects.requireNonNull(document, "document");
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < document.getNumberOfPages(); i++) {
            if (i > 0) {
                text.append('\n');
            }
            text.append(document.getPage(i).getText());
        }
        return text.toString();
    }
}
