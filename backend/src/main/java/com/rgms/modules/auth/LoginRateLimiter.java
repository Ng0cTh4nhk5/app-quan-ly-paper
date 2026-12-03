package com.rgms.modules.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * NFR §6: giới hạn 60 request/phút/IP cho endpoint đăng nhập (cửa sổ trượt, lưu trong bộ nhớ —
 * đủ cho triển khai 1 instance theo ADR-001).
 */
@Component
public class LoginRateLimiter {

    private static final long WINDOW_MS = 60_000L;

    private final int maxPerWindow;
    private final Map<String, Deque<Long>> hits = new ConcurrentHashMap<>();

    public LoginRateLimiter(@Value("${app.security.login-rate-limit-per-minute:60}") int maxPerWindow) {
        this.maxPerWindow = maxPerWindow;
    }

    /** @return true nếu request được phép; false nếu IP đã vượt giới hạn trong 60 giây gần nhất. */
    public boolean tryAcquire(String clientKey) {
        long now = System.currentTimeMillis();
        Deque<Long> q = hits.computeIfAbsent(clientKey, k -> new ArrayDeque<>());
        synchronized (q) {
            while (!q.isEmpty() && now - q.peekFirst() >= WINDOW_MS) {
                q.pollFirst();
            }
            if (q.size() >= maxPerWindow) {
                return false;
            }
            q.addLast(now);
        }
        if (hits.size() > 10_000) {
            hits.entrySet().removeIf(e -> {
                synchronized (e.getValue()) {
                    return e.getValue().isEmpty() || now - e.getValue().peekLast() >= WINDOW_MS;
                }
            });
        }
        return true;
    }
}
