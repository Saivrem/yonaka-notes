package org.dustyroom.notes.be.models;

public enum Paper {
    PLAIN("Plain"), GRID("Grid"), RULED("Ruled"), DOTS("Dots"), IMAGE("Image…");

    private final String label;

    Paper(String label) {
        this.label = label;
    }

    @Override
    public String toString() {
        return label;
    }
}
