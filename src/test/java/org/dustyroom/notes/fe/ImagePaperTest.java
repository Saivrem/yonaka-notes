package org.dustyroom.notes.fe;

import java.awt.image.BufferedImage;
import java.nio.file.Path;
import org.dustyroom.notes.support.editor.Edt;
import org.junit.jupiter.api.Test;

class ImagePaperTest extends CanvasTestBase {
    @Test
    void importedGuideSurvivesResizeEvictionAndReopening() throws Exception {
        Path source = resources.copy("editor/images/blue-guide.png", workspace.resolve("guide.png"));
        CanvasFixture canvas = canvas("image-paper");
        ImagePaperFixture paper = Edt.call(() -> new ImagePaperFixture(canvas, getProfile(), workspace.resolve("book.tif")));
        paper.choose(source);
        paper.awaitGuide();
        paper.drawAfterResizing(300, 100);
        paper.evictGuideAndSave(source);
        paper.assertComposite("saved");
        paper.eraseInReopenedNotebook();
        paper.assertComposite("erased");
    }

    @Test
    void cancelAndUnreadableImageKeepExistingGuide() throws Exception {
        Path broken = resources.copy("editor/images/broken.png", workspace.resolve("broken.png"));
        CanvasFixture canvas = canvas("invalid-guide");
        ImagePaperFixture paper = Edt.call(() -> new ImagePaperFixture(canvas, getProfile(), workspace.resolve("book.tif")));
        paper.choose(null);
        paper.assertCancelled();
        BufferedImage expected = paper.installExistingGuide();
        paper.choose(broken);
        paper.assertImportFailed(expected);
    }
}
