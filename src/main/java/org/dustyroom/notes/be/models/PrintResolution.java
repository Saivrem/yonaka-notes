package org.dustyroom.notes.be.models;

/** Exact horizontal and vertical pixels per inch or centimetre from a TIFF page. */
public record PrintResolution(long xNumerator, long xDenominator, long yNumerator, long yDenominator, int unit) {
    public PrintResolution {
        if (!valid(xNumerator) || !valid(xDenominator) || !valid(yNumerator) || !valid(yDenominator)
                || (unit != 2 && unit != 3)) {
            throw new IllegalArgumentException("Invalid physical resolution");
        }
    }

    private static boolean valid(long value) {
        return value > 0 && value <= 0xffffffffL;
    }

    public static PrintResolution dpi(int dpi) {
        return new PrintResolution(dpi, 1, dpi, 1, 2);
    }
}
