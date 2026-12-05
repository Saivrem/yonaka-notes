package org.dustyroom.notes.be.services;

@FunctionalInterface
public interface PixelCapture {
    void beforePaint(int x, int y);
}
