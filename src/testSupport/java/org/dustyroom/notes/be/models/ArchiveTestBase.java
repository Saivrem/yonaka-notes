package org.dustyroom.notes.be.models;

import java.io.IOException;
import org.dustyroom.notes.support.page.PageTestBase;

abstract class ArchiveTestBase extends PageTestBase {
    final ArchiveFixture archive(String fixture, int type) throws IOException {
        return own(new ArchiveFixture(fixture, type));
    }
}
