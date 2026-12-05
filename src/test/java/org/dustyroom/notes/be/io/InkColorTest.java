package org.dustyroom.notes.be.io;

import org.dustyroom.notes.support.ink.InkTestBase;
import org.dustyroom.notes.support.ink.InkSession;
import org.junit.jupiter.api.Test;

class InkColorTest extends InkTestBase {
    @Test
    void comparesCoverageAcrossSamplesAndSeparateGestures() throws Exception {
        createInkNotebook("blank.json")
                .then(gesture("overlapping-red.json"))
                .thenAssert(inkMatches("red"))
                .then(stroke("blue-dot.json"))
                .thenAssert(inkMatches("red-and-blue"))
                .then(InkSession::undo)
                .thenAssert(inkMatches("red"))
                .then(InkSession::redo)
                .then(InkSession::saveAs)
                .then(closeInkNotebook())
                .thenAssert(compositeMatches("on-white-paper"))
                .then(reopenInkNotebook())
                .thenAssert(inkMatches("red-and-blue"))
                .execute();
    }

    @Test
    void addsColorToGrayTiffWithoutRoundingUntouchedSamples() throws Exception {
        openInkNotebook("gray16.tif")
                .then(drawDot("black-dot.json"))
                .then(stroke("color-dot.json"))
                .thenAssert(inkMatches("painted-dot"))
                .then(InkSession::undo)
                .then(InkSession::undo)
                .thenAssert(inkMatches("restored-gray"))
                .then(stroke("color-dot.json"))
                .then(InkSession::append)
                .then(InkSession::append)
                .thenAssert(pageEvicted(0))
                .then(selectPage(0))
                .thenAssert(inkMatches("painted-dot"))
                .then(InkSession::save)
                .then(reopenInkNotebook())
                .thenAssert(inkMatches("color-on-gray"))
                .execute();
    }
}
