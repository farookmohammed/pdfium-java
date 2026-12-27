package io.github.farookmohammed.pdfium;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.foreign.MemorySegment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Creates PDF files from images decoded by the installed Java ImageIO providers.
 */
public final class ImageToPdf {
    private ImageToPdf() {
    }

    /**
     * Converts each image into a page and returns the resulting PDF bytes.
     * Each page uses one PDF point per source pixel. If an input format supports
     * animation or multiple images, only its first image is used.
     *
     * @param imagePaths image files to convert, in page order
     * @return complete PDF file bytes
     * @throws IOException if an input image cannot be read or decoded
     */
    public static byte[] toPdf(Path... imagePaths) throws IOException {
        Objects.requireNonNull(imagePaths, "imagePaths");
        return toPdf(Arrays.asList(imagePaths));
    }

    /**
     * Converts each image into a page and returns the resulting PDF bytes.
     * Each page uses one PDF point per source pixel. If an input format supports
     * animation or multiple images, only its first image is used.
     *
     * @param imagePaths image files to convert, in page order
     * @return complete PDF file bytes
     * @throws IOException if an input image cannot be read or decoded
     */
    public static byte[] toPdf(List<Path> imagePaths) throws IOException {
        Objects.requireNonNull(imagePaths, "imagePaths");
        if (imagePaths.isEmpty()) {
            throw new IllegalArgumentException("At least one image is required.");
        }
        for (Path imagePath : imagePaths) {
            Objects.requireNonNull(imagePath, "image path");
        }

        NativePdfium.LOCK.lock();
        MemorySegment document = MemorySegment.NULL;
        try {
            NativePdfium pdfium = NativePdfium.get();
            document = pdfium.createDocument();
            if (document.equals(MemorySegment.NULL)) {
                throw new PdfiumException("PDFium could not create a new document.");
            }
            int pageIndex = 0;
            for (Path imagePath : imagePaths) {
                BufferedImage image = readImage(imagePath);
                addImagePage(pdfium, document, pageIndex++, image);
            }
            return pdfium.saveDocument(document);
        } finally {
            if (!document.equals(MemorySegment.NULL)) {
                NativePdfium.get().closeDocument(document);
            }
            NativePdfium.LOCK.unlock();
        }
    }

    /**
     * Converts images to a PDF at the requested output path.
     *
     * @param outputPdf destination PDF
     * @param imagePaths image files to convert, in page order
     * @throws IOException if reading an input or writing the output fails
     */
    public static void writePdf(Path outputPdf, Path... imagePaths) throws IOException {
        Objects.requireNonNull(outputPdf, "outputPdf");
        Files.write(outputPdf, toPdf(imagePaths));
    }

    static BufferedImage decodeImage(InputStream input, String description) throws IOException {
        BufferedImage image = ImageIO.read(input);
        if (image == null) {
            throw new IOException("Unsupported or invalid image: " + description);
        }
        return image;
    }

    private static BufferedImage readImage(Path path) throws IOException {
        try (InputStream input = Files.newInputStream(path)) {
            return decodeImage(input, path.toString());
        }
    }

    private static void addImagePage(NativePdfium pdfium, MemorySegment document,
            int pageIndex, BufferedImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        long byteCount = Math.multiplyExact(Math.multiplyExact((long) width, height), 4);
        if (byteCount > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Image is too large to convert: " + width + "x" + height);
        }
        byte[] bgra = new byte[(int) byteCount];
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x, y);
                int offset = (y * width + x) * 4;
                bgra[offset] = (byte) argb;
                bgra[offset + 1] = (byte) (argb >>> 8);
                bgra[offset + 2] = (byte) (argb >>> 16);
                bgra[offset + 3] = (byte) (argb >>> 24);
            }
        }

        MemorySegment page = pdfium.createPage(document, pageIndex, width, height);
        if (page.equals(MemorySegment.NULL)) {
            throw new PdfiumException("PDFium could not create page " + pageIndex + ".");
        }
        MemorySegment bitmap = MemorySegment.NULL;
        MemorySegment imageObject = MemorySegment.NULL;
        boolean inserted = false;
        try {
            bitmap = pdfium.createBitmap(width, height);
            if (bitmap.equals(MemorySegment.NULL)) {
                throw new PdfiumException("PDFium could not allocate an image bitmap.");
            }
            int stride = pdfium.bitmapStride(bitmap);
            if (stride < (long) width * 4) {
                throw new PdfiumException("PDFium returned an invalid image bitmap.");
            }
            long bufferSize = Math.multiplyExact((long) stride, height);
            MemorySegment buffer = pdfium.bitmapBuffer(bitmap, bufferSize);
            if (buffer.equals(MemorySegment.NULL)) {
                throw new PdfiumException("PDFium returned an invalid image bitmap.");
            }
            for (int y = 0; y < height; y++) {
                MemorySegment.copy(MemorySegment.ofArray(bgra), (long) y * width * 4,
                        buffer, (long) y * stride, (long) width * 4);
            }

            imageObject = pdfium.createImageObject(document);
            if (imageObject.equals(MemorySegment.NULL)) {
                throw new PdfiumException("PDFium could not create an image object.");
            }
            if (!pdfium.setImageBitmap(imageObject, bitmap)) {
                throw new PdfiumException("PDFium could not assign the image bitmap.");
            }
            if (!pdfium.setImageMatrix(imageObject, width, height)) {
                throw new PdfiumException("PDFium could not position the image.");
            }
            pdfium.insertPageObject(page, imageObject);
            inserted = true;
            if (!pdfium.generatePageContent(page)) {
                throw new PdfiumException("PDFium could not generate page content.");
            }
        } finally {
            if (!inserted && !imageObject.equals(MemorySegment.NULL)) {
                pdfium.destroyPageObject(imageObject);
            }
            if (!bitmap.equals(MemorySegment.NULL)) {
                pdfium.destroyBitmap(bitmap);
            }
            pdfium.closePage(page);
        }
    }
}
