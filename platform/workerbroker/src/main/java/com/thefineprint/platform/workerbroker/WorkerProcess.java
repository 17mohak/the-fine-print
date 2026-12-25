package com.thefineprint.platform.workerbroker;

import com.thefineprint.platform.workerbroker.WorkerException.Reason;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/** Runs one worker process per job: bounded memory, time, output and concurrency; empty environment. */
final class WorkerProcess {

    private final WorkerSettings settings;
    private final Semaphore slots;

    WorkerProcess(WorkerSettings settings) {
        this.settings = settings;
        this.slots = new Semaphore(settings.concurrency(), true);
    }

    byte[] run(List<String> arguments, byte[] input, Duration timeout, int maxOutput, JobHandle handle)
            throws WorkerException {
        try {
            if (!slots.tryAcquire(settings.queueWait().toMillis(), TimeUnit.MILLISECONDS)) {
                throw new WorkerException(Reason.BUSY);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WorkerException(Reason.CANCELLED, e);
        }
        try {
            return runNow(arguments, input, timeout, maxOutput, handle);
        } finally {
            slots.release();
        }
    }

    private byte[] runNow(List<String> arguments, byte[] input, Duration timeout, int maxOutput, JobHandle handle)
            throws WorkerException {
        if (handle.cancelled()) {
            throw new WorkerException(Reason.CANCELLED);
        }
        Process process;
        try {
            process = start(arguments);
        } catch (IOException e) {
            throw new WorkerException(Reason.INTERNAL, e);
        }
        handle.attach(process);
        AtomicBoolean timedOut = new AtomicBoolean();
        Thread feeder = Thread.ofVirtual().start(() -> feed(process, input));
        Thread watchdog = Thread.ofVirtual().start(() -> {
            try {
                if (!process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                    timedOut.set(true);
                    kill(process);
                }
            } catch (InterruptedException e) {
                kill(process);
            }
        });
        try (InputStream out = process.getInputStream()) {
            byte[] result = out.readNBytes(maxOutput + 1);
            if (result.length > maxOutput) {
                throw new WorkerException(Reason.RESOURCE_LIMIT);
            }
            int exit = process.waitFor();
            feeder.join();
            watchdog.join();
            if (handle.cancelled()) {
                throw new WorkerException(Reason.CANCELLED);
            }
            // 0 = done, 2 = a reason is in the output. Anything else is a kill, a crash or exhausted memory.
            if (timedOut.get() || exit != 0 && exit != 2) {
                throw new WorkerException(exit == 1 && !timedOut.get() ? Reason.INTERNAL : Reason.RESOURCE_LIMIT);
            }
            return result;
        } catch (IOException e) {
            throw new WorkerException(handle.cancelled() ? Reason.CANCELLED : Reason.INTERNAL, e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WorkerException(Reason.CANCELLED, e);
        } finally {
            kill(process);
        }
    }

    private Process start(List<String> arguments) throws IOException {
        List<String> command = new ArrayList<>(List.of(
                settings.java().toString(),
                "-Xmx" + settings.maxHeapMegabytes() + "m",
                "-XX:+UseSerialGC",
                "-XX:TieredStopAtLevel=1", // short-lived process: start quickly
                "-XX:+ExitOnOutOfMemoryError",
                "-XX:-CreateCoredumpOnCrash",
                "-XX:+DisableAttachMechanism",
                "-Djava.awt.headless=true",
                "-Dstdout.encoding=UTF-8",
                "-cp", settings.libraries().toAbsolutePath() + File.separator + "*",
                "com.thefineprint.docworker.Main"));
        command.addAll(arguments);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectError(ProcessBuilder.Redirect.DISCARD); // library messages may quote the document
        Map<String, String> environment = builder.environment();
        String systemRoot = environment.get("SystemRoot");
        String temporary = environment.get("TEMP");
        environment.clear(); // the worker must not see configuration or credentials
        if (systemRoot != null) { // Windows cannot start Java without these two
            environment.put("SystemRoot", systemRoot);
            environment.put("TEMP", temporary == null ? "" : temporary);
        }
        return builder.start();
    }

    private static void feed(Process process, byte[] input) {
        try (OutputStream in = process.getOutputStream()) {
            in.write(input);
        } catch (IOException e) {
            // The worker ended early. Its exit code or its output says why.
        }
    }

    static void kill(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }
}
