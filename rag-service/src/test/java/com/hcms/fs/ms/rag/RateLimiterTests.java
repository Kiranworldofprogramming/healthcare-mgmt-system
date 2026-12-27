package com.hcms.fs.ms.rag;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

class RateLimiterTests {

    @Test
    void countsEachNameByItself() {
        var limiter = new RateLimiter(1, 10);
        limiter.check("a");
        assertThrows(AppException.class, () -> limiter.check("a"));
        assertDoesNotThrow(() -> limiter.check("b"));
    }

    @Test
    void stopsAtTheDailyLimitAndZeroMeansOff() {
        var limiter = new RateLimiter(10, 1);
        limiter.check("a");
        assertThrows(AppException.class, () -> limiter.check("a"));
        assertThrows(AppException.class, () -> new RateLimiter(10, 0).check("a"));
    }
}
