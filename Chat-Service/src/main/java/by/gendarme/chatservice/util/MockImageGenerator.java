package by.gendarme.chatservice.util;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Base64;

/**
 * Creates a deterministic abstract placeholder image without relying on
 * system fonts (important for minimal Alpine containers).
 */
public final class MockImageGenerator {

    private MockImageGenerator() {
    }

    public static String placeholderPngBase64(String prompt, int size) {
        int width = size <= 0 ? 512 : Math.min(size, 1024);
        int height = width;
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = image.createGraphics();
        try {
            graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            graphics.setPaint(new GradientPaint(0, 0, new Color(49, 46, 129),
                    width, height, new Color(124, 58, 237)));
            graphics.fillRect(0, 0, width, height);

            int hash = Math.abs(prompt == null ? 0 : prompt.hashCode());
            graphics.setColor(new Color(255, 255, 255, 35));
            for (int i = 0; i < 12; i++) {
                int radius = 40 + ((hash >> (i % 16)) & 127);
                int x = (hash * (i + 3)) % width;
                int y = (hash * (i + 7)) % height;
                graphics.fillOval(x - radius / 2, y - radius / 2, radius, radius);
            }
            graphics.setColor(new Color(255, 255, 255, 90));
            graphics.drawLine(0, height / 2, width, height / 2);
            graphics.drawLine(width / 2, 0, width / 2, height);
        } finally {
            graphics.dispose();
        }

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return Base64.getEncoder().encodeToString(output.toByteArray());
        } catch (Exception ex) {
            throw new IllegalStateException("Cannot generate placeholder image", ex);
        }
    }
}
