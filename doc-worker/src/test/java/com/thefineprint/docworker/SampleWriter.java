package com.thefineprint.docworker;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy;
import org.apache.pdfbox.pdmodel.graphics.image.LosslessFactory;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Derives the structural sample PDFs from the printed synthetic policy. Run with {@code :doc-worker:writeSamples}. */
public final class SampleWriter {

    private SampleWriter() {
    }

    public static void main(String[] args) throws IOException {
        Path folder = Path.of(args[0]);
        byte[] policy = Files.readAllBytes(folder.resolve("health-policy.pdf"));
        try (PDDocument source = Loader.loadPDF(policy); PDDocument scan = new PDDocument()) {
            addScannedPage(source, 2, scan);
            addScannedPage(source, 3, scan);
            scan.save(folder.resolve("scanned-policy.pdf").toFile());
        }
        byte[] hindi = Files.readAllBytes(folder.resolve("health-policy-hindi.pdf"));
        try (PDDocument source = Loader.loadPDF(hindi); PDDocument scan = new PDDocument()) {
            addScannedPage(source, 0, scan);
            scan.save(folder.resolve("scanned-hindi.pdf").toFile());
        }
        try (PDDocument source = Loader.loadPDF(policy); PDDocument mixed = new PDDocument()) {
            mixed.importPage(source.getPage(0));
            addScannedPage(source, 1, mixed);
            mixed.save(folder.resolve("mixed-scan.pdf").toFile());
        }
        try (PDDocument blank = new PDDocument()) {
            blank.addPage(new PDPage(PDRectangle.A4));
            blank.save(folder.resolve("blank.pdf").toFile());
        }
        try (PDDocument locked = Loader.loadPDF(policy)) {
            StandardProtectionPolicy protection =
                    new StandardProtectionPolicy("synthetic-owner", "synthetic", new AccessPermission());
            protection.setEncryptionKeyLength(128);
            locked.protect(protection);
            locked.save(folder.resolve("encrypted.pdf").toFile());
        }
        Files.write(folder.resolve("damaged.pdf"), Arrays.copyOf(policy, 600));
    }

    private static void addScannedPage(PDDocument source, int index, PDDocument target) throws IOException {
        BufferedImage image = new PDFRenderer(source).renderImageWithDPI(index, 200, ImageType.GRAY);
        PDPage page = new PDPage(PDRectangle.A4);
        target.addPage(page);
        PDImageXObject picture = LosslessFactory.createFromImage(target, image);
        try (PDPageContentStream content = new PDPageContentStream(target, page)) {
            content.drawImage(picture, 0, 0, PDRectangle.A4.getWidth(), PDRectangle.A4.getHeight());
        }
    }
}
