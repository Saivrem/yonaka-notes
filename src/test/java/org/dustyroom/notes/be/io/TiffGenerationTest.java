package org.dustyroom.notes.be.io;

import java.io.IOException;
import org.dustyroom.notes.support.tiff.TiffTestBase;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvFileSource;

class TiffGenerationTest extends TiffTestBase {
    @ParameterizedTest(name = "{0}")
    @CsvFileSource(resources = "/tiff/source-budgets.csv", numLinesToSkip = 1)
    void preservesIndependentReadersOfARemovedFileAndClosesItsGeneration(String name, long limit) throws IOException {
        GenerationReaders readers = new GenerationReaders(install("tiff/two-pages.tif"));
        readers.assertIndependentReadsAfterRemoval(limit);
    }
}
