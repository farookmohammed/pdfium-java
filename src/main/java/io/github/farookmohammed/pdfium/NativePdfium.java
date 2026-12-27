package io.github.farookmohammed.pdfium;

import java.lang.foreign.Arena;
import java.lang.foreign.AddressLayout;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemoryLayout;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.concurrent.locks.ReentrantLock;

final class NativePdfium {
    static final ReentrantLock LOCK = new ReentrantLock();
    private static final AddressLayout ADDRESS = ValueLayout.ADDRESS;
    private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT;
    private static final ValueLayout.OfFloat FLOAT = ValueLayout.JAVA_FLOAT;
    private static final ValueLayout.OfDouble DOUBLE = ValueLayout.JAVA_DOUBLE;
    private static final ValueLayout C_LONG =
            (ValueLayout) Linker.nativeLinker().canonicalLayouts().get("long");
    private static final MemoryLayout FILE_WRITE_LAYOUT =
            MemoryLayout.structLayout(INT.withName("version"),
                    MemoryLayout.paddingLayout(ADDRESS.byteAlignment() - INT.byteSize()),
                    ADDRESS.withName("writeBlock"));
    private static final long WRITE_BLOCK_OFFSET =
            FILE_WRITE_LAYOUT.byteOffset(MemoryLayout.PathElement.groupElement("writeBlock"));

    private final Arena libraryArena;
    private final SymbolLookup symbols;
    private final MethodHandle createNewDocument;
    private final MethodHandle newPage;
    private final MethodHandle newImageObject;
    private final MethodHandle destroyPageObject;
    private final MethodHandle imageSetBitmap;
    private final MethodHandle imageSetMatrix;
    private final MethodHandle insertPageObject;
    private final MethodHandle generatePageContent;
    private final MethodHandle saveAsCopy;
    private final MethodHandle loadDocument;
    private final MethodHandle loadMemoryDocument;
    private final MethodHandle getLastError;
    private final MethodHandle getPageCount;
    private final MethodHandle closeDocument;
    private final MethodHandle loadPage;
    private final MethodHandle closePage;
    private final MethodHandle getPageWidth;
    private final MethodHandle getPageHeight;
    private final MethodHandle loadTextPage;
    private final MethodHandle closeTextPage;
    private final MethodHandle countTextChars;
    private final MethodHandle getUnicode;
    private final MethodHandle createBitmap;
    private final MethodHandle fillBitmapRect;
    private final MethodHandle destroyBitmap;
    private final MethodHandle getBitmapBuffer;
    private final MethodHandle getBitmapStride;
    private final MethodHandle renderPage;

