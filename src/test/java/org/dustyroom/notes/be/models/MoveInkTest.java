package org.dustyroom.notes.be.models;

import org.dustyroom.notes.support.page.PageFixture;
import org.dustyroom.notes.support.page.PageTestBase;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;

class MoveInkTest extends PageTestBase {
    @Test
    void overlapBlendsWithoutTouchingPaperAndClippingIsOneEdit() throws Exception {
        PageFixture pages = pages("move/overlap");
        Notebook book = pages.getBook();
        book.setImagePaper(PageFixture.PAGES.image("move/paper.png"));
        pages.save("move", true);

        pages.move("overlap");
        pages.assertPage("move/overlap.png");
        pages.assertImage("move/paper.png", book.readBackground(0));
        book.undo();
        pages.assertPage("move/before.png");
        assertFalse(book.isModified());
        book.redo();
        pages.assertPage("move/overlap.png");

        pages.move("clip");
        pages.assertPage("move/clipped.png");
        book.undo();
        pages.assertPage("move/overlap.png");
        book.redo();
        pages.save("move", false);
        pages.reopen("move");
        pages.assertPage("move/clipped.png");
        pages.assertJpegPaper("move/paper.png", pages.getBook().readBackground(0));
    }

    @Test
    void restoresOpaqueSixteenBitInkInOneStep() throws Exception {
        PageFixture pages = pages("move/gray");
        pages.move("right");
        pages.assertPixel("transparent");
        pages.assertPixel("moved");
        pages.getBook().undo();
        pages.assertPixel("restored");
        pages.assertPixel("opaque");
        pages.assertHistory("restored");
    }

    @Test
    void ignoresEmptyAndStationarySelectionsAndRestoresFullyClippedInk() throws Exception {
        PageFixture pages = pages("move/empty");
        pages.move("empty");
        pages.placePixel("blue");
        pages.move("stationary");
        pages.assertHistory("initial");
        pages.move("outside");
        pages.assertPixel("clear");
        pages.getBook().undo();
        pages.assertPixel("blue");
        pages.assertHistory("restored");
    }

    @Test
    void largeMoveCanStillBeUndoneAndRedone() throws Exception {
        PageFixture pages = pages("move/large");
        pages.move("outside");
        pages.assertPixel("clear");
        pages.getBook().undo();
        pages.assertPixel("restored");
        pages.assertHistory("restored");
        pages.getBook().redo();
        pages.assertPixel("origin");
    }
}
