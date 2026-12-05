package org.dustyroom.notes.be.models;

import lombok.Value;

/** Exact horizontal and vertical pixels per inch or centimetre from a TIFF page. */
@Value
public class PrintResolution {
    long xNumerator;
    long xDenominator;
    long yNumerator;
    long yDenominator;
    int unit;

    public PrintResolution(long xNumerator, long xDenominator, long yNumerator, long yDenominator, int unit) {
        if (!valid(xNumerator) || !valid(xDenominator) || !valid(yNumerator) || !valid(yDenominator)
                || (unit != 2 && unit != 3)) {
            throw new IllegalArgumentException("Invalid physical resolution");
        }
        this.xNumerator = xNumerator;
        this.xDenominator = xDenominator;
        this.yNumerator = yNumerator;
        this.yDenominator = yDenominator;
        this.unit = unit;
    }

    private static boolean valid(long value) {
        return value > 0 && value <= 0xffffffffL;
    }

    public static PrintResolution dpi(int dpi) {
        return new PrintResolution(dpi, 1, dpi, 1, 2);
    }
}
