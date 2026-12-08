package com.gizliguc;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;

/** Zaman damgalı kısa geçmiş (Zaman Sıçraması için). Bukkit'e bağımlı değildir, test edilebilir. */
public final class TimedHistory<T> {

    private record Sample<V>(long time, V value) {
    }

    private final Deque<Sample<T>> samples = new ArrayDeque<>();
    private final long keepMillis;

    public TimedHistory(long keepMillis) {
        this.keepMillis = keepMillis;
    }

    public void add(long now, T value) {
        samples.addLast(new Sample<>(now, value));
        while (!samples.isEmpty() && now - samples.peekFirst().time() > keepMillis) {
            samples.removeFirst();
        }
    }

    /** En az ageMillis kadar eski olan en yeni kayıt; yoksa null. */
    public T find(long now, long ageMillis) {
        Iterator<Sample<T>> it = samples.descendingIterator();
        while (it.hasNext()) {
            Sample<T> s = it.next();
            if (now - s.time() >= ageMillis) {
                return s.value();
            }
        }
        return null;
    }

    public int size() {
        return samples.size();
    }

    public void clear() {
        samples.clear();
    }
}
