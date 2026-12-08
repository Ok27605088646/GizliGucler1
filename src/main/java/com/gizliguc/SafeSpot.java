package com.gizliguc;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Maç başında oyuncuları spawn merkezli bir daire üzerinde, eşit aralıklarla ve GÜVENLİ zemine yerleştirir.
 * Havaya, blok içine, suya, lava/ateş/kaktüs gibi tehlikeli noktalara konum verilmez.
 */
public final class SafeSpot {

    /** Daire yarıçapı: spawn'dan en az 100 blok uzakta kalmak için 110. */
    public static final double RADIUS = 110;
    /** Hiçbir konum spawn merkezine bundan yakın olamaz. */
    public static final double MIN_DISTANCE = 100;
    /** İki oyuncu arasındaki asgari yatay mesafe. */
    public static final double MIN_SEPARATION = 25;
    /** Güvenli zemin araması: hedef noktanın çevresinde en fazla bu kadar blok sapma (chunk önyüklemesi 3x3). */
    private static final int SEARCH_RADIUS = 12;

    /** Bir konum bulunamazsa sırayla denenecek {yarıçap ekle, açı sapması (derece)} seçenekleri. */
    private static final double[][] ATTEMPTS = {
            {0, 0}, {0, 6}, {0, -6},
            {20, 0}, {20, 10}, {20, -10},
            {45, 0}, {45, 15}, {45, -15},
            {80, 0}, {80, 20}, {80, -20},
            {120, 0}, {120, 25}, {120, -25}
    };

    private static final Set<Material> BAD_GROUND = EnumSet.of(
            Material.LAVA, Material.MAGMA_BLOCK, Material.CAMPFIRE, Material.SOUL_CAMPFIRE,
            Material.CACTUS, Material.POWDER_SNOW, Material.SWEET_BERRY_BUSH, Material.WITHER_ROSE,
            Material.POINTED_DRIPSTONE, Material.COBWEB, Material.FIRE, Material.SOUL_FIRE);

    private static final Set<Material> BAD_NEARBY = EnumSet.of(
            Material.LAVA, Material.FIRE, Material.SOUL_FIRE, Material.MAGMA_BLOCK, Material.CACTUS,
            Material.CAMPFIRE, Material.SOUL_CAMPFIRE);

    public record Plan(List<Location> spots, String error) {
    }

    private SafeSpot() {
    }

    /**
     * n oyuncu için daire planı çıkarır. Chunk'lar asenkron yüklenir; sonuç ana thread'de done'a verilir.
     * Başlangıç açısı her çağrıda rastgeledir.
     */
    public static void planCircle(Plugin plugin, World world, int n, Random rng, Consumer<Plan> done) {
        Location spawn = world.getSpawnLocation();
        double startAngle = rng.nextDouble() * Math.PI * 2;
        resolve(plugin, world, spawn.getX(), spawn.getZ(), n, startAngle, 0, 0, new ArrayList<>(), done);
    }

    private static void resolve(Plugin plugin, World w, double cx, double cz, int n, double startAngle,
                                int index, int attempt, List<Location> chosen, Consumer<Plan> done) {
        if (index >= n) {
            done.accept(new Plan(chosen, null));
            return;
        }
        if (attempt >= ATTEMPTS.length) {
            done.accept(new Plan(null, (index + 1) + ". konum için güvenli bir zemin bulunamadı "
                    + "(okyanus, dünya sınırı veya tehlikeli arazi olabilir)."));
            return;
        }
        double r = RADIUS + ATTEMPTS[attempt][0];
        double angle = startAngle + Math.PI * 2 * index / n + Math.toRadians(ATTEMPTS[attempt][1]);
        double tx = cx + Math.cos(angle) * r;
        double tz = cz + Math.sin(angle) * r;

        int chunkX = (int) Math.floor(tx) >> 4;
        int chunkZ = (int) Math.floor(tz) >> 4;
        List<CompletableFuture<Chunk>> loads = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                loads.add(w.getChunkAtAsync(chunkX + dx, chunkZ + dz));
            }
        }
        CompletableFuture.allOf(loads.toArray(new CompletableFuture[0])).whenComplete((v, ex) ->
                Bukkit.getScheduler().runTask(plugin, () -> {
                    Location spot = ex == null ? search(w, tx, tz, cx, cz, chosen) : null;
                    if (spot != null) {
                        spot.setDirection(new Vector(cx - spot.getX(), 0, cz - spot.getZ()));
                        chosen.add(spot);
                        resolve(plugin, w, cx, cz, n, startAngle, index + 1, 0, chosen, done);
                    } else {
                        resolve(plugin, w, cx, cz, n, startAngle, index, attempt + 1, chosen, done);
                    }
                }));
    }

    /** Hedef noktanın çevresinde, kurallara uyan ilk güvenli konumu arar. */
    private static Location search(World w, double tx, double tz, double cx, double cz, List<Location> taken) {
        for (int r = 0; r <= SEARCH_RADIUS; r += 3) {
            int points = r == 0 ? 1 : Math.max(8, r * 2);
            for (int i = 0; i < points; i++) {
                double a = Math.PI * 2 * i / points;
                int x = (int) Math.floor(tx + Math.cos(a) * r);
                int z = (int) Math.floor(tz + Math.sin(a) * r);
                if (CircleMath.distance(x + 0.5, z + 0.5, cx, cz) < MIN_DISTANCE) {
                    continue;
                }
                boolean tooClose = false;
                for (Location t : taken) {
                    if (CircleMath.distance(x + 0.5, z + 0.5, t.getX(), t.getZ()) < MIN_SEPARATION) {
                        tooClose = true;
                        break;
                    }
                }
                if (tooClose) {
                    continue;
                }
                Location loc = safeAt(w, x, z);
                if (loc != null) {
                    return loc;
                }
            }
        }
        return null;
    }

    /** (x,z) sütununda güvenli bir ayakta durma noktası varsa döndürür. */
    static Location safeAt(World w, int x, int z) {
        if (!w.getWorldBorder().isInside(new Location(w, x + 0.5, 64, z + 0.5))) {
            return null;
        }
        if (!w.isChunkLoaded(x >> 4, z >> 4)) {
            return null;
        }
        int y = w.getHighestBlockYAt(x, z, HeightMap.MOTION_BLOCKING_NO_LEAVES);
        if (y <= w.getMinHeight() || y + 3 >= w.getMaxHeight()) {
            return null;
        }
        Block ground = w.getBlockAt(x, y, z);
        Material gm = ground.getType();
        if (!gm.isSolid() || ground.isLiquid() || BAD_GROUND.contains(gm)) {
            return null;
        }
        Block feet = ground.getRelative(BlockFace.UP);
        Block head = feet.getRelative(BlockFace.UP);
        if (!feet.isPassable() || !head.isPassable() || feet.isLiquid() || head.isLiquid()) {
            return null;
        }
        if (BAD_GROUND.contains(feet.getType()) || BAD_GROUND.contains(head.getType())) {
            return null;
        }
        // Yan komşularda lav/ateş/kaktüs gibi tehlikeler var mı?
        BlockFace[] sides = {BlockFace.NORTH, BlockFace.SOUTH, BlockFace.EAST, BlockFace.WEST};
        for (BlockFace f : sides) {
            if (BAD_NEARBY.contains(feet.getRelative(f).getType()) || BAD_NEARBY.contains(ground.getRelative(f).getType())) {
                return null;
            }
        }
        return new Location(w, x + 0.5, y + 1, z + 0.5);
    }
}
