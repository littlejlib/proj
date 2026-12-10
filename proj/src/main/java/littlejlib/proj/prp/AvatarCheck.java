package littlejlib.proj.prp;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.util.HashMap;

/**
 * GitHub answers for an owner with no picture by drawing a symmetric pattern of a few flat colours on
 * a light background (answered at 420 px whatever size was asked, with exactly 2 colours). That is not a
 * logo and must not be kept as the project's icon. A real logo has many colours (a flat-looking one
 * measured 105 at 64 px, from antialiasing); every pixel is counted exactly and 6 or fewer means made up.
 */
public final class AvatarCheck {

    private AvatarCheck() { }

    static final int MAX_COLOURS = 6;

    /** False when the bytes are not a readable image: there is nothing to say about it. */
    public static boolean madeUp(byte[] image) {
        try {
            var img = ImageIO.read(new ByteArrayInputStream(image));
            return img != null && colours(img) <= MAX_COLOURS;
        } catch (java.io.IOException | RuntimeException | LinkageError e) {
            return false;
        }
    }

    static int colours(java.awt.image.BufferedImage img) {
        var counts = new HashMap<Integer, Integer>();
        for (var y = 0; y < img.getHeight(); y++) {
            for (var x = 0; x < img.getWidth(); x++) {
                var argb = img.getRGB(x, y);
                counts.merge((argb >>> 24) < 16 ? 0 : argb, 1, Integer::sum);
            }
        }
        return counts.size();
    }
}
