# PDFium API coverage

The high-level Java facade is intentionally small and PDFBox-inspired. The
low-level `PdfiumNativeApi` is the complete FFM escape hatch: it can resolve any
symbol exported by the configured PDFium shared library and create a downcall
handle from its C ABI descriptor. This avoids pinning the Java API to a
particular PDFium revision and also exposes newer or experimental exports
without waiting for dedicated Java wrappers.

The official public C API is declared in PDFium's `public/` headers:

| Header | PDFium surface |
| --- | --- |
| `fpdfview.h` | Initialization, documents, pages, rendering, bitmaps, and common types |
| `fpdf_text.h` | Text-page access, character data, geometry, and search |
| `fpdf_doc.h` | Document metadata, page labels, permissions, and page organization |
| `fpdf_edit.h` | Document/page/object creation, editing, images, paths, and text objects |
| `fpdf_save.h` | Document save callbacks and save operations |
| `fpdf_annot.h` | Annotations, attachments, links, and annotation objects |
| `fpdf_attachment.h` | Embedded file attachments |
| `fpdf_catalog.h` | Catalog-level document data |
| `fpdf_dataavail.h` | Progressive loading and availability checks |
| `fpdf_ext.h` | Viewer preferences and document extensions |
| `fpdf_flatten.h` | Form and annotation flattening |
| `fpdf_formfill.h` | Forms, form events, widgets, and form callbacks |
| `fpdf_fwlevent.h` | Form widget input events |
| `fpdf_javascript.h` | JavaScript actions and form JavaScript |
| `fpdf_ppo.h` | Page import and document assembly |
| `fpdf_progressive.h` | Progressive page loading |
| `fpdf_searchex.h` | Advanced text search |
| `fpdf_signature.h` | Digital signature information |
| `fpdf_structtree.h` | Tagged PDF structure trees |
| `fpdf_sysfontinfo.h` | Host font-provider integration |
| `fpdf_thumbnail.h` | Page thumbnail access |
| `fpdf_transformpage.h` | Page transformation and content removal |

## Direct binding example

```java
import io.github.farookmohammed.pdfium.PdfiumNativeApi;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

var api = PdfiumNativeApi.getInstance();
MethodHandle pageCount = api.bindFunction(
    "FPDF_GetPageCount",
    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS));

int count = api.withExclusiveAccess(() ->
    (int) pageCount.invokeExact(nativeDocumentHandle));
```

Use the declaration in the matching PDFium public header for each descriptor.
FFM layouts for C types vary by platform (for example, C `long`), so use
`api.linker().canonicalLayouts()` rather than assuming a fixed native width.
Native access must be enabled on JDKs that enforce it, for example with
`--enable-native-access=ALL-UNNAMED`.

This is direct native access, not an individually typed Java wrapper for every
PDFium function. Only symbols present in the loaded binary are available;
feature flags, build options, and PDFium version may omit or alter functions.
Some operations need extra native structures and callbacks defined by the
headers. Descriptor or handle mistakes can cause native memory corruption;
callers are responsible for matching the ABI and following PDFium ownership
rules. Calls through these handles must be serialized with the high-level API.
