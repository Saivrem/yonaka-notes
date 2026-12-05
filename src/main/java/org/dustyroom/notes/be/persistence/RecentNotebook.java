package org.dustyroom.notes.be.persistence;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import java.util.UUID;
import lombok.Value;
import org.dustyroom.notes.be.io.TiffDetails;

@Value
public class RecentNotebook {
    Path path;
    UUID id;
    BufferedImage cover;
    TiffDetails details;
    FileStamp stamp;

    public static RecentNotebook read(Path path, UUID id, BufferedImage cover, TiffDetails details) throws IOException {
        return new RecentNotebook(path, id, cover, details, FileStamp.read(path));
    }

    public String getTitle() {
        String title = details == null ? "" : details.getInfo().getTitle();
        return title.isEmpty() ? path.getFileName().toString() : title;
    }
}
