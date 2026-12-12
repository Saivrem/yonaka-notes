package org.dustyroom.notes.fe;

import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.Notebook;

/** One explicit Save, including the destination selected at the time of the command. */
@RequiredArgsConstructor
final class NotebookSave {
    final long number;
    final long draftMark;
    final Notebook owner;
    final Notebook snapshot;
    final Path target;
    final CompletableFuture<Void> published = new CompletableFuture<>();
    boolean failed;
}
