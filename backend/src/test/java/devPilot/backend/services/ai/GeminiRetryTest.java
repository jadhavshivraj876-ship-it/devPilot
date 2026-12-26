package devPilot.backend.services.ai;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import com.google.genai.errors.ClientException;

class GeminiRetryTest {

    @Test
    void retriesRateLimitUsingProviderDelay() {
        List<Long> sleeps = new ArrayList<>();
        GeminiRetry retry = new GeminiRetry(3, 100, 60000, sleeps::add);
        AtomicInteger calls = new AtomicInteger();

        String result = retry.execute("test call", () -> {
            if (calls.getAndIncrement() == 0) {
                throw new ClientException(429, "RESOURCE_EXHAUSTED",
                        "Quota exceeded. Please retry in 12.5s.");
            }
            return "ok";
        });

        assertEquals("ok", result);
        assertEquals(2, calls.get());
        assertEquals(List.of(14000L), sleeps);
    }

    @Test
    void givesUpAfterMaxAttemptsWithFriendlyMessage() {
        List<Long> sleeps = new ArrayList<>();
        GeminiRetry retry = new GeminiRetry(2, 100, 60000, sleeps::add);

        IllegalStateException error = assertThrows(IllegalStateException.class,
                () -> retry.execute("embed chunks", () -> {
                    throw new ClientException(429, "RESOURCE_EXHAUSTED",
                            "Quota exceeded. {\"retryDelay\":\"30s\"}");
                }));

        assertEquals(1, sleeps.size());
        assertEquals(31500L, sleeps.get(0));
        assertTrue(error.getMessage().contains("Gemini free-tier rate limit reached"));
    }

    @Test
    void doesNotRetryMissingModel() {
        List<Long> sleeps = new ArrayList<>();
        GeminiRetry retry = new GeminiRetry(3, 100, 60000, sleeps::add);
        AtomicInteger calls = new AtomicInteger();

        ClientException error = assertThrows(ClientException.class,
                () -> retry.execute("chat", () -> {
                    calls.incrementAndGet();
                    throw new ClientException(404, "NOT_FOUND", "model not found");
                }));

        assertEquals(1, calls.get());
        assertTrue(sleeps.isEmpty());
        assertEquals(404, error.code());
    }
}