    private NativePdfium() {
        String library = System.getProperty("pdfium.library", "pdfium");
        Arena arena = Arena.ofShared();
        try {
            symbols = SymbolLookup.libraryLookup(library, arena);
            Linker linker = Linker.nativeLinker();
            libraryArena = arena;
            MethodHandle initLibrary = bind(linker, symbols, "FPDF_InitLibrary",
                    FunctionDescriptor.ofVoid());
            createNewDocument = bind(linker, symbols, "FPDF_CreateNewDocument",
                    FunctionDescriptor.of(ADDRESS));
            newPage = bind(linker, symbols, "FPDFPage_New",
                    FunctionDescriptor.of(ADDRESS, ADDRESS, INT, DOUBLE, DOUBLE));
            newImageObject = bind(linker, symbols, "FPDFPageObj_NewImageObj",
                    FunctionDescriptor.of(ADDRESS, ADDRESS));
            destroyPageObject = bind(linker, symbols, "FPDFPageObj_Destroy",
                    FunctionDescriptor.ofVoid(ADDRESS));
            imageSetBitmap = bind(linker, symbols, "FPDFImageObj_SetBitmap",
                    FunctionDescriptor.of(INT, ADDRESS, INT, ADDRESS, ADDRESS));
            imageSetMatrix = bind(linker, symbols, "FPDFImageObj_SetMatrix",
                    FunctionDescriptor.of(INT, ADDRESS, DOUBLE, DOUBLE, DOUBLE,
                            DOUBLE, DOUBLE, DOUBLE));
            insertPageObject = bind(linker, symbols, "FPDFPage_InsertObject",
                    FunctionDescriptor.ofVoid(ADDRESS, ADDRESS));
            generatePageContent = bind(linker, symbols, "FPDFPage_GenerateContent",
                    FunctionDescriptor.of(INT, ADDRESS));
            loadDocument = bind(linker, symbols, "FPDF_LoadDocument",
                    FunctionDescriptor.of(ADDRESS, ADDRESS, ADDRESS));
            loadMemoryDocument = bind(linker, symbols, "FPDF_LoadMemDocument",
                    FunctionDescriptor.of(ADDRESS, ADDRESS, INT, ADDRESS));
            getLastError = bind(linker, symbols, "FPDF_GetLastError", FunctionDescriptor.of(INT));
            getPageCount = bind(linker, symbols, "FPDF_GetPageCount",
                    FunctionDescriptor.of(INT, ADDRESS));
            closeDocument = bind(linker, symbols, "FPDF_CloseDocument",
                    FunctionDescriptor.ofVoid(ADDRESS));
            loadPage = bind(linker, symbols, "FPDF_LoadPage",
                    FunctionDescriptor.of(ADDRESS, ADDRESS, INT));
            closePage = bind(linker, symbols, "FPDF_ClosePage",
                    FunctionDescriptor.ofVoid(ADDRESS));
            getPageWidth = bind(linker, symbols, "FPDF_GetPageWidthF",
                    FunctionDescriptor.of(FLOAT, ADDRESS));
            getPageHeight = bind(linker, symbols, "FPDF_GetPageHeightF",
                    FunctionDescriptor.of(FLOAT, ADDRESS));
            loadTextPage = bind(linker, symbols, "FPDFText_LoadPage",
                    FunctionDescriptor.of(ADDRESS, ADDRESS));
            closeTextPage = bind(linker, symbols, "FPDFText_ClosePage",
                    FunctionDescriptor.ofVoid(ADDRESS));
            countTextChars = bind(linker, symbols, "FPDFText_CountChars",
                    FunctionDescriptor.of(INT, ADDRESS));
            getUnicode = bind(linker, symbols, "FPDFText_GetUnicode",
                    FunctionDescriptor.of(INT, ADDRESS, INT));
            createBitmap = bind(linker, symbols, "FPDFBitmap_Create",
                    FunctionDescriptor.of(ADDRESS, INT, INT, INT));
            fillBitmapRect = bind(linker, symbols, "FPDFBitmap_FillRect",
                    FunctionDescriptor.of(INT, ADDRESS, INT, INT, INT, INT, INT));
            destroyBitmap = bind(linker, symbols, "FPDFBitmap_Destroy",
                    FunctionDescriptor.ofVoid(ADDRESS));
            getBitmapBuffer = bind(linker, symbols, "FPDFBitmap_GetBuffer",
                    FunctionDescriptor.of(ADDRESS, ADDRESS));
            getBitmapStride = bind(linker, symbols, "FPDFBitmap_GetStride",
                    FunctionDescriptor.of(INT, ADDRESS));
            renderPage = bind(linker, symbols, "FPDF_RenderPageBitmap",
                    FunctionDescriptor.ofVoid(ADDRESS, ADDRESS, INT, INT, INT, INT, INT, INT));
            saveAsCopy = bind(linker, symbols, "FPDF_SaveAsCopy",
                    FunctionDescriptor.of(INT, ADDRESS, ADDRESS, C_LONG));
            initLibrary.invokeWithArguments();
        } catch (Throwable error) {
            arena.close();
            if (error instanceof PdfiumException pdfiumException) {
                throw pdfiumException;
            }
            throw new PdfiumException("Unable to load PDFium native library '" + library
                    + "'. Set -Dpdfium.library to its path.", error);
        }
    }

    private static MethodHandle bind(Linker linker, SymbolLookup symbols, String name,
            FunctionDescriptor descriptor) {
        MemorySegment symbol = symbols.find(name)
                .orElseThrow(() -> new PdfiumException("PDFium is missing required symbol " + name));
        return linker.downcallHandle(symbol, descriptor);
    }

