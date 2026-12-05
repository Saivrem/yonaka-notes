package org.dustyroom.notes.fe;

import java.io.IOException;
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
}
