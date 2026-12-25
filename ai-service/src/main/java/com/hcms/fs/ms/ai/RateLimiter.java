package com.hcms.fs.ms.ai;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;

/** Every AI request costs money, so one account cannot run up the bill. */
public class RateLimiter {

    private final int perMinute;
    private final int perDay;
    private final Map<String, Deque<Instant>> requests = new HashMap<>();

    public RateLimiter(int perMinute, int perDay) {
        this.perMinute = perMinute;
        this.perDay = perDay;
    }

    public synchronized void check(String username) {
        Instant now = Instant.now();
        Deque<Instant> times = requests.computeIfAbsent(username, name -> new ArrayDeque<>());
        while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(Duration.ofDays(1)))) {
            times.removeFirst();
        }
        if (times.size() >= perDay) {
            throw new AppException(
                    429, "You have reached today's limit for the assistant. Try again tomorrow.");
        }
        Instant minuteAgo = now.minus(Duration.ofMinutes(1));
        if (times.stream().filter(time -> time.isAfter(minuteAgo)).count() >= perMinute) {
            throw new AppException(
                    429, "That is a lot of requests at once. Wait a minute, then try again.");
        }
        times.addLast(now);
    }
}
