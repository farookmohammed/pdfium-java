# jpdf-ffm

An FFM-based Java API over PDFium, shaped for familiar PDFBox workflows:
`PDDocument`, `PDPage`, `PDFRenderer`, and `PDFTextStripper`. It is a small
Java-facing layer, not a drop-in implementation of the PDFBox API.

## Requirements

- JDK 22 or later (uses the finalized Foreign Function & Memory API)
- A native PDFium shared library built for the current OS and architecture

PDFium binaries are not bundled. Put the library on the platform library path,
or set `-Dpdfium.library=/absolute/path/to/libpdfium.so` (use `.dylib` or
`.dll` on the corresponding platform).
Because this wrapper uses restricted FFM native access, applications on JDKs
that enforce native-access warnings should start Java with
`--enable-native-access=ALL-UNNAMED`.

## Example

```java
import io.github.farookmohammed.pdfium.PDDocument;
import io.github.farookmohammed.pdfium.ImageToPdf;
import io.github.farookmohammed.pdfium.PDFRenderer;
import io.github.farookmohammed.pdfium.text.PDFTextStripper;
import java.nio.file.Path;

try (PDDocument document = PDDocument.load(Path.of("input.pdf"))) {
    System.out.println("Pages: " + document.getNumberOfPages());
    String text = new PDFTextStripper().getText(document);
    var image = new PDFRenderer(document).renderImage(0);
}

ImageToPdf.writePdf(Path.of("images.pdf"),
        Path.of("cover.png"), Path.of("page-2.jpg"));
```

`PDDocument.load(File)`, `PDDocument.load(Path)`, and
`PDDocument.load(InputStream)` are available, including password overloads.
The supplied stream is consumed but not closed. A loaded document owns its
PDFium handles and any in-memory input until `close()`.

## API notes

- High-level helpers cover document loading, page dimensions, text extraction,
  raster rendering, and image-to-PDF creation. For the complete low-level
  exported PDFium C API, see [PDFium API coverage](PDFIUM-API-COVERAGE.md).
  Dedicated PDFBox-style wrappers for general editing, annotations, forms, and
  PDFBox binary/source compatibility are not implemented.
- `ImageToPdf` uses installed Java ImageIO readers/writers; supported formats
  depend on the JDK and any ImageIO plugins on the classpath. Each input image
  becomes one page at one PDF point per pixel. Animated and multi-image inputs
  contribute their first image only.
- PDFium's C API is not thread-safe. Calls through this wrapper are serialized
  process-wide; do not call another PDFium binding concurrently.
- Page indices are zero-based. Rendering returns ARGB `BufferedImage`s;
  default scale is one pixel per PDF point.
- Text extraction preserves PDFium's character-stream order; it does not
  reproduce PDFBox's layout sorting or spacing heuristics.

## Build and tests

```sh
mvn test
mvn verify
```

Compilation and unit tests do not need native PDFium. Loading, rendering, and
PDF creation do.

## Maven Central release preparation

Before release, configure the `central` server credentials in Maven
`settings.xml`, publish the signing key to a supported keyserver, and set a
release version. Then run:

```sh
mvn -Prelease clean deploy
```

The release profile signs artifacts and submits them to the Sonatype Central
Portal. Publication has not been performed.
