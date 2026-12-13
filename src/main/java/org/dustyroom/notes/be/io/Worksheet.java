package org.dustyroom.notes.be.io;

import lombok.Value;
import java.awt.image.BufferedImage;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;

import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

@Value
public class Worksheet {
    String filename;
    String label;

    public static final List<Worksheet> HIRAGANA = rows("Hiragana", "あいうえお かきくけこ さしすせそ たちつてと なにぬねの はひふへほ まみむめも やゆよ らりるれろ わをん");
    public static final List<Worksheet> KATAKANA = rows("Katakana", "アイウエオ カキクケコ サシスセソ タチツテト ナニヌネノ ハヒフヘホ マミムメモ ヤユヨ ラリルレロ ワヲン");
    public static final Worksheet KANJI = new Worksheet("Kanji-template.png", "漢字");

    private static List<Worksheet> rows(String script, String alphabet) {
        String[] rows = alphabet.split(" ");
        return IntStream.range(0, rows.length)
                .mapToObj(i -> new Worksheet(String.format(Locale.ROOT, "%s-%02d-%s.png", script, i + 1, rows[i]), rows[i]))
                .toList();
    }

    private InputStream open() throws IOException {
        InputStream input = Worksheet.class.getResourceAsStream("/worksheets/" + filename);
        if (input == null) {
            throw new FileNotFoundException(filename);
        }
        return input;
    }

    public BufferedImage read() throws IOException {
        try (InputStream input = open()) {
            BufferedImage image = ImageIO.read(input);
            if (image == null) {
                throw new IOException(filename);
            }
            return image;
        }
    }

    public void export(Path path) throws IOException {
        export(Publication.inspect(path));
    }

    public void export(Publication publication) throws IOException {
        Path path = publication.getPath();
        Path staged = Files.createTempFile(path.toAbsolutePath().getParent(), ".yonaka-", ".png");
        try {
            try (InputStream input = open()) {
                Files.copy(input, staged, REPLACE_EXISTING);
            }
            publication.publish(staged);
        } finally {
            Publication.cleanup(staged);
        }
    }
}
