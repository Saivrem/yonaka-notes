package org.dustyroom.notes.fe;

import java.io.IOException;
import java.nio.file.Path;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.editor.CanvasCase;
import org.dustyroom.notes.support.editor.Edt;
import org.dustyroom.notes.support.scenario.ScenarioStep;

abstract class CanvasTestBase extends EditorTestBase {
    final CanvasFixture canvas(String name) throws IOException {
        CanvasCase data = resources.json("editor/canvas/" + name + ".json", CanvasCase.class);
        return resource(CanvasFixture.class, () -> new CanvasFixture(this::installEditor, this::own, data));
    }

    final void onCanvas(String name, ScenarioStep<CanvasFixture> steps) throws Exception {
        CanvasFixture fixture = canvas(name);
        Edt.run(() -> {
            fixture.open();
            steps.run(fixture);
        });
    }

    final void onRepaintCanvas(String file, ScenarioStep<CanvasFixture> steps) throws Exception {
        Path input = workspace.resolve("repaint.tif");
        Notebook loaded = file == null ? null : own(TiffReader.open(resources.copy(file, input)));
        onCanvas("repaint", canvas -> {
            if (loaded != null) {
                canvas.getPage().showNotebook(loaded);
            }
            canvas.attachCanvasToRoot();
            steps.run(canvas);
        });
    }
}
