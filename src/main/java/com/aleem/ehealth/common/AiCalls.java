package com.aleem.ehealth.common;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.AccessDeniedException;

import java.time.Duration;
import java.util.function.Supplier;

// Hosted AI models sometimes fail for a moment: too many requests in one minute,
// or a busy server. One retry after a short pause fixes most of these. If the second
// try fails too, the patient gets a friendly "try again" message instead of an error page.
public final class AiCalls {

    private static final Logger log = LoggerFactory.getLogger(AiCalls.class);
    private static final Duration PAUSE = Duration.ofSeconds(3);

    private AiCalls() {
    }

    public static <T> T withRetry(String what, Supplier<T> call) {
        try {
            return call.get();
        } catch (RuntimeException first) {
            if (isOurOwnError(first)) {
                throw first;
            }
            log.warn("{} failed ({}), trying once more", what, first.getMessage());
            sleep();
            try {
                return call.get();
            } catch (RuntimeException second) {
                if (isOurOwnError(second)) {
                    throw second;
                }
                log.warn("{} failed again: {}", what, second.getMessage());
                throw new AiUnavailableException(second);
            }
        }
    }

    // Errors our own code throws on purpose (a booked slot, a missing doctor, a forbidden
    // record) are real answers, not hiccups, so they are never retried.
    private static boolean isOurOwnError(RuntimeException e) {
        return e instanceof ConflictException
                || e instanceof NotFoundException
                || e instanceof IllegalArgumentException
                || e instanceof AccessDeniedException;
    }

    private static void sleep() {
        try {
            Thread.sleep(PAUSE);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
