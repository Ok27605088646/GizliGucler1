package com.gizliguc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Bukkit'e bağlı olmayan mantığın testleri. JUnit gerektirmez:
 * java -cp out com.gizliguc.LogicCheck
 */
public final class LogicCheck {

    private static int passed = 0;
    /** SafeSpot.RADIUS ile aynı (SafeSpot Bukkit gerektirdiği için burada kopyalanmıştır). */
    private static final double SafeSpot_RADIUS = 110;

    private static void check(boolean cond, String name) {
        if (!cond) {
            throw new AssertionError("BAŞARISIZ: " + name);
        }
        passed++;
        System.out.println("  ok  " + name);
    }

    public static void main(String[] args) {
        System.out.println("PowerAssigner");
        List<String> powers = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            powers.add("G" + i);
        }
        boolean allUnique = true;
        boolean allCovered = true;
        boolean varied = false;
        Map<String, String> first = null;
        for (int seed = 0; seed < 500; seed++) {
            List<String> players = new ArrayList<>();
            for (int i = 1; i <= 12; i++) {
                players.add("P" + i);
            }
            Map<String, String> r = PowerAssigner.assign(players, powers, new Random(seed));
            if (new HashSet<>(r.values()).size() != 12) {
                allUnique = false;
            }
            if (r.size() != 12 || !r.keySet().containsAll(players)) {
                allCovered = false;
            }
            if (first == null) {
                first = r;
            } else if (!first.equals(r)) {
                varied = true;
            }
        }
        check(allUnique, "12 oyuncu: her güç yalnızca bir oyuncuya verilir (500 deneme)");
        check(allCovered, "12 oyuncu: herkes bir güç alır");
        check(varied, "dağıtım rastgele (farklı sonuçlar çıkıyor)");

        List<String> few = List.of("A", "B", "C");
        Map<String, String> r3 = PowerAssigner.assign(few, powers, new Random(1));
        check(r3.size() == 3 && new HashSet<>(r3.values()).size() == 3, "3 oyuncu: 3 farklı güç");

        List<String> tooMany = new ArrayList<>();
        for (int i = 1; i <= 13; i++) {
            tooMany.add("P" + i);
        }
        boolean threw = false;
        try {
            PowerAssigner.assign(tooMany, powers, new Random());
        } catch (IllegalArgumentException ex) {
            threw = true;
        }
        check(threw, "13 oyuncu: dağıtım reddedilir");

        // Her güç her oyuncuya gelebilir mi (adil dağılım)?
        Map<String, Set<String>> seen = new java.util.HashMap<>();
        for (int seed = 0; seed < 3000; seed++) {
            Map<String, String> r = PowerAssigner.assign(List.of("X", "Y", "Z"), powers, new Random(seed));
            r.forEach((k, v) -> seen.computeIfAbsent(k, kk -> new HashSet<>()).add(v));
        }
        check(seen.get("X").size() == 12 && seen.get("Y").size() == 12 && seen.get("Z").size() == 12,
                "her oyuncu 12 gücün hepsini alabilir (adil dağılım)");

        System.out.println("TimedHistory (Zaman Sıçraması)");
        TimedHistory<Integer> h = new TimedHistory<>(8000);
        for (int i = 0; i <= 40; i++) {      // 0,25 sn aralıkla 10 sn
            h.add(i * 250L, i);
        }
        Integer back5 = h.find(10_000L, 5000L);
        check(back5 != null && back5 == 20, "10. saniyede tam 5 sn önceki örnek (t=5000) bulunur");
        long age = 10_000L - back5 * 250L;
        check(age >= 5000 && age < 5250, "bulunan örneğin yaşı 5,00-5,25 sn arası (" + age + " ms)");

        TimedHistory<Integer> young = new TimedHistory<>(8000);
        for (int i = 0; i <= 12; i++) {      // sadece 3 sn geçmiş
            young.add(i * 250L, i);
        }
        check(young.find(3000L, 5000L) == null, "geçmiş 5 sn'den kısaysa sıçrama yapılmaz (null)");

