package org.dustyroom.notes.be.models;

public enum StrokeSize {
    THIN("Thin", 4), MEDIUM("Medium", 12), THICK("Thick", 24);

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
