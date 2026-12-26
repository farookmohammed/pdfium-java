package io.github.farookmohammed.pdfium;

/**
 * Immutable width and height of a PDF page rectangle, measured in points.
 */
public final class PDRectangle {
    private final float width;
    private final float height;

    PDRectangle(float width, float height) {
        this.width = width;
        this.height = height;
    }

    /**
     * Returns the rectangle width in points.
     *
     * @return width
     */
    public float getWidth() {
        return width;
    }

    /**
     * Returns the rectangle height in points.
     *
     * @return height
     */
    public float getHeight() {
        return height;
    }
}
