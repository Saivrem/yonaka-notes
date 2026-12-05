package org.dustyroom.notes.support.persistence;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import lombok.Value;
import org.dustyroom.notes.be.models.NotebookPaper;

@Value
class SettingsState {
    NotebookPaper paper;
    UUID imported;
    Map<String, String> preferences;
    int page;
    List<String> recent;
}
