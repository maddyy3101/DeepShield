package com.deepshield.report;

import com.deepshield.client.InferenceClient;
import com.lowagie.text.Image;
import java.awt.Color;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Optional;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ReportImages {
    private static final int MAX_WIDTH = 600;
    private final InferenceClient inference;

    Optional<Image> overlay(String path) {
        return inference.fetchImage(path).flatMap(this::resize);
    }

    Optional<Image> original(String path) {
        return inference.fetchOriginalImage(path).flatMap(this::resize);
    }

    private Optional<Image> resize(byte[] bytes) {
        try (var input = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            var readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) return Optional.empty();
            var reader = readers.next();
            BufferedImage source;
            try {
                reader.setInput(input);
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if ((long) width * height > 16_000_000) return Optional.empty();
                source = reader.read(0);
            } finally {
                reader.dispose();
            }

            int width = Math.min(MAX_WIDTH, source.getWidth());
            int height = Math.max(1, Math.round((float) source.getHeight() * width / source.getWidth()));
            var rgb = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
            var graphics = rgb.createGraphics();
            try {
                graphics.setColor(Color.WHITE);
                graphics.fillRect(0, 0, width, height);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                graphics.drawImage(source, 0, 0, width, height, null);
            } finally {
                graphics.dispose();
            }

            var jpeg = ImageIO.getImageWritersByFormatName("jpeg").next();
            var data = new ByteArrayOutputStream();
            try (var output = ImageIO.createImageOutputStream(data)) {
                jpeg.setOutput(output);
                var options = jpeg.getDefaultWriteParam();
                options.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                options.setCompressionQuality(0.85f);
                jpeg.write(null, new IIOImage(rgb, null, null), options);
            } finally {
                jpeg.dispose();
            }
            return Optional.of(Image.getInstance(data.toByteArray()));
        } catch (Exception e) {
            // Broken, oversized, or unsupported evidence images should not block a report.
            return Optional.empty();
        }
    }
}
