// SPDX-License-Identifier: LGPL-3.0-or-later
package jpen.provider.osx;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

final class BundledLibrary {
    private static boolean loaded;

    private BundledLibrary() {
    }

    static synchronized void load() {
        if (loaded) {
            return;
        }

        String filename = "libjpen-2-3.dylib";
        try (InputStream source = BundledLibrary.class.getResourceAsStream("/jpen/native/" + filename)) {
            if (source == null) {
                throw new UnsatisfiedLinkError("Missing bundled JPen library " + filename);
            }
            Path directory = Files.createTempDirectory("jpen-");
            Path binary = directory.resolve(filename);
            try {
                Files.copy(source, binary);
                System.load(binary.toAbsolutePath().toString());
                loaded = true;
            } finally {
                Files.deleteIfExists(binary);
                Files.deleteIfExists(directory);
            }
        } catch (IOException error) {
            UnsatisfiedLinkError failure = new UnsatisfiedLinkError("Unable to extract " + filename);
            failure.initCause(error);
            throw failure;
        }
    }
}
