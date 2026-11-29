import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import javax.swing.ImageIcon;

class CheckDesktopIcon {
    private static final int SIZE = 32;

    public static void main(String[] args) throws IOException {
        int[] expected = thumbnail(Path.of(args[0]));
        int[] installed = thumbnail(Path.of(args[1]));

        // jpackage may resample the desktop icon. Compare premultiplied color and alpha.
        for (int shift : new int[]{0, 8, 16, 24}) {
            long squaredError = 0;
            for (int i = 0; i < expected.length; i++) {
                int difference = ((expected[i] >>> shift) & 255) - ((installed[i] >>> shift) & 255);
                squaredError += (long) difference * difference;
            }
            double rms = Math.sqrt((double) squaredError / expected.length);
            if (rms > 10) {
                throw new IllegalStateException("Installed desktop icon differs at channel " + shift + ", RMS " + rms);
            }
        }
    }

    private static int[] thumbnail(Path path) throws IOException {
        BufferedImage image = ImageIO.read(path.toFile());
        if (image == null || image.getWidth() != image.getHeight() || image.getWidth() < SIZE) {
            throw new IOException("Invalid desktop icon: " + path);
        }
        System.out.println(path + " (" + image.getWidth() + " px)");
        BufferedImage scaled = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D graphics = scaled.createGraphics();
        try {
            ImageIcon thumbnail = new ImageIcon(image.getScaledInstance(SIZE, SIZE, Image.SCALE_SMOOTH));
            graphics.drawImage(thumbnail.getImage(), 0, 0, null);
        } finally {
            graphics.dispose();
        }
        return (int[]) scaled.getRaster().getDataElements(0, 0, SIZE, SIZE, null);
    }
}
