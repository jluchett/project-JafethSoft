package com.jafethsoft.reporting.infrastructure.jasper;

import com.jafethsoft.reporting.domain.ReportGenerationException;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.imageio.ImageIO;
import org.springframework.stereotype.Component;

/**
 * Generador y cache thread-safe de marcas de agua diagonales PNG con transparencia alfa
 * usando la fuente embebida {@code Liberation Sans Bold} del classpath (100 % independiente del SO).
 *
 * <p>Reutilizable para {@code ANULADO} (E5 / Ola 1) y {@code ANULADA} (Ola 3 / Cuenta de Cobro).</p>
 */
@Component
public class WatermarkImageFactory {

    private static final String FONT_CLASSPATH = "fonts/liberation/LiberationSans-Bold.ttf";
    private static final int IMAGE_SIZE_PX = 900;
    private static final float FONT_SIZE_PT = 138f;
    private static final double ROTATION_DEGREES = -38.0;
    private static final Color WATERMARK_COLOR = new Color(220, 38, 38, 44);

    private final Font baseFont;
    private final Map<String, byte[]> watermarkCache = new ConcurrentHashMap<>();

    public WatermarkImageFactory() {
        this.baseFont = loadLiberationBoldFont();
        // Pre-genera la marca de agua oficial de E5 en arranque
        getWatermarkBytes("ANULADO");
    }

    public InputStream createWatermarkStream(String text) {
        return new ByteArrayInputStream(resolveCachedWatermark(text));
    }

    public byte[] getWatermarkBytes(String text) {
        byte[] cached = resolveCachedWatermark(text);
        return Arrays.copyOf(cached, cached.length);
    }

    private byte[] resolveCachedWatermark(String text) {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("El texto de marca de agua es obligatorio.");
        }
        String normalized = text.strip().toUpperCase(Locale.ROOT);
        return watermarkCache.computeIfAbsent(normalized, this::renderWatermarkPng);
    }

    private Font loadLiberationBoldFont() {
        ClassLoader classLoader = Thread.currentThread().getContextClassLoader();
        if (classLoader == null) {
            classLoader = WatermarkImageFactory.class.getClassLoader();
        }
        try (InputStream fontStream = classLoader.getResourceAsStream(FONT_CLASSPATH)) {
            if (fontStream == null) {
                throw new ReportGenerationException(
                        "No se encontró la fuente embebida para marca de agua: " + FONT_CLASSPATH);
            }
            return Font.createFont(Font.TRUETYPE_FONT, fontStream).deriveFont(Font.BOLD, FONT_SIZE_PT);
        } catch (FontFormatException | IOException ex) {
            throw new ReportGenerationException(
                    "Error al cargar la fuente Liberation Sans Bold para la marca de agua.", ex);
        }
    }

    private byte[] renderWatermarkPng(String label) {
        BufferedImage image = new BufferedImage(IMAGE_SIZE_PX, IMAGE_SIZE_PX, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g2d = image.createGraphics();
        try {
            g2d.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2d.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g2d.setColor(WATERMARK_COLOR);
            g2d.setFont(baseFont);

            FontMetrics metrics = g2d.getFontMetrics();
            int textWidth = metrics.stringWidth(label);
            int textHeight = metrics.getAscent() - metrics.getDescent();

            AffineTransform original = g2d.getTransform();
            g2d.rotate(Math.toRadians(ROTATION_DEGREES), IMAGE_SIZE_PX / 2.0, IMAGE_SIZE_PX / 2.0);
            int x = (IMAGE_SIZE_PX - textWidth) / 2;
            int y = (IMAGE_SIZE_PX + textHeight) / 2;
            g2d.drawString(label, x, y);
            g2d.setTransform(original);
        } finally {
            g2d.dispose();
        }

        try (ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            ImageIO.write(image, "png", output);
            return output.toByteArray();
        } catch (IOException ex) {
            throw new ReportGenerationException("Error al codificar la imagen PNG de marca de agua.", ex);
        }
    }
}
