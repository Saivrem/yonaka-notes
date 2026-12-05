package org.dustyroom.notes.be.services;

import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.support.page.FactoryTestBase;
import org.junit.jupiter.api.Test;

class NotebookFactoryTest extends FactoryTestBase {
    @Test
    void createsAnIndependentTransparentPageForEachNotebook() throws Exception {
        Notebook first = blankNotebook();
        mark(first);

        Notebook second = blankNotebook();
        assertIndependentBlank(first, second);
    }
}
