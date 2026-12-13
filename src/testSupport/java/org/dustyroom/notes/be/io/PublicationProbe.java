package org.dustyroom.notes.be.io;

import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.i18n.LocalizedIOException;
import org.dustyroom.notes.support.TestJvm;
import org.dustyroom.notes.support.tiff.StagingFiles;

import static org.junit.jupiter.api.Assertions.*;

final class PublicationProbe {
    private static final String READY = "writer-ready";

    static void replaceWhileAnotherProcessWaits(StagingFiles files, String winner, String contender) throws Exception {
        Path target = files.getTarget();
        Path first = files.stage(winner);
        Path second = files.stage(contender);
        Path directory = target.getParent();
        try (FileChannel channel = FileChannel.open(directory.resolve(".yonaka-save.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE);
             FileLock lock = channel.lock();
             TestJvm writer = new TestJvm(directory, PublicationProbe.class, 128, target.toString(), second.toString())) {
            writer.awaitBlocked(directory.resolve(READY));
            Files.move(first, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            lock.release();
            writer.assertSucceeded();
        }
    }

    public static void main(String[] args) throws Exception {
        Publication publication = Publication.inspect(Path.of(args[0]));
        Files.createFile(Path.of(READY));
        LocalizedIOException conflict = assertThrows(LocalizedIOException.class, () -> publication.publish(Path.of(args[1])));
        assertEquals(I18n.text("file.changed"), conflict.getMessage());
    }
}
