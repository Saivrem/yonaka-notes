package org.dustyroom.notes.fe;

import java.io.IOException;
import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.editor.ToolSettings;

import static org.junit.jupiter.api.Assertions.*;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
final class DrawingControls {
    static void assertSettings(CanvasFixture canvas, String name) throws IOException {
        PageCanvas page = canvas.getPage();
        String rgb = "%06x".formatted(page.penColor().getRGB() & 0xffffff);
        ToolSettings actual = new ToolSettings(page.getTool(), page.opacity(), page.getTool().getMaximumOpacity(), rgb);
        FixtureFiles.ROOT.assertByExpected("editor/color/" + name + ".json", ToolSettings.class, actual);
    }

    static void assertMouseMatchesStylus(CanvasFixture canvas) {
        canvas.gesture("mouseTap");
        int expected = canvas.getPage().page().getRGB(40, 40);
        canvas.editUndo();
        canvas.gesture("stylusTap");
        assertEquals(expected, canvas.getPage().page().getRGB(40, 40));
    }

    static int assertTranslucentBlue(PageCanvas page) {
        int blue = page.page().getRGB(40, 60);
        assertEquals(128, blue >>> 24);
        assertTrue((blue & 255) > (blue >> 16 & 255));
        return blue;
    }
}
