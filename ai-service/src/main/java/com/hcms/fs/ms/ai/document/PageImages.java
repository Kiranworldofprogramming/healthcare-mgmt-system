package com.hcms.fs.ms.ai.document;

import com.drew.imaging.ImageMetadataReader;
import com.drew.imaging.ImageProcessingException;
import com.drew.metadata.MetadataException;
import com.drew.metadata.exif.ExifIFD0Directory;
import com.hcms.fs.ms.ai.AppException;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.rendering.PDFRenderer;

/**
 * Turns an upload into JPEG pages for the AI. It goes by the content, not by the file's name. Every picture
 * is drawn again, which shrinks it and removes hidden data such as the place where a photo was taken.
 */
final class PageImages {

    private static final int MAX_PAGES = 6;
    private static final int MAX_SIDE = 1800;
    private static final long MAX_PIXELS = 60_000_000;
    private static final Set<String> PICTURE_FORMATS = Set.of("JPEG", "PNG");

    private PageImages() {
    }

    /** Returns each page as a JPEG in Base64. */
    static List<String> from(byte[] file) {
        try {
            return startsWithPdf(file) ? pdfPages(file) : List.of(toJpeg(upright(picture(file), file)));
        } catch (IOException | RuntimeException e) {
            if (e instanceof AppException problem) {
                throw problem;
            }
            throw new AppException(400, startsWithPdf(file)
                    ? "This PDF could not be opened. If it has a password, upload a photo of it instead."
                    : "Upload a PDF, or a JPG or PNG picture.");
        }
    }

    private static boolean startsWithPdf(byte[] file) {
        return file.length > 4 && file[0] == '%' && file[1] == 'P' && file[2] == 'D' && file[3] == 'F';
    }

    private static List<String> pdfPages(byte[] file) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(file)) {
            int count = pdf.getNumberOfPages();
            if (count == 0) {
                throw new IOException("No pages");
            }
            if (count > MAX_PAGES) {
                throw new AppException(400,
                        "This PDF has " + count + " pages. Upload " + MAX_PAGES + " or fewer at a time.");
            }
            PDFRenderer renderer = new PDFRenderer(pdf);
            List<String> pages = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                PDRectangle size = pdf.getPage(i).getCropBox();
                float scale = MAX_SIDE / Math.max(1, Math.max(size.getWidth(), size.getHeight()));
                pages.add(toJpeg(renderer.renderImage(i, Math.min(scale, 4))));
            }
            return pages;
        }
    }

    private static BufferedImage picture(byte[] file) throws IOException {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(file))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
            if (!readers.hasNext()) {
                throw new IOException("Not a picture");
            }
            ImageReader reader = readers.next();
            try {
                if (!PICTURE_FORMATS.contains(reader.getFormatName().toUpperCase())) {
                    throw new IOException("Not an accepted kind of picture");
                }
                reader.setInput(input, true, true);
                // Checked before the picture is unpacked, because a small file can hold a huge one.
                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAX_PIXELS) {
                    throw new AppException(400, "This picture is too large. Upload a smaller one.");
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Phones save photos sideways, with a note on how to turn them. */
    private static BufferedImage upright(BufferedImage image, byte[] file) {
        int quarterTurns = switch (orientation(file)) {
            case 6 -> 1;
            case 3 -> 2;
            case 8 -> 3;
            default -> 0;
        };
        if (quarterTurns == 0) {
            return image;
        }
        int width = image.getWidth();
        int height = image.getHeight();
        boolean swap = quarterTurns % 2 == 1;
        BufferedImage turned = blank(swap ? height : width, swap ? width : height);
        AffineTransform turn = new AffineTransform();
        turn.translate(turned.getWidth() / 2.0, turned.getHeight() / 2.0);
        turn.quadrantRotate(quarterTurns);
        turn.translate(-width / 2.0, -height / 2.0);
        Graphics2D g = turned.createGraphics();
        g.drawImage(image, turn, null);
        g.dispose();
        return turned;
    }

    private static int orientation(byte[] file) {
        try {
            var exif = ImageMetadataReader.readMetadata(new ByteArrayInputStream(file))
                    .getFirstDirectoryOfType(ExifIFD0Directory.class);
            return exif != null && exif.containsTag(ExifIFD0Directory.TAG_ORIENTATION)
                    ? exif.getInt(ExifIFD0Directory.TAG_ORIENTATION)
                    : 1;
        } catch (ImageProcessingException | MetadataException | IOException e) {
            return 1;
        }
    }

    private static String toJpeg(BufferedImage image) throws IOException {
        // Halving first keeps small print readable when a large photo is shrunk a lot.
        BufferedImage current = image;
        double scale = Math.min(1.0, (double) MAX_SIDE / Math.max(image.getWidth(), image.getHeight()));
        while (scale < 0.5) {
            current = draw(current, 0.5);
            scale *= 2;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(draw(current, scale), "jpg", out);
        return Base64.getEncoder().encodeToString(out.toByteArray());
    }

    private static BufferedImage draw(BufferedImage image, double scale) {
        BufferedImage result = blank(
                Math.max(1, (int) Math.round(image.getWidth() * scale)),
                Math.max(1, (int) Math.round(image.getHeight() * scale)));
        Graphics2D g = result.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.drawImage(image, 0, 0, result.getWidth(), result.getHeight(), null);
        g.dispose();
        return result;
    }

    private static BufferedImage blank(int width, int height) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, width, height);
        g.dispose();
        return image;
    }
}
