package io.github.farookmohammed.pdfium;

import java.awt.image.BufferedImage;
import java.lang.foreign.MemorySegment;
import java.util.Objects;

/**
 * Renders PDF pages to Java images.
 */
public final class PDFRenderer {
    private static final int ANNOTATION_FLAG = 1;
    private final PDDocument document;

    /**
     * Creates a renderer for a document.
     *
     * @param document document to render
     */
    public PDFRenderer(PDDocument document) {
        this.document = Objects.requireNonNull(document, "document");
    }

    /**
     * Renders a page at one pixel per PDF point.
     *
     * @param pageIndex zero-based page index
     * @return ARGB image
     */
    public BufferedImage renderImage(int pageIndex) {
        return renderImage(pageIndex, 1.0f);
    }

    /**
     * Renders a page at the specified pixels-per-point scale.
     *
     * @param pageIndex zero-based page index
     * @param scale image scale
     * @return ARGB image
     */
    public BufferedImage renderImage(int pageIndex, float scale) {
        if (!Float.isFinite(scale) || scale <= 0) {
            throw new IllegalArgumentException("Scale must be finite and greater than zero.");
        }
        PDPage page = document.getPage(pageIndex);
        int width = pixelDimension(page.getWidth(), scale);
        int height = pixelDimension(page.getHeight(), scale);
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

        NativePdfium.LOCK.lock();
        try {
            page.ensureOpen();
            NativePdfium pdfium = NativePdfium.get();
            MemorySegment bitmap = pdfium.createBitmap(width, height);
            if (bitmap.equals(MemorySegment.NULL)) {
                throw new PdfiumException(
                        "PDFium could not allocate a " + width + "x" + height + " bitmap.");
            }
            try {
                pdfium.fillBitmapRect(bitmap, width, height, 0xffffffff);
                pdfium.render(bitmap, page.nativeHandle(), width, height, ANNOTATION_FLAG);
                int stride = pdfium.bitmapStride(bitmap);
                if (stride < (long) width * 4) {
                    throw new PdfiumException("PDFium returned an invalid bitmap buffer.");
                }
                long bufferSize = Math.multiplyExact((long) stride, height);
                MemorySegment buffer = pdfium.bitmapBuffer(bitmap, bufferSize);
                if (buffer.equals(MemorySegment.NULL)) {
                    throw new PdfiumException("PDFium returned an invalid bitmap buffer.");
                }
                copyBgraToArgb(buffer, stride, image, width, height);
            } finally {
                pdfium.destroyBitmap(bitmap);
            }
        } finally {
            NativePdfium.LOCK.unlock();
        }
        return image;
    }

    private static int pixelDimension(float points, float scale) {
        double pixels = Math.ceil(points * (double) scale);
        if (!Double.isFinite(pixels) || pixels < 1 || pixels > Integer.MAX_VALUE / 4) {
            throw new IllegalArgumentException("Rendered page dimension is outside supported bounds.");
        }
        return (int) pixels;
    }

    private static void copyBgraToArgb(MemorySegment buffer, int stride,
            BufferedImage image, int width, int height) {
        byte[] row = new byte[Math.multiplyExact(width, 4)];
        for (int y = 0; y < height; y++) {
            MemorySegment.copy(buffer, (long) y * stride, MemorySegment.ofArray(row), 0, row.length);
            for (int x = 0; x < width; x++) {
                int offset = x * 4;
                int blue = Byte.toUnsignedInt(row[offset]);
                int green = Byte.toUnsignedInt(row[offset + 1]);
                int red = Byte.toUnsignedInt(row[offset + 2]);
                int alpha = Byte.toUnsignedInt(row[offset + 3]);
                image.setRGB(x, y, (alpha << 24) | (red << 16) | (green << 8) | blue);
            }
        }
    }
}
