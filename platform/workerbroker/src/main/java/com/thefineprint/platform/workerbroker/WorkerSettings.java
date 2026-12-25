package com.thefineprint.platform.workerbroker;

import java.nio.file.Path;
import java.time.Duration;

/**
 * Limits and locations for worker processes.
 *
 * @param libraries folder with the worker's JAR files
 * @param java Java executable used to start it
 * @param concurrency how many workers may run at once
 * @param queueWait how long a job may wait for a free slot before it is refused
 */
public record WorkerSettings(Path libraries, Path java, int maxHeapMegabytes, int concurrency, Duration queueWait,
        Duration extractTimeout, Duration renderTimeout, int maxPages, int maxCharacters, Ocr ocr) {

    /**
     * Optional text recognition for scanned pages.
     *
     * @param executable path of the Tesseract program, or empty when OCR is not available
     * @param languages Tesseract language codes, for example {@code eng+hin}
     */
    public record Ocr(String executable, String languages, int maxPages, Duration budget) {

        public boolean available() {
            return !executable.isBlank();
        }
    }

    /** The Java runtime this program itself is running on. */
    public static Path currentJava() {
        boolean windows = System.getProperty("os.name", "").startsWith("Windows");
        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java");
    }
}
