package com.gizliguc;

import java.util.HashMap;
import java.util.Map;

/** Bekleme süreleri. Zaman dışarıdan verilir, böylece test edilebilir. */
public final class Cooldowns {

    private final Map<String, Long> until = new HashMap<>();

    public void set(String key, long now, long millis) {
        until.put(key, now + millis);
    }

    public long left(String key, long now) {
        Long t = until.get(key);
        return t == null ? 0 : Math.max(0, t - now);
    }

    /** Kalan süresi olan beklemeler (ms) - kayıt için. */
    public Map<String, Long> snapshot(long now) {
        Map<String, Long> out = new HashMap<>();
        for (Map.Entry<String, Long> e : until.entrySet()) {
            long left = e.getValue() - now;
            if (left > 0) {
                out.put(e.getKey(), left);
            }
        }
        return out;
    }

    public void restore(String key, long remainingMillis, long now) {
        if (remainingMillis > 0) {
            until.put(key, now + remainingMillis);
        }
    }

    public void clear() {
        until.clear();
    }
}
