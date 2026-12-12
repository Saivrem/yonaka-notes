package org.dustyroom.notes.be.io;

import lombok.AccessLevel;
import lombok.NoArgsConstructor;
import org.dustyroom.notes.be.i18n.I18n;
import java.awt.image.BufferedImage;
import java.awt.color.ICC_ColorSpace;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.dustyroom.notes.be.models.NotebookInfo;
import org.dustyroom.notes.be.models.PrintResolution;
import org.dustyroom.notes.be.models.Paper;
import org.dustyroom.notes.be.models.ImagePlacement;
import java.util.List;
import java.util.ArrayList;
import java.awt.Graphics2D;
import javax.imageio.plugins.tiff.*;
import org.dustyroom.notes.be.services.PaperRenderer;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriter;
import javax.imageio.ImageWriteParam;
import javax.imageio.stream.FileImageOutputStream;
import org.dustyroom.notes.be.models.Notebook;

import static java.nio.file.StandardCopyOption.ATOMIC_MOVE;
import static java.nio.file.StandardCopyOption.REPLACE_EXISTING;

@NoArgsConstructor(access = AccessLevel.PRIVATE)
public final class TiffWriter {
    public static void save(BufferedImage page, Path destination) throws IOException {
        if (Files.exists(destination) && TiffReader.pageCount(destination) > 1) {
            throw new IOException(I18n.text("error.singleRaster"));
        }
        save(new Notebook(page), destination);
    }

    public static void save(Notebook notebook, Path destination) throws IOException {
        save(notebook, destination, notebook.getId());
    }

    public static List<TiffPage> save(Notebook notebook, Path destination, UUID id) throws IOException {
        return save(notebook, destination, id, null);
    }

    public static List<TiffPage> save(Notebook notebook, Path destination, UUID id, BufferedImage activeInk) throws IOException {
        return write(notebook, destination, id, activeInk, false);
    }

    public static void saveDocument(Notebook notebook, Path destination, UUID id) throws IOException {
        notebook.pinSource();
        write(notebook, destination, id, null, true);
    }

    private static List<TiffPage> write(Notebook notebook, Path destination, UUID id, BufferedImage activeInk,
                                        boolean attach) throws IOException {
        Path target = destination.toAbsolutePath();
        Path staging = Files.createTempFile(target.getParent(), ".yonaka-", ".tif");
        try {
            List<JpegPaper> papers = encode(notebook, staging, id, activeInk);
            TiffLayers.link(staging, papers);
            List<TiffPage> layout = TiffLayers.read(staging);
            if (attach) {
                try (TiffGeneration generation = TiffGeneration.published(target, staging)) {
                    Files.move(staging, target, ATOMIC_MOVE, REPLACE_EXISTING);
                    notebook.savedTo(generation, layout);
                }
            } else {
                Files.move(staging, target, ATOMIC_MOVE, REPLACE_EXISTING);
            }
            return layout;
        } finally {
            Files.deleteIfExists(staging);
        }
    }

