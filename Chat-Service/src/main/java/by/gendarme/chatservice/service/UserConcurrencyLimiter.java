package by.gendarme.chatservice.service;

import org.springframework.stereotype.Component;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class UserConcurrencyLimiter {

    private final ConcurrentHashMap<UUID, AtomicInteger> counters = new ConcurrentHashMap<>();

    public boolean tryAcquire(UUID userId, int maxConcurrent) {
        if (maxConcurrent <= 0) {
            return true;
        }
        AtomicInteger counter = counters.computeIfAbsent(userId, key -> new AtomicInteger());
        int value = counter.incrementAndGet();
        if (value > maxConcurrent) {
            counter.decrementAndGet();
            return false;
        }
        return true;
    }

    public void release(UUID userId) {
        counters.computeIfPresent(userId, (key, counter) ->
                counter.decrementAndGet() <= 0 ? null : counter);
    }
}
