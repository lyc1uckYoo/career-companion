package com.careercompanion.ai;

import java.io.Closeable;
import java.io.IOException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

public final class AiStreamCancellation {

    private final AtomicBoolean cancelled = new AtomicBoolean();
    private final AtomicReference<Closeable> activeResource =
            new AtomicReference<>();

    public boolean isCancelled() {
        return cancelled.get();
    }

    public void cancel() {
        if (!cancelled.compareAndSet(false, true)) {
            return;
        }
        close(activeResource.getAndSet(null));
    }

    public void attach(Closeable resource) {
        if (!activeResource.compareAndSet(null, resource)) {
            close(resource);
            throw new IllegalStateException(
                    "An AI stream resource is already active"
            );
        }
        if (cancelled.get()
                && activeResource.compareAndSet(resource, null)) {
            close(resource);
        }
    }

    public void detach(Closeable resource) {
        activeResource.compareAndSet(resource, null);
    }

    public void throwIfCancelled() {
        if (cancelled.get()) {
            throw new AiStreamCancelledException();
        }
    }

    private void close(Closeable resource) {
        if (resource == null) {
            return;
        }
        try {
            resource.close();
        }
        catch (IOException ignored) {
            // Cancellation is best effort; the caller already owns termination.
        }
    }
}