    boolean hasFunction(String name) {
        return symbols.find(name).isPresent();
    }

    MethodHandle bindFunction(String name, FunctionDescriptor descriptor) {
        return bind(Linker.nativeLinker(), symbols, name, descriptor);
    }

    int pageCount(MemorySegment document) {
        return invokeInt(getPageCount, document);
    }

    MemorySegment createDocument() {
        return invokeAddress(createNewDocument);
    }

    MemorySegment createPage(MemorySegment document, int pageIndex, double width, double height) {
        return invokeAddress(newPage, document, pageIndex, width, height);
    }

    MemorySegment createImageObject(MemorySegment document) {
        return invokeAddress(newImageObject, document);
    }

    void destroyPageObject(MemorySegment pageObject) {
        invokeVoid(destroyPageObject, pageObject);
    }

    boolean setImageBitmap(MemorySegment imageObject, MemorySegment bitmap) {
        return invokeInt(imageSetBitmap, MemorySegment.NULL, 0, imageObject, bitmap) != 0;
    }

    boolean setImageMatrix(MemorySegment imageObject, double width, double height) {
        return invokeInt(imageSetMatrix, imageObject, width, 0.0, 0.0, height, 0.0, 0.0) != 0;
    }

    void insertPageObject(MemorySegment page, MemorySegment pageObject) {
        invokeVoid(insertPageObject, page, pageObject);
    }

    boolean generatePageContent(MemorySegment page) {
        return invokeInt(generatePageContent, page) != 0;
    }

    byte[] saveDocument(MemorySegment document) {
        SaveBuffer output = new SaveBuffer();
        try (Arena arena = Arena.ofConfined()) {
            MethodHandle callback = saveCallback(output);
            MemorySegment fileWrite = arena.allocate(FILE_WRITE_LAYOUT);
            fileWrite.set(INT, 0, 1);
            fileWrite.set(ADDRESS, WRITE_BLOCK_OFFSET, Linker.nativeLinker().upcallStub(
                    callback, FunctionDescriptor.of(INT, ADDRESS, ADDRESS, C_LONG), arena));
            int saved = invokeInt(saveAsCopy, document, fileWrite, cLongZero());
            if (output.failure != null) {
                throw new PdfiumException("Could not write PDF output.", output.failure);
            }
            if (saved == 0) {
                throw new PdfiumException("PDFium could not save the generated PDF.");
            }
            return output.toByteArray();
        }
    }

    private static Object cLongZero() {
        if (C_LONG.carrier() == int.class) {
            return Integer.valueOf(0);
        }
        return Long.valueOf(0);
    }

    private static MethodHandle saveCallback(SaveBuffer output) {
        try {
            if (C_LONG.carrier() == int.class) {
                return MethodHandles.lookup().findVirtual(SaveBuffer.class, "writeBlockInt",
                        MethodType.methodType(int.class, MemorySegment.class,
                                MemorySegment.class, int.class)).bindTo(output);
            }
            return MethodHandles.lookup().findVirtual(SaveBuffer.class, "writeBlockLong",
                    MethodType.methodType(int.class, MemorySegment.class,
                            MemorySegment.class, long.class)).bindTo(output);
        } catch (ReflectiveOperationException error) {
            throw new PdfiumException("Could not create the PDFium save callback.", error);
        }
    }

    MemorySegment openDocument(MemorySegment path, MemorySegment password) {
        return invokeAddress(loadDocument, path, password);
    }

    MemorySegment openMemoryDocument(MemorySegment bytes, int size, MemorySegment password) {
        return invokeAddress(loadMemoryDocument, bytes, size, password);
    }

    int lastError() {
        return invokeInt(getLastError);
    }

    void closeDocument(MemorySegment document) {
        invokeVoid(closeDocument, document);
    }

    MemorySegment openPage(MemorySegment document, int pageIndex) {
        return invokeAddress(loadPage, document, pageIndex);
    }

