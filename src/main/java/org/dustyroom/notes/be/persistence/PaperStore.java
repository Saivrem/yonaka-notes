package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import org.dustyroom.notes.be.i18n.I18n;
import org.dustyroom.notes.be.models.NotebookPaper;
import org.dustyroom.notes.be.models.Paper;
import org.jooq.DSLContext;

public final class PaperStore {
    @Getter(AccessLevel.PACKAGE)
    private final SqliteDatabase database;
    @Getter(value = AccessLevel.PRIVATE, lazy = true)
    private final PaperRepository repository = new PaperRepository(database);

    public PaperStore(Path database) {
        this.database = new SqliteDatabase(database, SqliteSchema.PAPER);
    }

    public static PaperStore local() {
        return new PaperStore(localDatabase());
    }

    public static Path localDatabase() {
        String override = System.getProperty("yonaka.notes.database");
        return override == null ? Path.of(System.getProperty("user.home"), ".yonaka-notes", "settings.sqlite3")
                : Path.of(override).toAbsolutePath();
    }

    void forgetAttached(DSLContext sql, UUID id) {
        getRepository().forgetAttached(sql, id);
    }

    public boolean exists() {
        return Files.isRegularFile(database.getPath());
    }

    public UUID findImport(String hash) throws IOException {
        try {
            return getRepository().findImport(hash);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.legacyId"), failure);
        }
    }

    public UUID identify(String hash) throws IOException {
        try {
            return getRepository().identify(hash);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.identify"), failure);
        }
    }

    public NotebookPaper load(UUID id) throws IOException {
        try {
            return getRepository().load(id);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException(I18n.text("error.loadPaper"), failure);
        }
    }

    public NotebookPaper loadLegacy(UUID id) throws IOException {
        try {
            return getRepository().loadLegacy(id);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new IOException(I18n.text("error.legacyPaper"), failure);
        }
    }

    public void set(UUID id, int page, Paper preset) throws IOException {
        try {
            getRepository().set(id, page, preset);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.savePaper"), failure);
        }
    }

    public void applyToNotebook(UUID id, Paper preset) throws IOException {
        try {
            getRepository().applyToNotebook(id, preset);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.applyPaper"), failure);
        }
    }

    public void copy(UUID original, UUID copy) throws IOException {
        try {
            getRepository().copy(original, copy);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.copyPaper"), failure);
        }
    }

    public void forget(UUID id) throws IOException {
        try {
            getRepository().forget(id);
        } catch (SQLException failure) {
            throw new IOException(I18n.text("error.removePaper"), failure);
        }
    }
}
