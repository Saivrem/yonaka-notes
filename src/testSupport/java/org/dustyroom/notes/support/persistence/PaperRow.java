package org.dustyroom.notes.support.persistence;

import java.util.UUID;
import lombok.Value;
import org.dustyroom.notes.be.models.Paper;

@Value
class PaperRow {
    UUID document;
    Integer page;
    Paper preset;
}