    void closePage(MemorySegment page) {
        invokeVoid(closePage, page);
    }

    float pageWidth(MemorySegment page) {
        return invokeFloat(getPageWidth, page);
    }

    float pageHeight(MemorySegment page) {
        return invokeFloat(getPageHeight, page);
    }

    MemorySegment openTextPage(MemorySegment page) {
        return invokeAddress(loadTextPage, page);
    }

    void closeTextPage(MemorySegment textPage) {
        invokeVoid(closeTextPage, textPage);
    }

    int textCharCount(MemorySegment textPage) {
        return invokeInt(countTextChars, textPage);
    }

    int unicodeAt(MemorySegment textPage, int index) {
        return invokeInt(getUnicode, textPage, index);
    }

    MemorySegment createBitmap(int width, int height) {
        return invokeAddress(createBitmap, width, height, 1);
    }

    void fillBitmapRect(MemorySegment bitmap, int width, int height, int color) {
        if (invokeInt(fillBitmapRect, bitmap, 0, 0, width, height, color) == 0) {
            throw new PdfiumException("PDFium could not initialize the render bitmap.");
        }
    }

    void destroyBitmap(MemorySegment bitmap) {
        invokeVoid(destroyBitmap, bitmap);
    }

    MemorySegment bitmapBuffer(MemorySegment bitmap, long size) {
        MemorySegment address = invokeAddress(getBitmapBuffer, bitmap);
        return address.equals(MemorySegment.NULL) ? address : address.reinterpret(size);
    }

    int bitmapStride(MemorySegment bitmap) {
        return invokeInt(getBitmapStride, bitmap);
    }

    void render(MemorySegment bitmap, MemorySegment page, int width, int height, int flags) {
        invokeVoid(renderPage, bitmap, page, 0, 0, width, height, 0, flags);
    }

    private static MemorySegment invokeAddress(MethodHandle handle, Object... arguments) {
        try {
            return (MemorySegment) handle.invokeWithArguments(arguments);
        } catch (Throwable error) {
            throw new PdfiumException("PDFium native call failed.", error);
        }
    }

    private static int invokeInt(MethodHandle handle, Object... arguments) {
        try {
            return (int) handle.invokeWithArguments(arguments);
        } catch (Throwable error) {
            throw new PdfiumException("PDFium native call failed.", error);
        }
    }

    private static float invokeFloat(MethodHandle handle, Object... arguments) {
        try {
            return (float) handle.invokeWithArguments(arguments);
        } catch (Throwable error) {
            throw new PdfiumException("PDFium native call failed.", error);
        }
    }

    private static void invokeVoid(MethodHandle handle, Object... arguments) {
        try {
            handle.invokeWithArguments(arguments);
        } catch (Throwable error) {
            throw new PdfiumException("PDFium native call failed.", error);
        }
    }

    private static final class SaveBuffer {
        private final java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
        private Throwable failure;

        private int writeBlockInt(MemorySegment self, MemorySegment data, int size) {
            return writeBlock(self, data, Integer.toUnsignedLong(size));
        }

        private int writeBlockLong(MemorySegment self, MemorySegment data, long size) {
            return writeBlock(self, data, size);
        }

        private int writeBlock(MemorySegment self, MemorySegment data, long size) {
            try {
                if (size < 0 || size > Integer.MAX_VALUE) {
                    throw new IllegalArgumentException("PDF output block is too large: " + size);
                }
                byte[] block = new byte[(int) size];
                MemorySegment.copy(data.reinterpret(size), 0, MemorySegment.ofArray(block), 0,
                        block.length);
                output.write(block);
                return 1;
            } catch (Throwable error) {
                failure = error;
                return 0;
            }
        }

        private byte[] toByteArray() {
            return output.toByteArray();
        }
    }

    private static volatile NativePdfium instance;

    static NativePdfium get() {
        NativePdfium current = instance;
        if (current == null) {
            synchronized (NativePdfium.class) {
                current = instance;
                if (current == null) {
                    current = new NativePdfium();
                    instance = current;
                }
            }
        }
        return current;
    }
}
