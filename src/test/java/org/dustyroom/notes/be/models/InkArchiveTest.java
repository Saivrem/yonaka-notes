package org.dustyroom.notes.be.models;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.dustyroom.notes.support.page.PageFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

import static org.junit.jupiter.api.Assertions.*;

class InkArchiveTest extends ArchiveTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/pages/archive/types.csv", numLinesToSkip = 1)
    void nativeSamplesRoundTripInBothDirections(String format, int rasterType) throws Exception {
        ArchiveFixture edit = archive("native", rasterType);
        edit.capture(false);
        edit.spill();
        edit.replay(false);
        edit.assertOriginal();
        edit.replay(true);
        edit.assertChanged();
    }

    @Test
    void damagedArchiveDoesNotPartiallyReplay() throws Exception {
        ArchiveFixture edit = archive("corrupt", BufferedImage.TYPE_INT_ARGB);
        edit.capture(true);
        Path damaged = edit.corruptArchive();
        assertThrows(IOException.class, edit::readArchive);
        edit.assertChanged();

        edit.close();
        release(edit);
        assertFalse(Files.exists(damaged));
    }

    @Test
    void sharedBudgetSpillsOldestAndKeepsFiveAcrossSaveAndRedo() throws Exception {
        PageFixture pages = pages("archive/budget");
        Notebook book = pages.getBook();
        pages.move("right", 5);
        pages.save("five", false);

        ArchiveFixture.undoResident(book, 4);
        ArchiveFixture.awaitSpill(book);
        book.undo();
        assertFalse(book.canUndo());
        pages.assertPixel("original");
        assertFalse(book.replayActiveInk(true));
        pages.redo(5);
        pages.assertPixel("shifted");
        assertFalse(book.isModified());
    }
}
