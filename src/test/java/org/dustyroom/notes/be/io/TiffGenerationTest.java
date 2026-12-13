package org.dustyroom.notes.be.io;

import java.io.IOException;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class TiffGenerationTest extends TiffTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/replaced-sources.csv", numLinesToSkip = 1)
    void rejectsAReplacementWhileCapturingTheSource(String label, String layout, String replacement) throws IOException {
        GenerationReaders readers = readers();
        readers.rejectReplacementDuringCapture(layout, replacement);
        readers.assertCaptureReleased();
    }

    @Test
    void decodesAllPagesFromTheSameCaptureWhenTheFileIsReplacedBeforeDecoding() throws IOException {
        GenerationReaders readers = readers();
        try (Notebook book = readers.replaceBeforeDecoding("home/blue-ink.tif")) {
            assertPage("tiff/first-page.png", book);
            book.select(1);
            assertPage("tiff/second-page.png", book);
        }
        readers.assertCaptureReleased();
    }

    @Test
    void rejectsNonTiffInputBeforeCapturingItsBody() throws IOException {
        new GenerationReaders(install("tiff/first-page.png")).rejectInvalidCapture();
    }

    @Test
    void rejectingAnInvalidHeaderReleasesTheReaderAndTheCapture() throws IOException {
        GenerationReaders readers = readers();
        readers.rejectInvalidDecoderInput(install("tiff/first-page.png"));
        readers.assertCaptureReleased();
    }

    @Test
    void preservesIndependentReadersAfterRemovingTheSource() throws IOException {
        readers().assertIndependentReadsAfterRemoval();
    }

    @Test
    void anInterruptedReadLeavesTheLastReaderUsableAfterClosingTheOwner() throws Exception {
        readers().assertLastReaderSurvivesInterruption();
    }

    private GenerationReaders readers() throws IOException {
        return new GenerationReaders(install("tiff/two-pages.tif"));
    }
}
