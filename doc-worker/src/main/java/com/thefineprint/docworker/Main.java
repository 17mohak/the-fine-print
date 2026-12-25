package com.thefineprint.docworker;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDResources;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.AccessPermission;
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException;
import org.apache.pdfbox.rendering.ImageType;
import org.apache.pdfbox.rendering.PDFRenderer;

/** Entry point. Reads one PDF from standard input, writes one result to standard output, and exits. */
public final class Main {

    /** Output frame that carries an error code instead of a page image. */
    private static final int ERROR_FRAME = 0;

    private static final int MAX_IMAGE_SIDE = 2400;

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        PrintStream result = System.out;
        System.setOut(System.err); // nothing a library prints can corrupt the result stream
        ImageIO.setUseCache(false); // never spill page images to disk
        int exit = run(args, System.in.readAllBytes(), result);
        result.flush();
        System.exit(exit);
    }

    static int run(String[] args, byte[] pdf, java.io.OutputStream out) throws IOException {
        String command = args.length == 0 ? "" : args[0];
        try {
            Map<String, String> options = options(args);
            switch (command) {
                case "extract" -> extract(pdf, options, new PrintStream(out, false, StandardCharsets.UTF_8));
                case "render" -> render(pdf, options, new DataOutputStream(out));
                default -> throw new WorkerFailure(WorkerFailure.Code.BAD_REQUEST);
            }
            return 0;
        } catch (WorkerFailure e) {
            if (command.equals("render")) {
                byte[] code = e.code().name().getBytes(StandardCharsets.US_ASCII);
                frame(new DataOutputStream(out), ERROR_FRAME, code);
            } else {
                out.write((JsonLine.error(e.code()) + "\n").getBytes(StandardCharsets.UTF_8));
            }
            return 2;
        }
    }

    private static void extract(byte[] pdf, Map<String, String> options, PrintStream out)
            throws IOException, WorkerFailure {
        int maxPages = integer(options, "max-pages", 200);
        int ocrPagesLeft = options.containsKey("tesseract") ? integer(options, "ocr-max-pages", 20) : 0;
        long ocrDeadline = System.nanoTime() + integer(options, "ocr-seconds", 90) * 1_000_000_000L;
        try (PDDocument document = open(pdf)) {
            int pages = document.getNumberOfPages();
            if (pages > maxPages) {
                throw new WorkerFailure(WorkerFailure.Code.TOO_MANY_PAGES);
            }
            out.print(JsonLine.document(pages) + "\n");
            PageTextReader reader = new PageTextReader(integer(options, "max-characters", 2_000_000));
            PDFRenderer renderer = new PDFRenderer(document);
            for (int number = 1; number <= pages; number++) {
                PDPage page = document.getPage(number - 1);
                boolean images = hasImages(page.getResources(), 0);
                List<Word> words = readTextLayer(reader, document, number);
                String source = words.isEmpty() ? "NONE" : "TEXT_LAYER";
                long remaining = (ocrDeadline - System.nanoTime()) / 1_000_000;
                if (words.isEmpty() && images && ocrPagesLeft > 0 && remaining > 1000) {
                    ocrPagesLeft--;
                    words = recognise(renderer, page, number, options, remaining);
                    source = words.isEmpty() ? "NONE" : "OCR";
                }
                out.print(JsonLine.page(number, width(page), height(page), source, images, words) + "\n");
            }
            out.print(JsonLine.end() + "\n");
            out.flush();
        }
    }

    /** One unreadable page does not lose the rest: it is reported as a page with no text. */
    private static List<Word> readTextLayer(PageTextReader reader, PDDocument document, int number)
            throws WorkerFailure {
        try {
            return reader.read(document, number);
        } catch (IOException | RuntimeException e) {
            return List.of();
        }
    }

    private static List<Word> recognise(PDFRenderer renderer, PDPage page, int number, Map<String, String> options,
            long timeoutMillis) throws IOException {
        try {
            float dpi = clampedDpi(page, Ocr.DPI, 5000);
            BufferedImage image = renderer.renderImageWithDPI(number - 1, dpi, ImageType.GRAY);
            return new Ocr(options.get("tesseract"), options.getOrDefault("ocr-languages", "eng"))
                    .read(image, 72f / dpi, timeoutMillis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return List.of();
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private static void render(byte[] pdf, Map<String, String> options, DataOutputStream out)
            throws IOException, WorkerFailure {
        int from = integer(options, "from", 1);
        int to = integer(options, "to", from);
        try (PDDocument document = open(pdf)) {
            if (from < 1 || to < from || to > document.getNumberOfPages()) {
                throw new WorkerFailure(WorkerFailure.Code.BAD_REQUEST);
            }
            PDFRenderer renderer = new PDFRenderer(document);
            renderer.setSubsamplingAllowed(true);
            for (int number = from; number <= to; number++) {
                PDPage page = document.getPage(number - 1);
                float dpi = clampedDpi(page, integer(options, "dpi", 110), MAX_IMAGE_SIDE);
                ByteArrayOutputStream png = new ByteArrayOutputStream();
                try {
                    ImageIO.write(renderer.renderImageWithDPI(number - 1, dpi, ImageType.RGB), "png", png);
                } catch (IOException | RuntimeException e) {
                    throw new WorkerFailure(WorkerFailure.Code.MALFORMED);
                }
                frame(out, number, png.toByteArray());
            }
            out.flush();
        }
    }

    private static void frame(DataOutputStream out, int number, byte[] content) throws IOException {
        out.writeInt(number);
        out.writeInt(content.length);
        out.write(content);
    }

    private static PDDocument open(byte[] pdf) throws WorkerFailure {
        PDDocument document;
        try {
            document = Loader.loadPDF(pdf);
        } catch (InvalidPasswordException e) {
            throw new WorkerFailure(WorkerFailure.Code.ENCRYPTED);
        } catch (IOException | RuntimeException e) {
            throw new WorkerFailure(WorkerFailure.Code.MALFORMED);
        } catch (NoClassDefFoundError e) { // certificate encryption needs a library that is deliberately not included
            throw new WorkerFailure(WorkerFailure.Code.ENCRYPTED);
        }
        // Opening needed no password. Reading aloud and searching for the reader's own use is an accessibility use.
        AccessPermission permission = document.getCurrentAccessPermission();
        if (!permission.canExtractContent() && !permission.canExtractForAccessibility()) {
            closeQuietly(document);
            throw new WorkerFailure(WorkerFailure.Code.EXTRACTION_NOT_PERMITTED);
        }
        int pages;
        try {
            pages = document.getNumberOfPages();
        } catch (RuntimeException e) {
            closeQuietly(document);
            throw new WorkerFailure(WorkerFailure.Code.MALFORMED);
        }
        if (pages < 1) {
            closeQuietly(document);
            throw new WorkerFailure(WorkerFailure.Code.NO_PAGES);
        }
        return document;
    }

    private static void closeQuietly(PDDocument document) {
        try {
            document.close();
        } catch (IOException e) {
            // The process is about to exit; there is nothing to release.
        }
    }

    /** Whether the page draws raster images, directly or through nested forms. Decides "blank" versus "scanned". */
    private static boolean hasImages(PDResources resources, int depth) {
        if (resources == null || depth > 4) {
            return false;
        }
        for (COSName name : resources.getXObjectNames()) {
            try {
                if (resources.isImageXObject(name)) {
                    return true;
                }
                if (resources.getXObject(name) instanceof org.apache.pdfbox.pdmodel.graphics.form.PDFormXObject form
                        && hasImages(form.getResources(), depth + 1)) {
                    return true;
                }
            } catch (IOException | RuntimeException e) {
                return true; // unreadable content: treat as something the reader could not see
            }
        }
        return false;
    }

    private static float clampedDpi(PDPage page, float wanted, int maxSide) {
        float longest = Math.max(width(page), height(page));
        return Math.max(1f, Math.min(wanted, maxSide * 72f / Math.max(longest, 1f)));
    }

    private static float width(PDPage page) {
        PDRectangle box = page.getCropBox();
        return page.getRotation() % 180 == 0 ? box.getWidth() : box.getHeight();
    }

    private static float height(PDPage page) {
        PDRectangle box = page.getCropBox();
        return page.getRotation() % 180 == 0 ? box.getHeight() : box.getWidth();
    }

    /** Options are {@code --name value} pairs built by the platform; none of them comes from the user. */
    private static Map<String, String> options(String[] args) throws WorkerFailure {
        Map<String, String> options = new HashMap<>();
        for (int i = 1; i < args.length; i += 2) {
            if (!args[i].startsWith("--") || i + 1 >= args.length) {
                throw new WorkerFailure(WorkerFailure.Code.BAD_REQUEST);
            }
            options.put(args[i].substring(2), args[i + 1]);
        }
        return options;
    }

    private static int integer(Map<String, String> options, String name, int fallback) throws WorkerFailure {
        try {
            return options.containsKey(name) ? Integer.parseInt(options.get(name)) : fallback;
        } catch (NumberFormatException e) {
            throw new WorkerFailure(WorkerFailure.Code.BAD_REQUEST);
        }
    }
}
