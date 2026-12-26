package devPilot.backend.services.ai;

import java.util.Locale;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import com.google.genai.errors.ApiException;

import lombok.extern.slf4j.Slf4j;

/**
 * Retries Gemini calls that fail because of free-tier rate limits/quota (429)
 * or temporary server errors, honoring Google's suggested retry delay when present.
 */
@Component
@Slf4j
public class GeminiRetry {

    @FunctionalInterface
    interface Sleeper {
        void sleep(long millis) throws InterruptedException;
    }

    private static final Pattern RETRY_IN = Pattern.compile("Please retry in ([0-9]+(?:\\.[0-9]+)?)s");
    private static final Pattern RETRY_DELAY = Pattern.compile("\"retryDelay\"\\s*:\\s*\"([0-9]+(?:\\.[0-9]+)?)s\"");

    private final int maxAttempts;
    private final long baseDelayMs;
    private final long maxDelayMs;
    private final Sleeper sleeper;

    @Autowired
    public GeminiRetry(
            @Value("${app.gemini.retry.max-attempts:6}") int maxAttempts,
            @Value("${app.gemini.retry.base-delay-ms:2000}") long baseDelayMs,
            @Value("${app.gemini.retry.max-delay-ms:75000}") long maxDelayMs) {
        this(maxAttempts, baseDelayMs, maxDelayMs, Thread::sleep);
    }

    GeminiRetry(int maxAttempts, long baseDelayMs, long maxDelayMs, Sleeper sleeper) {
        this.maxAttempts = Math.max(1, maxAttempts);
        this.baseDelayMs = Math.max(0, baseDelayMs);
        this.maxDelayMs = Math.max(1, maxDelayMs);
        this.sleeper = sleeper;
    }

    public <T> T execute(String operation, Supplier<T> action) {
        return execute(operation, maxAttempts, action);
    }

    public <T> T execute(String operation, int attempts, Supplier<T> action) {
        int limit = Math.max(1, Math.min(attempts, maxAttempts));
        for (int attempt = 1; ; attempt++) {
            try {
                return action.get();
            } catch (RuntimeException ex) {
                boolean retryable = isRetryable(ex);
                if (!retryable || attempt >= limit) {
                    if (retryable) {
                        throw new IllegalStateException(
                                operation + " failed after " + attempt + " attempt(s). " + userMessage(ex), ex);
                    }
                    throw ex;
                }

                long delay = nextDelayMs(ex, attempt);
                log.warn("Gemini {} failed (attempt {}/{}): {}. Retrying in {} ms",
                        operation, attempt, limit, stripTrailingPeriod(summarize(ex)), delay);
                sleep(delay, ex);
            }
        }
    }

    static boolean isRetryable(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof ApiException api) {
                int code = api.code();
                if (code == 429 || (code >= 500 && code <= 599)) {
                    return true;
                }
            }
            String message = current.getMessage();
            if (message == null) {
                continue;
            }
            String lower = message.toLowerCase(Locale.ROOT);
            if (lower.contains("429")
                    || lower.contains("resource_exhausted")
                    || lower.contains("quota exceeded")
                    || lower.contains("rate limit")
                    || lower.contains("overloaded")
                    || lower.contains("service unavailable")) {
                return true;
            }
        }
        return false;
    }

    static String userMessage(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            if (current instanceof ApiException api) {
                int code = api.code();
                if (code == 429 || isQuotaMessage(current.getMessage())) {
                    return "Gemini free-tier rate limit reached. Please wait about a minute and try again.";
                }
                if (code == 401 || code == 403) {
                    return "Gemini rejected the API key. Check GEMINI_API_KEY in .env.";
                }
                if (code == 404) {
                    return "The configured Gemini model is not available for this API key. Check the model name in application.properties.";
                }
                if (code >= 500) {
                    return "Gemini is temporarily unavailable. Please try again in a moment.";
                }
            }
            if (isQuotaMessage(current.getMessage())) {
                return "Gemini free-tier rate limit reached. Please wait about a minute and try again.";
            }
        }

        String message = error == null ? null : error.getMessage();
        if (message == null || message.isBlank()) {
            return "AI request failed. Please try again.";
        }
        return message.length() > 300 ? message.substring(0, 300) + "..." : message;
    }

    long nextDelayMs(Throwable error, int attempt) {
        Long providerDelay = extractProviderDelayMs(error);
        if (providerDelay != null) {
            return Math.min(maxDelayMs, providerDelay + 1500L);
        }
        long exponent = Math.min(attempt - 1, 10);
        long delay = baseDelayMs * (1L << exponent);
        return Math.min(maxDelayMs, delay);
    }

    private static Long extractProviderDelayMs(Throwable error) {
        for (Throwable current = error; current != null; current = current.getCause()) {
            String message = current.getMessage();
            if (message == null || message.isBlank()) {
                continue;
            }
            Matcher matcher = RETRY_IN.matcher(message);
            if (matcher.find()) {
                return secondsToMillis(matcher.group(1));
            }
            matcher = RETRY_DELAY.matcher(message);
            if (matcher.find()) {
                return secondsToMillis(matcher.group(1));
            }
        }
        return null;
    }

    private static long secondsToMillis(String seconds) {
        return Math.round(Double.parseDouble(seconds) * 1000.0);
    }

    private static boolean isQuotaMessage(String message) {
        if (message == null) {
            return false;
        }
        String lower = message.toLowerCase(Locale.ROOT);
        return lower.contains("quota exceeded")
                || lower.contains("rate limit")
                || lower.contains("resource_exhausted");
    }

    private static String summarize(Throwable error) {
        String message = userMessage(error);
        return message.length() > 180 ? message.substring(0, 180) + "..." : message;
    }

    private static String stripTrailingPeriod(String message) {
        return message.endsWith(".") ? message.substring(0, message.length() - 1) : message;
    }

    private void sleep(long delayMs, Throwable cause) {
        if (delayMs <= 0) {
            return;
        }
        try {
            sleeper.sleep(delayMs);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry Gemini request", interrupted);
        }
    }
}
