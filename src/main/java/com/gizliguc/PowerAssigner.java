package com.gizliguc;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Rastgele ve benzersiz dağıtım: bir değer yalnızca bir anahtara verilir. */
public final class PowerAssigner {

    private PowerAssigner() {
    }

    public static <K, V> Map<K, V> assign(List<K> keys, List<V> values, Random rng) {
        if (keys.size() > values.size()) {
            throw new IllegalArgumentException("Oyuncu sayısı güç sayısından fazla: " + keys.size() + " > " + values.size());
        }
        List<K> k = new ArrayList<>(keys);
        List<V> v = new ArrayList<>(values);
        Collections.shuffle(k, rng);
        Collections.shuffle(v, rng);
        Map<K, V> out = new LinkedHashMap<>();
        for (int i = 0; i < k.size(); i++) {
            out.put(k.get(i), v.get(i));
        }
        return out;
    }
}
