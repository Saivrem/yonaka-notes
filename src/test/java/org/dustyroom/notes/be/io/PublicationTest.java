package org.dustyroom.notes.be.io;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.support.tiff.StagingFiles;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PublicationTest extends TiffTestBase {
    @Test
    void anotherProcessRechecksTheVersionAfterAcquiringThePublicationLock() throws Exception {
        StagingFiles files = new StagingFiles(workspace);
        files.install("home/red-ink.tif");
        PublicationProbe.replaceWhileAnotherProcessWaits(files, "home/blue-ink.tif", "home/red-ink.tif");
        files.assertPublished("home/blue-ink.tif");
    }

    @Test
    void cleanupFailureDoesNotUndoCreationOrPreventTheNextSave() throws Exception {
        StagingFiles files = new StagingFiles(workspace);
        Publication publication = Publication.create(files.getTarget());
        publication.publish(files.stage("home/red-ink.tif"));
        Path blocked = files.blockCleanup();
        assertDoesNotThrow(() -> Publication.cleanup(blocked));
        files.assertPublished("home/red-ink.tif");
        publication.publish(files.stage("home/blue-ink.tif"));
        files.assertPublished("home/blue-ink.tif");
    }

    @Test
    void confirmedOverwriteRejectsAnInPlaceEdit() throws Exception {
        StagingFiles files = new StagingFiles(workspace);
        files.install("home/red-ink.tif");
        Publication publication = Publication.inspect(files.getTarget());
        files.editInPlace("home/blue-ink.tif");
        Path staged = files.stage("home/red-ink.tif");
        assertThrows(IOException.class, () -> publication.publish(staged));
        files.assertPublished("home/blue-ink.tif");
    }
}
