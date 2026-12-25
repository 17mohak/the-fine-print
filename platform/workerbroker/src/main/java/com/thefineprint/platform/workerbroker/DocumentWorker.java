package com.thefineprint.platform.workerbroker;

import com.thefineprint.core.api.document.ExtractedDocument;
import com.thefineprint.core.api.document.ExtractedPage;
import com.thefineprint.core.api.document.PageWord;
import com.thefineprint.core.api.document.TextSource;
import com.thefineprint.platform.workerbroker.WorkerException.Reason;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * The platform's only way to look inside an uploaded file. Bytes go to a sandboxed process; what comes back is checked
 * for shape, order, size and plausible coordinates before anyone else sees it.
 */
public final class DocumentWorker {

    private static final int MAX_EXTRACT_OUTPUT = 96 * 1024 * 1024;
    private static final int MAX_RENDER_OUTPUT = 48 * 1024 * 1024;
    private static final int MAX_WORD_LENGTH = 4000;
    private static final float MAX_COORDINATE = 20_000f;
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'};

    private final WorkerSettings settings;
    private final WorkerProcess process;
    private final ObjectMapper json = JsonMapper.shared();

    public DocumentWorker(WorkerSettings settings) {
        this.settings = settings;
        this.process = new WorkerProcess(settings);
    }

    /** Whether the worker program is installed where the settings say. */
    public boolean installed() {
        return Files.isExecutable(settings.java()) && Files.isDirectory(settings.libraries());
    }

    public boolean readsScans() {
        return settings.ocr().available();
    }

    public ExtractedDocument extract(byte[] pdf, JobHandle handle) throws WorkerException {
        List<String> arguments = new ArrayList<>(List.of("extract",
                "--max-pages", String.valueOf(settings.maxPages()),
                "--max-characters", String.valueOf(settings.maxCharacters())));
        if (settings.ocr().available()) {
            arguments.addAll(List.of(
                    "--tesseract", settings.ocr().executable(),
                    "--ocr-languages", settings.ocr().languages(),
                    "--ocr-max-pages", String.valueOf(settings.ocr().maxPages()),
                    "--ocr-seconds", String.valueOf(settings.ocr().budget().toSeconds())));
        }
        byte[] output = process.run(arguments, pdf, settings.extractTimeout(), MAX_EXTRACT_OUTPUT, handle);
        return parse(new String(output, StandardCharsets.UTF_8));
    }

    /** Page images as PNG, keyed by page number. */
    public SortedMap<Integer, byte[]> render(byte[] pdf, int from, int to, int dpi) throws WorkerException {
        List<String> arguments = List.of("render", "--from", String.valueOf(from), "--to", String.valueOf(to),
                "--dpi", String.valueOf(dpi));
        byte[] output = process.run(arguments, pdf, settings.renderTimeout(), MAX_RENDER_OUTPUT, new JobHandle());
        SortedMap<Integer, byte[]> images = new TreeMap<>();
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(output))) {
            while (in.available() > 0) {
                int page = in.readInt();
                int length = in.readInt();
                if (length < 0 || length > in.available()) {
                    throw new WorkerException(Reason.INTERNAL);
                }
                byte[] content = in.readNBytes(length);
                if (page == 0) {
                    throw new WorkerException(reason(new String(content, StandardCharsets.US_ASCII)));
                }
                if (page < from || page > to || !startsWithPngSignature(content)) {
                    throw new WorkerException(Reason.INTERNAL);
                }
                images.put(page, content);
            }
        } catch (IOException e) {
            throw new WorkerException(Reason.INTERNAL, e);
        }
        if (images.size() != to - from + 1) {
            throw new WorkerException(Reason.INTERNAL);
        }
        return images;
    }

    private static boolean startsWithPngSignature(byte[] content) {
        return content.length > PNG.length && Arrays.equals(content, 0, PNG.length, PNG, 0, PNG.length);
    }

    ExtractedDocument parse(String output) throws WorkerException {
        List<ExtractedPage> pages = new ArrayList<>();
        int expected = -1;
        boolean ended = false;
        try {
            for (String line : output.split("\n")) {
                JsonNode node = json.readTree(line);
                switch (node.path("type").asString("")) {
                    case "error" -> throw new WorkerException(reason(node.path("code").asString("")));
                    case "document" -> expected = node.path("pages").asInt(-1);
                    case "page" -> pages.add(page(node, pages.size() + 1));
                    case "end" -> ended = true;
                    default -> throw new WorkerException(Reason.INTERNAL);
                }
            }
        } catch (JacksonException | IllegalArgumentException e) {
            throw new WorkerException(Reason.INTERNAL, e);
        }
        // A result cut short must never pass as a complete document.
        if (!ended || expected != pages.size() || pages.isEmpty() || expected > settings.maxPages()) {
            throw new WorkerException(Reason.INTERNAL);
        }
        return new ExtractedDocument(pages);
    }

    private static ExtractedPage page(JsonNode node, int expectedNumber) throws WorkerException {
        int number = node.path("number").asInt(-1);
        float width = coordinate(node.path("width"));
        float height = coordinate(node.path("height"));
        if (number != expectedNumber || width <= 0 || height <= 0) {
            throw new WorkerException(Reason.INTERNAL);
        }
        List<PageWord> words = new ArrayList<>();
        for (JsonNode w : node.path("words")) {
            String text = w.path(0).asString("");
            if (w.size() != 9 || text.isEmpty() || text.length() > MAX_WORD_LENGTH) {
                throw new WorkerException(Reason.INTERNAL);
            }
            words.add(new PageWord(text, coordinate(w.path(1)), coordinate(w.path(2)), coordinate(w.path(3)),
                    coordinate(w.path(4)), Math.clamp(w.path(5).asInt(0), 0, 2), coordinate(w.path(6)),
                    w.path(7).asInt(0) == 1, Math.clamp((float) w.path(8).asDouble(0), 0f, 1f)));
        }
        return new ExtractedPage(number, width, height, TextSource.valueOf(node.path("source").asString("")),
                node.path("images").asBoolean(false), words);
    }

    /** Text may legitimately start slightly off the page; impossible values are clamped, not passed on. */
    private static float coordinate(JsonNode node) {
        return Math.clamp((float) node.asDouble(0), -MAX_COORDINATE, MAX_COORDINATE);
    }

    private static Reason reason(String code) {
        return switch (code) {
            case "ENCRYPTED" -> Reason.ENCRYPTED;
            case "EXTRACTION_NOT_PERMITTED" -> Reason.EXTRACTION_NOT_PERMITTED;
            case "MALFORMED" -> Reason.MALFORMED;
            case "NO_PAGES" -> Reason.NO_PAGES;
            case "TOO_MANY_PAGES" -> Reason.TOO_MANY_PAGES;
            case "TOO_MUCH_TEXT" -> Reason.TOO_MUCH_TEXT;
            default -> Reason.INTERNAL;
        };
    }
}
