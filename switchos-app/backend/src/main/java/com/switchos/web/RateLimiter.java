package com.switchos.web;

import com.switchos.common.ApiProblem;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

@Component
public class RateLimiter {

    private final Clock clock;
    private final Map<String, Deque<Instant>> hits = new ConcurrentHashMap<>();

    public RateLimiter(Clock clock) {
        this.clock = clock;
    }

    public void clear() {
        hits.clear();
    }

    public void check(String bucket, String key, int limit, Duration window) {
        Instant now = clock.instant();
        Deque<Instant> q = hits.computeIfAbsent(bucket + ":" + key, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && q.peekFirst().isBefore(now.minus(window))) {
                q.pollFirst();
            }
            if (q.size() >= limit) {
                throw new ApiProblem(HttpStatus.TOO_MANY_REQUESTS, "Too many requests, try again in a few minutes");
            }
            q.addLast(now);
        }
        if (hits.size() > 50_000) {
            hits.entrySet().removeIf(e -> e.getValue().isEmpty() || e.getValue().peekLast().isBefore(now.minus(window)));
        }
    }
}
