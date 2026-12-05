package org.dustyroom.notes.support.tiff;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import lombok.Value;
import org.dustyroom.notes.be.models.Notebook;
import org.dustyroom.notes.be.models.PrintResolution;

@Value
public class PrintedPage {
    int width;
    int height;
    PrintResolution resolution;

    public static List<PrintedPage> readAll(Notebook notebook) throws IOException {
        List<PrintedPage> pages = new ArrayList<>();
        for (int index = 0; index < notebook.pageCount(); index++) {
            pages.add(read(notebook, index));
        }
        return pages;
    }

    public static PrintedPage read(Notebook notebook, int index) throws IOException {
        notebook.select(index);
        BufferedImage page = notebook.getPage();
        return new PrintedPage(page.getWidth(), page.getHeight(), notebook.resolution(index));
    }
}
