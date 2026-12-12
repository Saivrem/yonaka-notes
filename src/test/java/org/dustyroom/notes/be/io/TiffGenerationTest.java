package org.dustyroom.notes.be.io;

import java.io.IOException;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.api.Test;

class TiffGenerationTest extends TiffTestBase {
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