    private static List<JpegPaper> encode(Notebook notebook, Path staging, UUID id, BufferedImage activeInk) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
        try (FileImageOutputStream output = new FileImageOutputStream(staging.toFile())) {
            writer.setOutput(output);
            ImageWriteParam parameters = writer.getDefaultWriteParam();
            parameters.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            parameters.setCompressionType("Deflate");
            parameters.setCompressionQuality(0.8f);
            ImageWriteParam jpeg = writer.getDefaultWriteParam();
            jpeg.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
            jpeg.setCompressionType("JPEG");
            jpeg.setCompressionQuality(JpegPaper.QUALITY);
            List<JpegPaper> papers = new ArrayList<>(notebook.pageCount());
            writer.prepareWriteSequence(null);
            for (int index = 0; index < notebook.pageCount(); index++) {
                int density = notebook.density(index);
                BufferedImage ink = activeInk != null && index == notebook.currentIndex() ? activeInk : notebook.readPage(index);
                BufferedImage paper = notebook.readBackground(index);
                if (paper == null) {
                    paper = PaperRenderer.render(notebook.paper(index), ink.getWidth(), ink.getHeight(), density);
                }
                BufferedImage composite = new BufferedImage(ink.getWidth(), ink.getHeight(), BufferedImage.TYPE_INT_RGB);
                Graphics2D graphics = composite.createGraphics();
                try {
                    graphics.drawImage(paper, 0, 0, null);
                    graphics.drawImage(ink, 0, 0, null);
                } finally {
                    graphics.dispose();
                }
                String description = TiffLayers.FORMAT + notebook.paper(index).name() + " " + notebook.getDefaultPaper().name();
                boolean hasOriginal = notebook.paper(index) == Paper.IMAGE;
                if (composite.getWidth() > 65000) {
                    jpeg.setTilingMode(ImageWriteParam.MODE_EXPLICIT);
                    jpeg.setTiling(512, 512, 0, 0);
                } else {
                    jpeg.setTilingMode(ImageWriteParam.MODE_DISABLED);
                }
                writeImage(writer, jpeg, composite, description, density, index == 0 ? notebook.getInfo().withId(id) : null, hasOriginal, notebook.resolution(index), notebook.paperName(index));
                papers.add(notebook.encodedBackground(index, paper));
                writeImage(writer, parameters, ink, TiffLayers.INK, 0, null, false, null, null);
                if (hasOriginal) {
                    ImagePlacement placement = notebook.placement(index);
                    String settings = "%s%d %d %d %d".formatted(TiffLayers.ORIGINAL, placement.getX(), placement.getY(),
                            placement.getScale(), placement.getOpacity());
                    writeImage(writer, parameters, notebook.readOriginal(index), settings, 0, null, false, null, null);
                }
            }
            writer.endWriteSequence();
            return papers;
        } finally {
            writer.dispose();
        }
    }

    private static void writeImage(ImageWriter writer, ImageWriteParam params, BufferedImage image,
                                   String description, int compositeDensity, NotebookInfo info, boolean hasOriginal, PrintResolution resolution, String paperName) throws IOException {
        IIOMetadata metadata = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(image), params);
        TIFFDirectory directory = TIFFDirectory.createFromMetadata(metadata);
        TIFFTag name = BaselineTIFFTagSet.getInstance().getTag(BaselineTIFFTagSet.TAG_IMAGE_DESCRIPTION);
        directory.addTIFFField(new TIFFField(name, TIFFTag.TIFF_ASCII, 1, new String[]{description}));
        if (resolution != null) {
            BaselineTIFFTagSet tags = BaselineTIFFTagSet.getInstance();
            directory.addTIFFField(new TIFFField(tags.getTag(BaselineTIFFTagSet.TAG_X_RESOLUTION), TIFFTag.TIFF_RATIONAL,
                    1, new long[][]{{resolution.getXNumerator(), resolution.getXDenominator()}}));
            directory.addTIFFField(new TIFFField(tags.getTag(BaselineTIFFTagSet.TAG_Y_RESOLUTION), TIFFTag.TIFF_RATIONAL,
                    1, new long[][]{{resolution.getYNumerator(), resolution.getYDenominator()}}));
            directory.addTIFFField(new TIFFField(tags.getTag(BaselineTIFFTagSet.TAG_RESOLUTION_UNIT), resolution.getUnit()));
        }
        if (image.getColorModel().getColorSpace() instanceof ICC_ColorSpace space && !space.isCS_sRGB()) {
            byte[] profile = space.getProfile().getData();
            TIFFTag icc = BaselineTIFFTagSet.getInstance().getTag(BaselineTIFFTagSet.TAG_ICC_PROFILE);
            directory.addTIFFField(new TIFFField(icc, TIFFTag.TIFF_UNDEFINED, profile.length, profile));
        }
        if (paperName != null && hasOriginal) {
            byte[] bytes = paperName.getBytes(StandardCharsets.UTF_8);
            TIFFTag tag = new TIFFTag("YonakaPaperName", TiffLayers.PAPER_NAME, 1 << TIFFTag.TIFF_BYTE);
            directory.addTIFFField(new TIFFField(tag, TIFFTag.TIFF_BYTE, bytes.length, bytes));
        }
        if (hasOriginal) {
            TIFFTag original = new TIFFTag("YonakaOriginalIFD", TiffLayers.ORIGINAL_IFD, 1 << TIFFTag.TIFF_LONG);
            directory.addTIFFField(new TIFFField(original, TIFFTag.TIFF_LONG, 1, new long[1]));
        }
        if (compositeDensity > 1) {
            TIFFTag density = new TIFFTag("YonakaRasterDensity", TiffLayers.RASTER_DENSITY, 1 << TIFFTag.TIFF_LONG);
            directory.addTIFFField(new TIFFField(density, TIFFTag.TIFF_LONG, 1, new long[]{compositeDensity}));
        }
        if (compositeDensity > 0) {
            TIFFTag children = new TIFFTag("SubIFDs", TiffLayers.SUB_IFDS, 1 << TIFFTag.TIFF_LONG);
            directory.addTIFFField(new TIFFField(children, TIFFTag.TIFF_LONG, 2, new long[2]));
        }
        metadata = directory.getAsMetadata();
        if (info != null) {
            metadata = NotebookXmp.write(metadata, info);
        }
        writer.writeToSequence(new IIOImage(image, null, metadata), params);
    }

    public static long stageRaster(BufferedImage image, Path target) throws IOException {
        Path temporary = Files.createTempFile(target.getParent(), "yonaka-stage-", ".tif");
        try {
            ImageWriter writer = ImageIO.getImageWritersByFormatName("TIFF").next();
            try (FileImageOutputStream output = new FileImageOutputStream(temporary.toFile())) {
                writer.setOutput(output);
                writer.prepareWriteSequence(null);
                writeImage(writer, writer.getDefaultWriteParam(), image, TiffLayers.INK, 0, null, false, null, null);
                writer.endWriteSequence();
            } finally {
                writer.dispose();
            }
            long offset = TiffLayers.read(temporary).getFirst().getImage();
            Files.move(temporary, target, ATOMIC_MOVE, REPLACE_EXISTING);
            return offset;
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
