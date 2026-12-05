package org.dustyroom.notes.support.persistence;

import java.util.Map;
import lombok.Value;

@Value
class HomeSchema {
    int version;
    Map<String, String> objects;
}
