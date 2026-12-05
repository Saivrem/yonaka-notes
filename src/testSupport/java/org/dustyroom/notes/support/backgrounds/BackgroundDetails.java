package org.dustyroom.notes.support.backgrounds;

import lombok.Value;
import org.dustyroom.notes.be.persistence.BackgroundEntry;

@Value
public class BackgroundDetails {
    String title;
    String description;

    public static BackgroundDetails of(BackgroundEntry entry) {
        return new BackgroundDetails(entry.getTitle(), entry.getDescription());
    }
}
