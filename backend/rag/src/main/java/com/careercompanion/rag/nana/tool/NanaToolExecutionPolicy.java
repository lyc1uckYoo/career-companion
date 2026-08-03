package com.careercompanion.rag.nana.tool;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.sql.SQLTransientException;
import java.util.concurrent.TimeoutException;

public record NanaToolExecutionPolicy(
        Access access,
        int maxAttempts
) {

    public NanaToolExecutionPolicy {
        access = access == null ? Access.READ_ONLY : access;
        maxAttempts = Math.max(1, Math.min(maxAttempts, 3));
    }

    public static NanaToolExecutionPolicy readOnly() {
        return new NanaToolExecutionPolicy(Access.READ_ONLY, 1);
    }

    public static NanaToolExecutionPolicy retryableReadOnly(
            int maxAttempts
    ) {
        return new NanaToolExecutionPolicy(
                Access.READ_ONLY,
                maxAttempts
        );
    }

    public static NanaToolExecutionPolicy mutating() {
        return new NanaToolExecutionPolicy(Access.MUTATING, 1);
    }

    public boolean canRetry(Throwable failure) {
        if (access != Access.READ_ONLY || maxAttempts <= 1) {
            return false;
        }
        Throwable current = failure;
        while (current != null) {
            if (current instanceof NanaToolRetryableException
                    || current instanceof SQLTransientException
                    || current instanceof SocketTimeoutException
                    || current instanceof ConnectException
                    || current instanceof TimeoutException) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }

    public enum Access {
        READ_ONLY,
        MUTATING
    }
}
