package org.dustyroom.notes.be.persistence;

import java.io.IOException;
import java.sql.SQLException;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.dustyroom.notes.be.models.Paper;
import org.jooq.Field;
import org.jooq.Table;

import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.table;

@RequiredArgsConstructor
final class PaperRepository {
    private static final Table<?> NOTEBOOK_PAPER = table(name("notebook_paper"));
    private static final Table<?> PAPER = table(name("paper"));
    private static final Field<String> DOCUMENT = field(name("document"), String.class);
    private static final Field<String> PRESET = field(name("preset"), String.class);

    private final SqliteDatabase database;

    void applyToNotebook(UUID id, Paper preset) throws SQLException, IOException {
        String document = id.toString();
        database.transaction(sql -> {
            sql.insertInto(NOTEBOOK_PAPER, DOCUMENT, PRESET)
               .values(document, preset.name())
               .onConflict(DOCUMENT)
               .doUpdate()
               .set(PRESET, excluded(PRESET))
               .execute();
            sql.deleteFrom(PAPER)
               .where(DOCUMENT.eq(document))
               .execute();
        });
    }
}
