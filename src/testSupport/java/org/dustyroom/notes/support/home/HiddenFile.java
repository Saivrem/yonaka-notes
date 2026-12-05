package org.dustyroom.notes.support.home;

import lombok.Value;
import org.dustyroom.notes.be.persistence.RecentNotebook;

@Value
public class HiddenFile {
    RecentNotebook card;
    byte[] original;
    int savedPage;
}
