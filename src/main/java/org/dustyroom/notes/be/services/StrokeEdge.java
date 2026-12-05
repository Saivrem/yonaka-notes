package org.dustyroom.notes.be.services;

import lombok.Value;

@Value
class StrokeEdge {
    long mask;
    double tone;
    Object original;
}
