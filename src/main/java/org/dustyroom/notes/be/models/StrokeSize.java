package org.dustyroom.notes.be.models;

public enum StrokeSize {
    THIN("Thin", 3), MEDIUM("Medium", 8), THICK("Thick", 16);

    public static final StrokeSize DEFAULT = THIN;

    private final String label;
    private final int maximum;

    StrokeSize(String label, int maximum) {
        this.label = label;
        this.maximum = maximum;
    }

    public int maximum() {
        return maximum;
    }

    @Override
    public String toString() {
        return label;
    }
}
