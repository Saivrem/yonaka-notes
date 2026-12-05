package org.dustyroom.notes.support.persistence;

import lombok.Value;

@Value
class PaperSchema {
    String annotation;
    int version;
}
