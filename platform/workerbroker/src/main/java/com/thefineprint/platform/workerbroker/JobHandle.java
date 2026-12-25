package com.thefineprint.platform.workerbroker;

/** Lets the owner of a job stop it. Cancelling before the worker starts prevents the start. */
public final class JobHandle {

    private Process process;
    private boolean cancelled;

    public synchronized void cancel() {
        cancelled = true;
        if (process != null) {
            WorkerProcess.kill(process);
        }
    }

    public synchronized boolean cancelled() {
        return cancelled;
    }

    synchronized void attach(Process started) {
        process = started;
        if (cancelled) {
            WorkerProcess.kill(started);
        }
    }
}
