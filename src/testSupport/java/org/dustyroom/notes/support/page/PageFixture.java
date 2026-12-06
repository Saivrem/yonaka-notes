package org.dustyroom.notes.support.page;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.io.TiffReader;
import org.dustyroom.notes.be.models.ImagePlacement;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.services.NotebookDocuments;
import org.dustyroom.notes.support.FixtureFiles;
import org.dustyroom.notes.support.notebook.RasterChecks;

import static org.junit.jupiter.api.Assertions.*;

@RequiredArgsConstructor
public final class PageFixture implements AutoCloseable {
    public static final FixtureFiles PAGES = new FixtureFiles("/pages/");
    private final Path directory;
    private String name;
    private PageCase spec;
    @Getter private Notebook book;

    void start(String name) throws IOException {
        close();
        this.name = name;
        spec = PAGES.json(name + ".json", PageCase.class);
        if (spec.getTiff() != null) {
            PAGES.copy(spec.getTiff(), file("source"));
            reopen("source");
        } else if (spec.getImage() != null) {
            book = new Notebook(PAGES.image(spec.getImage()));
        } else {
            book = Notebook.blank(spec.getWidth(), spec.getHeight());
        }
    }

    public Path file(String name) {
        return directory.resolve(name + ".tif");
    }

    public void save(String name, boolean saveAs) throws IOException {
        NotebookDocuments.save(book, file(name), saveAs);
    }

    public void saveAndReopen(String name, boolean saveAs) throws IOException {
        save(name, saveAs);
        reopen(name);
    }

    public void reopen(String name) throws IOException {
        close();
        book = TiffReader.open(file(name));
    }

    public void discardFile(String name) throws IOException {
        Files.delete(file(name));
    }

    public void append(int count) throws IOException {
        for (int i = 0; i < count; i++) {
            book.append();
        }
    }

    public void draw(String stroke) {
        spec.getStrokes().get(stroke).draw(book);
    }

    public void erase(String stroke) {
        spec.getStrokes().get(stroke).erase(book);
    }

    public void drawNumberedDots(int count) {
        for (int index = 0; index < count; index++) {
            draw("dot" + index);
        }
    }

    public void repeatStrokeAndErase(String stroke, String eraser, int times) {
        for (int i = 0; i < times; i++) {
            draw(stroke);
            erase(eraser);
        }
    }

    public int undoAll() throws IOException {
        int count = 0;
        while (book.canUndo()) {
            book.undo();
            count++;
        }
        return count;
    }

    public void redo(int count) throws IOException {
        for (int i = 0; i < count; i++) {
            book.redo();
        }
    }

    public void placePixel(String name) {
        spec.getSamples().get(name).paint(book.getPage());
    }

    public void move(String selection) throws IOException {
        spec.getMoves().get(selection).apply(book);
    }

    public void move(String selection, int times) throws IOException {
        for (int i = 0; i < times; i++) {
            move(selection);
        }
    }

    public ImagePlacement placement(String name) {
        return spec.getPlacements().get(name);
    }

    public void adjust(String placement) throws IOException {
        book.adjustImage(book.readOriginal(book.currentIndex()), placement(placement));
    }

    public void fitImage(String name) throws IOException {
        book.fitImagePaper(PAGES.image(name));
    }

    public void assertHistory(String state) {
        assertEquals(spec.getHistory().get(state), HistoryState.read(book), name + "/" + state);
    }

    public void assertCheckpoint(String state) {
        assertHistory(state);
        spec.getCheckpointSamples().getOrDefault(state, List.of()).forEach(this::assertPixel);
    }

    public void undo() throws IOException {
        book.undo();
    }

    public void redo() throws IOException {
        book.redo();
    }

    public void assertPixel(String name) {
        assertPixel(name, book.getPage());
    }

    public void assertPixel(String name, BufferedImage image) {
        spec.getSamples().get(name).assertMatches(image, name);
    }

    public void assertImage(String expected, BufferedImage actual) throws IOException {
        RasterChecks.assertPixels(PAGES.image(expected), actual, expected);
    }

    public void assertJpegPaper(String expected, BufferedImage actual) throws IOException {
        BufferedImage reference = PAGES.image(expected);
        assertEquals(reference.getWidth(), actual.getWidth());
        assertEquals(reference.getHeight(), actual.getHeight());
        RasterChecks.assertJpegPaper(RasterChecks.pixels(reference), actual);
    }

    public void assertJpegPixel(String name, BufferedImage image, int tolerance) {
        RasterProbe probe = spec.getSamples().get(name);
        RasterChecks.assertJpegColor(probe.getArgb(), image.getRGB(probe.getX(), probe.getY()), tolerance);
    }

    public void assertPage(String expected) throws IOException {
        assertImage(expected, book.getPage());
    }

    @Override
    public void close() {
        if (book != null) {
            book.close();
            book = null;
        }
    }
}
