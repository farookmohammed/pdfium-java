package io.github.farookmohammed.pdfium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;

class ImageToPdfTest {
    static Stream<String> installedImageFormats() {
        Set<String> supported = new TreeSet<>();
        for (String format : ImageIO.getWriterFormatNames()) {
            if (ImageIO.getImageReadersByFormatName(format).hasNext()) {
                supported.add(format.toLowerCase(Locale.ROOT));
            }
        }
        return supported.stream();
    }

    @ParameterizedTest(name = "decodes ImageIO format {0}")
    @MethodSource("installedImageFormats")
    void decodesEveryInstalledImageIoWriterFormat(String format) throws IOException {
        BufferedImage source = format.equals("wbmp")
                ? new BufferedImage(3, 2, BufferedImage.TYPE_BYTE_BINARY)
                : new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
        ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(source, format, encoded), "No writer for " + format);

        BufferedImage decoded = ImageToPdf.decodeImage(
                new ByteArrayInputStream(encoded.toByteArray()), "test." + format);

        assertEquals(3, decoded.getWidth());
        assertEquals(2, decoded.getHeight());
    }

    @Test
    void rejectsInvalidImageData() {
        assertThrows(IOException.class,
                () -> ImageToPdf.decodeImage(new ByteArrayInputStream(new byte[] {1, 2, 3}), "invalid"));
    }

    @Test
    void rejectsEmptyImageListWithoutLoadingPdfium() {
        assertThrows(IllegalArgumentException.class, () -> ImageToPdf.toPdf(java.util.List.of()));
    }

    @Test
    void rejectsNullImagePathArray() {
        assertThrows(NullPointerException.class, () -> ImageToPdf.toPdf((java.nio.file.Path[]) null));
    }
}