        TimedHistory<Integer> pruned = new TimedHistory<>(8000);
        for (int i = 0; i <= 200; i++) {
            pruned.add(i * 250L, i);
        }
        check(pruned.size() <= 34, "eski kayıtlar silinir, bellek şişmez (size=" + pruned.size() + ")");
        pruned.clear();
        check(pruned.find(60_000L, 5000L) == null, "ölünce geçmiş temizlenir");

        System.out.println("Cooldowns");
        Cooldowns cd = new Cooldowns();
        cd.set("a:0", 1000L, 8000L);
        check(cd.left("a:0", 1000L) == 8000L, "bekleme başlangıcı 8 sn");
        check(cd.left("a:0", 5000L) == 4000L, "4 sn sonra 4 sn kalır");
        check(cd.left("a:0", 9000L) == 0L, "süre bitince 0");
        check(cd.left("a:1", 1000L) == 0L, "yetenekler birbirinden bağımsız");
        cd.set("b:0", 0L, 1000L);
        cd.clear();
        check(cd.left("b:0", 0L) == 0L, "clear tüm beklemeleri siler");

        System.out.println("CircleMath (daire ışınlaması geometrisi)");
        Random rr = new Random(7);
        boolean eq = true;
        boolean far = true;
        boolean sepOk = true;
        for (int n = 1; n <= 12; n++) {
            for (int t = 0; t < 50; t++) {
                double start = rr.nextDouble() * Math.PI * 2;
                double[][] pts = CircleMath.points(25.5, -40.5, SafeSpot_RADIUS, n, start);
                for (double[] pt : pts) {
                    double d = CircleMath.distance(pt[0], pt[1], 25.5, -40.5);
                    if (d < 100 || Math.abs(d - SafeSpot_RADIUS) > 1e-6) {
                        far = false;
                    }
                }
                if (n >= 2) {
                    double gap0 = CircleMath.distance(pts[0][0], pts[0][1], pts[1 % n][0], pts[1 % n][1]);
                    for (int i = 0; i < n; i++) {
                        double d = CircleMath.distance(pts[i][0], pts[i][1], pts[(i + 1) % n][0], pts[(i + 1) % n][1]);
                        if (Math.abs(d - gap0) > 1e-6) {
                            eq = false;
                        }
                    }
                    if (n >= 3 && gap0 < 25) {
                        sepOk = false;
                    }
                }
            }
        }
        check(far, "1-12 oyuncu: her nokta spawn'dan en az 100 blok uzakta (yarıçap " + SafeSpot_RADIUS + ")");
        check(eq, "1-12 oyuncu: komşu noktalar arası mesafe eşit (eşit aralıklı daire)");
        check(sepOk, "3-12 oyuncu: iki oyuncu arası en az 25 blok");
        double[][] a1 = CircleMath.points(0, 0, SafeSpot_RADIUS, 12, 0.5);
        double[][] a2 = CircleMath.points(0, 0, SafeSpot_RADIUS, 12, 2.5);
        check(Math.abs(a1[0][0] - a2[0][0]) > 1, "başlangıç açısı değişince konumlar değişir (rastgele açı)");
        double minSep12 = CircleMath.distance(a1[0][0], a1[0][1], a1[1][0], a1[1][1]);
        check(minSep12 > 50, "12 oyuncuda komşu mesafesi " + Math.round(minSep12) + " blok");

        System.out.println("Cooldowns kalıcılık (yeniden başlatma)");
        Cooldowns cd2 = new Cooldowns();
        cd2.set("u:0", 1000L, 8000L);
        cd2.set("u:1", 1000L, 500L);
        Map<String, Long> snap = cd2.snapshot(5000L);
        check(snap.size() == 1 && snap.get("u:0") == 4000L, "kayıtta yalnızca süresi bitmemiş bekleme kalır (4 sn)");
        Cooldowns cd3 = new Cooldowns();
        cd3.restore("u:0", snap.get("u:0"), 100_000L);
        check(cd3.left("u:0", 100_000L) == 4000L && cd3.left("u:0", 104_000L) == 0L, "geri yüklenen bekleme doğru akar");

        System.out.println("\nTÜM TESTLER GEÇTİ (" + passed + " kontrol)");
    }
}
