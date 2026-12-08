package com.gizliguc;

/** Daire üzerinde eşit aralıklı noktalar (Bukkit'e bağımlı değil, test edilebilir). */
public final class CircleMath {

    private CircleMath() {
    }

    /** n nokta, merkez (cx, cz), yarıçap r, başlangıç açısı (radyan). Dönen dizi: {x, z}. */
    public static double[][] points(double cx, double cz, double r, int n, double startAngle) {
        double[][] out = new double[n][2];
        for (int i = 0; i < n; i++) {
            double a = startAngle + (Math.PI * 2 * i) / n;
            out[i][0] = cx + Math.cos(a) * r;
            out[i][1] = cz + Math.sin(a) * r;
        }
        return out;
    }

    public static double distance(double x1, double z1, double x2, double z2) {
        return Math.hypot(x1 - x2, z1 - z2);
    }
}
