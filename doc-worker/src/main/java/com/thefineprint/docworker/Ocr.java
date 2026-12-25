package com.thefineprint.docworker;

import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

/**
 * Reads page images with the Tesseract command-line program. The image goes in on standard input and the recognised
 * words come back as tab-separated values, so nothing is written to disk.
 */
final class Ocr {

    static final int DPI = 300;

    private static final int WORD_LEVEL = 5;

    private final String executable;
    private final String languages;

    Ocr(String executable, String languages) {
        this.executable = executable;
        this.languages = languages;
    }

    List<Word> read(BufferedImage image, float pointsPerPixel, long timeoutMillis)
            throws IOException, InterruptedException {
        ProcessBuilder builder = new ProcessBuilder(executable, "stdin", "stdout", "-l", languages, "--psm", "3", "tsv");
        builder.redirectError(ProcessBuilder.Redirect.DISCARD);
        builder.environment().put("OMP_THREAD_LIMIT", "1");
        Process process = builder.start();
        Thread feeder = Thread.ofPlatform().daemon().start(() -> {
            try (OutputStream in = process.getOutputStream()) {
                ImageIO.write(image, "png", in);
            } catch (IOException e) {
                process.destroyForcibly(); // the recogniser stopped reading: the page is reported as unread
            }
        });
        Thread watchdog = Thread.ofPlatform().daemon().start(() -> {
            try {
                if (!process.waitFor(timeoutMillis, TimeUnit.MILLISECONDS)) {
                    process.destroyForcibly();
                }
            } catch (InterruptedException e) {
                process.destroyForcibly();
            }
        });
        List<String> rows;
        try (BufferedReader out = new BufferedReader(
                new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8))) {
            rows = out.lines().toList();
        }
        int exit = process.waitFor();
        feeder.join();
        watchdog.join();
        return exit == 0 ? parse(rows, pointsPerPixel) : List.of();
    }

    /** Columns: level page block paragraph line word left top width height confidence text. */
    static List<Word> parse(List<String> rows, float scale) {
        List<Word> words = new ArrayList<>();
        String lastLine = "";
        String lastParagraph = "";
        for (String row : rows) {
            String[] c = row.split("\t", 12);
            if (c.length < 12 || !c[0].equals(String.valueOf(WORD_LEVEL)) || c[11].isBlank()) {
                continue;
            }
            String paragraph = c[2] + "/" + c[3];
            String line = paragraph + "/" + c[4];
            int breakBefore = !paragraph.equals(lastParagraph) ? 2 : !line.equals(lastLine) ? 1 : 0;
            lastParagraph = paragraph;
            lastLine = line;
            float left = Float.parseFloat(c[6]) * scale;
            float top = Float.parseFloat(c[7]) * scale;
            float width = Float.parseFloat(c[8]) * scale;
            float height = Float.parseFloat(c[9]) * scale;
            float confidence = Math.clamp(Float.parseFloat(c[10]) / 100f, 0f, 1f);
            words.add(new Word(c[11].strip(), left, top, left + width, top + height, breakBefore, height, false,
                    confidence));
        }
        return words;
    }
}
