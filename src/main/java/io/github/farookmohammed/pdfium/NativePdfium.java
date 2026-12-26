package io.github.farookmohammed.pdfium;

import java.lang.foreign.Arena;
import java.lang.foreign.AddressLayout;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;
import java.util.concurrent.locks.ReentrantLock;

final class NativePdfium {
    static final ReentrantLock LOCK = new ReentrantLock();
    private static final AddressLayout ADDRESS = ValueLayout.ADDRESS;
    private static final ValueLayout.OfInt INT = ValueLayout.JAVA_INT;
    private static final ValueLayout.OfFloat FLOAT = ValueLayout.JAVA_FLOAT;

    private final Arena libraryArena;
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
            SymbolLookup symbols = SymbolLookup.libraryLookup(library, arena);
            Linker linker = Linker.nativeLinker();
            libraryArena = arena;
            MethodHandle initLibrary = bind(linker, symbols, "FPDF_InitLibrary",
                    FunctionDescriptor.ofVoid());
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

    int pageCount(MemorySegment document) {
        return invokeInt(getPageCount, document);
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
