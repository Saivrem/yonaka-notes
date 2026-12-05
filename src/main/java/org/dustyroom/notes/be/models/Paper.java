package org.dustyroom.notes.be.models;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum Paper {
    PLAIN("Plain"), GRID("Grid"), RULED("Ruled"), DOTS("Dots"), IMAGE("Fit Image to Page…");

    private final String label;

    @Override
    public String toString() {
        return label;
    }
}
