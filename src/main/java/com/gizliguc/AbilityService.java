package com.gizliguc;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.FluidCollisionMode;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

/**
 * 12 gücün 48 yeteneği (3 normal + 1 ultimate). Hasar, menzil, süre ve bekleme değerleri
 * {@link Power.Skill} tablosundan okunur; menüde yazan değer ile oyundaki değer aynıdır.
 * Hepsi gerçek Minecraft parçacıkları, sesleri, iksir etkileri ve entity mekanikleriyle yapılmıştır.
 */
public final class AbilityService {

    private static final Color PURPLE = Color.fromRGB(170, 0, 255);

    private final GizliGucler plugin;
    private final PowerManager mgr;
    private final Random rng = new Random();
    /** Aynı oyuncunun iki yeteneği arasındaki asgari süre (ms): çift tetiklemeyi önler. */
    private static final long GLOBAL_LOCK_MS = 250L;
    private final Map<UUID, Long> lastCast = new HashMap<>();

    public AbilityService(GizliGucler plugin, PowerManager mgr) {
        this.plugin = plugin;
        this.mgr = mgr;
    }

    // =================================================================== giriş

    /** Z/X/G veya menüden: slot 0, 1, 2 = normal yetenekler. Ultimate elle kullanılamaz (otomatiktir). */
    public void use(Player p, int slot) {
        if (slot < 0 || slot >= Power.NORMAL_SKILLS) {
            return;
        }
        cast(p, slot, false);
    }

    /**
     * Ultimate otomatik sistemi (5 tickte bir çağrılır): enerji tam dolduğunda VE menzilde (en az 8 blok)
     * maçtaki başka bir oyuncu varsa ultimate kendiliğinden devreye girer.
     */
    public void autoUltimates() {
        if (!mgr.isActive()) {
            return;
        }
        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID id = p.getUniqueId();
            Power power = mgr.getPower(id);
            if (power == null || p.isDead() || p.getGameMode() == GameMode.SPECTATOR || mgr.isFrozen(id)) {
                continue;
            }
            Power.Skill ult = power.skill(Power.ULT_SLOT);
            if (mgr.energy(id) < ult.energy()) {
                continue;
            }
            if (!rivalNear(p, Math.max(8.0, ult.range()))) {
                continue;
            }
            cast(p, Power.ULT_SLOT, true);
        }
    }

    private boolean rivalNear(Player p, double r) {
        for (Player o : p.getWorld().getPlayers()) {
            if (o == p || o.isDead() || o.getGameMode() == GameMode.SPECTATOR || mgr.getPower(o.getUniqueId()) == null) {
                continue;
            }
            if (o.getLocation().distanceSquared(p.getLocation()) <= r * r) {
                return true;
            }
        }
        return false;
    }

    private void cast(Player p, int slot, boolean auto) {
        UUID id = p.getUniqueId();
        Power power = mgr.getPower(id);
        if (!mgr.isActive() || power == null) {
            Util.msg(p, "&cŞu an bir gücün yok.");
            return;
        }
        if (!p.isOnline() || p.isDead()) {
            return;
        }
        if (mgr.isFrozen(id)) {
            p.sendActionBar(Util.text("&cDondun! Yetenek kullanamazsın."));
            return;
        }
        long nowMs = System.currentTimeMillis();
        Long last = lastCast.get(id);
        if (!auto && last != null && nowMs - last < GLOBAL_LOCK_MS) {
            return; // çift tetikleme koruması
        }
        Power.Skill skill = power.skill(slot);
        boolean ult = slot == Power.ULT_SLOT;
        if (!ult) {
            long left = mgr.cooldownLeftMillis(id, slot);
            if (left > 0) {
                p.sendActionBar(Util.text("&c" + skill.name() + " beklemede: " + ((left + 999) / 1000) + " sn"));
                return;
            }
        } else if (mgr.energy(id) < skill.energy()) {
            p.sendActionBar(Util.text("&cUltimate enerjisi yetersiz: " + mgr.energy(id) + "/" + skill.energy()));
            return;
        }

        boolean ok;
        try {
            ok = dispatch(p, power, slot);
        } catch (RuntimeException ex) {
            plugin.getLogger().warning("Yetenek hatası (" + power.name() + "/" + slot + "): " + ex);
            ok = false;
        }
        if (!ok) {
            return;
        }
        lastCast.put(id, nowMs);
        if (ult) {
            mgr.setEnergy(id, mgr.energy(id) - skill.energy());
            p.sendActionBar(Util.text(power.color() + "ULTIMATE: " + skill.name() + "!"));
        } else {
            mgr.setCooldown(id, slot, skill.cooldown());
            p.sendActionBar(Util.text(power.color() + skill.name() + " kullanıldı!"));
        }
        plugin.bridge().sendState(p);
    }

    private boolean dispatch(Player p, Power power, int slot) {
        Power.Skill k = power.skill(slot);
        return switch (power) {
            case ATES -> switch (slot) {
                case 0 -> ates1(p, k);
                case 1 -> ates2(p, k);
                case 2 -> ates3(p, k);
                default -> ates4(p, k);
            };
            case BUZ -> switch (slot) {
                case 0 -> buz1(p, k);
                case 1 -> buz2(p, k);
                case 2 -> buz3(p, k);
                default -> buz4(p, k);
            };
            case YILDIRIM -> switch (slot) {
                case 0 -> yildirim1(p, k);
                case 1 -> yildirim2(p, k);
                case 2 -> yildirim3(p, k);
                default -> yildirim4(p, k);
            };
            case GOLGE -> switch (slot) {
                case 0 -> golge1(p, k);
                case 1 -> golge2(p, k);
                case 2 -> golge3(p, k);
                default -> golge4(p, k);
            };
            case TOPRAK -> switch (slot) {
                case 0 -> toprak1(p, k);
                case 1 -> toprak2(p, k);
                case 2 -> toprak3(p, k);
                default -> toprak4(p, k);
            };
            case RUZGAR -> switch (slot) {
                case 0 -> ruzgar1(p, k);
                case 1 -> ruzgar2(p, k);
                case 2 -> ruzgar3(p, k);
                default -> ruzgar4(p, k);
            };
            case SU -> switch (slot) {
                case 0 -> su1(p, k);
                case 1 -> su2(p, k);
                case 2 -> su3(p, k);
                default -> su4(p, k);
            };
            case ISIK -> switch (slot) {
                case 0 -> isik1(p, k);
                case 1 -> isik2(p, k);
                case 2 -> isik3(p, k);
                default -> isik4(p, k);
            };
            case DOGA -> switch (slot) {
                case 0 -> doga1(p, k);
                case 1 -> doga2(p, k);
                case 2 -> doga3(p, k);
                default -> doga4(p, k);
            };
            case ZAMAN -> switch (slot) {
                case 0 -> zaman1(p, k);
                case 1 -> zaman2(p, k);
                case 2 -> zaman3(p, k);
                default -> zaman4(p, k);
            };
            case ILLUZYON -> switch (slot) {
                case 0 -> illuzyon1(p, k);
                case 1 -> illuzyon2(p, k);
                case 2 -> illuzyon3(p, k);
                default -> illuzyon4(p, k);
            };
            case EJDERHA -> switch (slot) {
                case 0 -> ejderha1(p, k);
                case 1 -> ejderha2(p, k);
                case 2 -> ejderha3(p, k);
                default -> ejderha4(p, k);
            };
        };
    }

    // ================================================================ ATEŞ

    /** Ateş Topu: gerçek bir mermi gibi uçar, çarpınca 3 blokluk alanda patlar. */
    private boolean ates1(Player p, Power.Skill k) {
        Location start = p.getEyeLocation();
        Vector dir = start.getDirection().normalize();
        sound(p.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.2f, 1f);
        new BukkitRunnable() {
            final Location cur = start.clone().add(dir.clone().multiply(0.8));
            double travelled = 0;

            @Override
            public void run() {
                if (!running(p)) {
                    cancel();
                    return;
                }
                for (int i = 0; i < 3; i++) {
                    cur.add(dir.clone().multiply(0.5));
                    travelled += 0.5;
                    fx(cur, Particle.FLAME, 4, 0.1, 0.1, 0.1, 0.01);
                    fx(cur, Particle.SMOKE, 1, 0.05, 0.05, 0.05, 0);
                    boolean hitBlock = !cur.getBlock().isPassable();
                    boolean hitEntity = !enemies(p, cur, 1.0).isEmpty();
                    if (hitBlock || hitEntity || travelled >= k.range()) {
                        Location boom = cur.clone().subtract(dir.clone().multiply(0.5));
                        fx(boom, Particle.EXPLOSION, 1, 0, 0, 0, 0);
                        fx(boom, Particle.FLAME, 60, 1.2, 1.2, 1.2, 0.1);
                        sound(boom, Sound.ENTITY_DRAGON_FIREBALL_EXPLODE, 1.5f, 1f);
                        for (LivingEntity e : enemies(p, boom, 3)) {
                            hurt(p, e, k.damage());
                            e.setFireTicks(k.ticks());
                            push(e, boom.toVector(), 0.6, 0.3);
                        }
                        cancel();
                        return;
                    }
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    private boolean ates2(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        for (LivingEntity t : cone(p, k.range(), 0.55)) {
            hurt(p, t, k.damage());
            t.setFireTicks(k.ticks());
            push(t, p.getLocation().toVector(), 0.8, 0.3);
        }
        for (int i = 1; i <= k.range(); i++) {
            fx(eye.clone().add(dir.clone().multiply(i)), Particle.FLAME, 8, 0.1 * i, 0.1 * i, 0.1 * i, 0.02);
        }
        sound(p.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 1.5f, 0.8f);
        return true;
    }

    /** Alev Tuzağı: baktığın noktada yanan alan; içine girenler her 0,5 sn hasar alır. */
    private boolean ates3(Player p, Power.Skill k) {
        Location c = rayEnd(p, k.range()).clone();
        sound(c, Sound.ITEM_FIRECHARGE_USE, 1.5f, 0.6f);
        pulses(p, (int) (k.duration() * 2), 10L, () -> {
            ring(c, 3, Particle.FLAME);
            fx(c.clone().add(0, 0.3, 0), Particle.FLAME, 15, 1.5, 0.2, 1.5, 0.01);
            for (LivingEntity e : enemies(p, c, 3)) {
                e.setFireTicks(40);
                e.damage(k.damage(), p);
            }
        });
        return true;
    }

    private boolean ates4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        sound(c, Sound.ENTITY_BLAZE_SHOOT, 2f, 0.5f);
        pulses(p, (int) (k.duration() * 2), 10L, () -> {
            ring(c, k.range(), Particle.FLAME);
            ring(c, k.range() * 0.6, Particle.FLAME);
            fx(c.clone().add(0, 0.3, 0), Particle.LAVA, 12, k.range() / 2, 0.2, k.range() / 2, 0);
            for (LivingEntity e : enemies(p, c, k.range())) {
                e.setFireTicks(80);
                e.damage(k.damage(), p);
            }
        });
        return true;
    }

    // ================================================================= BUZ

    private boolean buz1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        beam(p, t.getEyeLocation(), Particle.SNOWFLAKE);
        hurt(p, t, k.damage());
        effect(t, PotionEffectType.SLOWNESS, k.ticks(), 3);
        t.setFreezeTicks(220);
        sound(t.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.5f);
        return true;
    }

    /** Buz Duvarı: 5 geniş x 3 yüksek packed ice; zemine oturur, 8 sn sonra kaybolur. */
    private boolean buz2(Player p, Power.Skill k) {
        Vector fwd = flat(p);
        Vector side = new Vector(-fwd.getZ(), 0, fwd.getX());
        Location base = p.getLocation().add(fwd.clone().multiply(k.range()));
        int placed = 0;
        for (int w = -2; w <= 2; w++) {
            Block b = base.clone().add(side.clone().multiply(w)).getBlock();
            int guard = 0;
            while (!b.isPassable() && guard++ < 3) {
                b = b.getRelative(BlockFace.UP);
            }
            guard = 0;
            while (b.getRelative(BlockFace.DOWN).isPassable() && guard++ < 3) {
                b = b.getRelative(BlockFace.DOWN);
            }
            for (int h = 0; h < 3; h++) {
                if (tempBlock(b.getRelative(0, h, 0), Material.PACKED_ICE, k.ticks())) {
                    placed++;
                }
            }
        }
        if (placed == 0) {
            p.sendActionBar(Util.text("&cBuraya duvar kurulamıyor!"));
            return false;
        }
        sound(base, Sound.BLOCK_GLASS_BREAK, 1f, 0.6f);
        return true;
    }

    private boolean buz3(Player p, Power.Skill k) {
        effect(p, PotionEffectType.RESISTANCE, k.ticks(), 0);
        effect(p, PotionEffectType.ABSORPTION, k.ticks(), 0);
        ring(p.getLocation(), 1.5, Particle.SNOWFLAKE);
        fx(p.getLocation().add(0, 1, 0), Particle.SNOWFLAKE, 40, 0.5, 0.8, 0.5, 0.02);
        sound(p.getLocation(), Sound.BLOCK_GLASS_BREAK, 1f, 1.2f);
        return true;
    }

    private boolean buz4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            effect(e, PotionEffectType.SLOWNESS, k.ticks(), 3);
            e.setFreezeTicks(240);
            hurt(p, e, k.damage());
        }
        ring(c, k.range(), Particle.SNOWFLAKE);
        ring(c, k.range() * 0.55, Particle.SNOWFLAKE);
        fx(c.clone().add(0, 1, 0), Particle.SNOWFLAKE, 120, k.range() / 2, 1, k.range() / 2, 0.02);
        sound(c, Sound.BLOCK_GLASS_BREAK, 2f, 0.5f);
        return true;
    }

    // ============================================================ YILDIRIM

    private boolean yildirim1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        Location loc = t != null ? t.getLocation() : rayEnd(p, k.range());
        loc.getWorld().strikeLightningEffect(loc);
        for (LivingEntity e : enemies(p, loc, 3)) {
            hurt(p, e, k.damage());
            e.setFireTicks(40);
        }
        return true;
    }

    private boolean yildirim2(Player p, Power.Skill k) {
        Vector v = p.getEyeLocation().getDirection().setY(0.15).normalize().multiply(k.range() / 4.0);
        p.setVelocity(v);
        sound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 2f);
        Set<UUID> hit = new HashSet<>();
        pulses(p, 8, 1L, () -> {
            fx(p.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 15, 0.4, 0.6, 0.4, 0.1);
            for (LivingEntity e : enemies(p, p.getLocation(), 2.5)) {
                if (hit.add(e.getUniqueId())) {
                    hurt(p, e, k.damage());
                    effect(e, PotionEffectType.SLOWNESS, k.ticks(), 1);
                }
            }
        });
        return true;
    }

    /** Zincir Şimşek: hedefe tam hasar, 6 blok içindeki en yakın 2 düşmana %60 hasar. */
    private boolean yildirim3(Player p, Power.Skill k) {
        LivingEntity first = target(p, k.range());
        if (first == null) {
            return noTarget(p);
        }
        beam(p, first.getEyeLocation(), Particle.ELECTRIC_SPARK);
        first.getWorld().strikeLightningEffect(first.getLocation());
        hurt(p, first, k.damage());
        List<LivingEntity> near = enemies(p, first.getLocation(), 6);
        near.remove(first);
        near.sort(Comparator.comparingDouble(e -> e.getLocation().distanceSquared(first.getLocation())));
        int chained = 0;
        for (LivingEntity e : near) {
            if (chained >= 2) {
                break;
            }
            line(first.getEyeLocation(), e.getEyeLocation(), Particle.ELECTRIC_SPARK);
            hurt(p, e, k.damage() * 0.6);
            fx(e.getLocation().add(0, 1, 0), Particle.ELECTRIC_SPARK, 20, 0.3, 0.5, 0.3, 0.1);
            chained++;
        }
        sound(first.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_IMPACT, 1.5f, 1.2f);
        return true;
    }

    private boolean yildirim4(Player p, Power.Skill k) {
        sound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 2f, 0.8f);
        pulses(p, (int) k.duration(), 20L, () -> {
            for (LivingEntity e : enemies(p, p.getLocation(), k.range())) {
                e.getWorld().strikeLightningEffect(e.getLocation());
                hurt(p, e, k.damage());
            }
        });
        return true;
    }

    // =============================================================== GÖLGE

    private boolean golge1(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, dir, k.range(), FluidCollisionMode.NEVER, true);
        double max = (r == null || r.getHitPosition() == null) ? k.range() : r.getHitPosition().distance(eye.toVector()) - 1.0;
        Location from = p.getLocation();
        for (double d = max; d >= 1.5; d -= 0.5) {
            Location dest = from.clone().add(dir.clone().multiply(d));
            if (standable(dest)) {
                fx(from.clone().add(0, 1, 0), Particle.SMOKE, 30, 0.3, 0.5, 0.3, 0.02);
                p.teleport(dest);
                fx(dest.clone().add(0, 1, 0), Particle.SMOKE, 30, 0.3, 0.5, 0.3, 0.02);
                sound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.7f);
                return true;
            }
        }
        p.sendActionBar(Util.text("&cÖnünde ışınlanacak boşluk yok!"));
        return false;
    }

    private boolean golge2(Player p, Power.Skill k) {
        effect(p, PotionEffectType.INVISIBILITY, k.ticks(), 0);
        effect(p, PotionEffectType.SPEED, 100, 1);
        fx(p.getLocation().add(0, 1, 0), Particle.SMOKE, 40, 0.4, 0.7, 0.4, 0.02);
        sound(p.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 0.8f, 1.5f);
        return true;
    }

    /** Gölge Hançeri: hedefin arkasına ışınlanır, vurur, zayıflatır. */
    private boolean golge3(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        Vector facing = t.getLocation().getDirection().setY(0);
        if (facing.lengthSquared() < 0.0001) {
            facing = new Vector(0, 0, 1);
        }
        facing.normalize();
        Vector towardCaster = p.getLocation().toVector().subtract(t.getLocation().toVector()).setY(0);
        if (towardCaster.lengthSquared() < 0.0001) {
            towardCaster = new Vector(0, 0, 1);
        }
        towardCaster.normalize();
        Location[] options = {
                t.getLocation().clone().subtract(facing.clone().multiply(1.5)),
                t.getLocation().clone().add(towardCaster.clone().multiply(1.5))
        };
        for (Location dest : options) {
            if (standable(dest)) {
                fx(p.getLocation().add(0, 1, 0), Particle.SMOKE, 30, 0.3, 0.5, 0.3, 0.02);
                dest.setDirection(t.getLocation().toVector().subtract(dest.toVector()));
                p.teleport(dest);
                fx(dest.clone().add(0, 1, 0), Particle.SMOKE, 30, 0.3, 0.5, 0.3, 0.02);
                hurt(p, t, k.damage());
                effect(t, PotionEffectType.WEAKNESS, k.ticks(), 0);
                fx(t.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 3, 0.3, 0.3, 0.3, 0);
                sound(dest, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
                return true;
            }
        }
        p.sendActionBar(Util.text("&cHedefin yanında ışınlanacak boşluk yok!"));
        return false;
    }

    private boolean golge4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            effect(e, PotionEffectType.DARKNESS, k.ticks(), 0);
            effect(e, PotionEffectType.BLINDNESS, k.ticks() / 2, 0);
            effect(e, PotionEffectType.WEAKNESS, (int) (k.ticks() * 0.75), 0);
        }
        effect(p, PotionEffectType.NIGHT_VISION, k.ticks() + 40, 0);
        effect(p, PotionEffectType.SPEED, 100, 1);
        ring(c, k.range(), Particle.SOUL);
        ring(c, k.range() * 0.6, Particle.SMOKE);
        fx(c.clone().add(0, 1, 0), Particle.SMOKE, 100, k.range() / 2, 1.2, k.range() / 2, 0.02);
        sound(c, Sound.ENTITY_WITHER_AMBIENT, 2f, 0.6f);
        return true;
    }

    // ============================================================== TOPRAK

    private boolean toprak1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        hurt(p, t, k.damage());
        t.setVelocity(new Vector(0, 0.9, 0));
        blocks(t.getLocation().add(0, 1, 0), 50, Material.STONE);
        sound(t.getLocation(), Sound.BLOCK_STONE_BREAK, 2f, 0.6f);
        return true;
    }

    private boolean toprak2(Player p, Power.Skill k) {
        effect(p, PotionEffectType.ABSORPTION, k.ticks(), 1);
        effect(p, PotionEffectType.RESISTANCE, (int) (k.ticks() * 0.6), 1);
        blocks(p.getLocation().add(0, 1, 0), 60, Material.STONE);
        sound(p.getLocation(), Sound.BLOCK_ANVIL_LAND, 0.8f, 0.8f);
        return true;
    }

    /** Deprem: çevrede yer sarsılır; düşmanlar hasar alır, havaya kalkar ve yavaşlar. */
    private boolean toprak3(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            hurt(p, e, k.damage());
            e.setVelocity(new Vector(0, 0.5, 0));
            effect(e, PotionEffectType.SLOWNESS, k.ticks(), 2);
        }
        ring(c, k.range(), Particle.CLOUD);
        blocks(c.clone().add(0, 0.3, 0), 120, Material.DIRT);
        sound(c, Sound.BLOCK_ANVIL_LAND, 1.5f, 0.5f);
        return true;
    }

    private boolean toprak4(Player p, Power.Skill k) {
        effect(p, PotionEffectType.RESISTANCE, k.ticks(), 1);
        effect(p, PotionEffectType.ABSORPTION, k.ticks(), 2);
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            hurt(p, e, k.damage());
            push(e, c.toVector(), 1.2, 0.6);
        }
        blocks(c.clone().add(0, 0.5, 0), 120, Material.DEEPSLATE);
        ring(c, k.range(), Particle.CLOUD);
        sound(c, Sound.BLOCK_ANVIL_LAND, 2f, 0.5f);
        return true;
    }

    // ============================================================== RÜZGÂR

    private boolean ruzgar1(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        for (LivingEntity t : cone(p, k.range(), 0.7)) {
            hurt(p, t, k.damage());
            push(t, p.getLocation().toVector(), 2.0, 0.5);
        }
        for (int i = 1; i <= k.range(); i++) {
            fx(eye.clone().add(dir.clone().multiply(i)), Particle.CLOUD, 4, 0.2 + 0.05 * i, 0.2, 0.2 + 0.05 * i, 0.02);
        }
        sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.5f, 0.7f);
        return true;
    }

    private boolean ruzgar2(Player p, Power.Skill k) {
        Vector v = flat(p).multiply(0.7);
        v.setY(1.3);
        p.setVelocity(v);
        effect(p, PotionEffectType.SLOW_FALLING, k.ticks(), 0);
        fx(p.getLocation(), Particle.CLOUD, 30, 0.4, 0.1, 0.4, 0.05);
        sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.2f, 1.3f);
        return true;
    }

    /** Rüzgâr Bıçağı: duvara kadar düz çizgide uçar, yoldaki HER düşmanı deler geçer. */
    private boolean ruzgar3(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection().normalize();
        Set<UUID> hit = new HashSet<>();
        Location cur = eye.clone().add(dir.clone().multiply(0.5));
        for (double d = 0.5; d <= k.range(); d += 0.5) {
            if (!cur.getBlock().isPassable()) {
                break;
            }
            fx(cur, Particle.CLOUD, 2, 0.05, 0.05, 0.05, 0);
            fx(cur, Particle.CRIT, 1, 0.05, 0.05, 0.05, 0);
            for (LivingEntity e : enemies(p, cur, 1.0)) {
                if (hit.add(e.getUniqueId())) {
                    hurt(p, e, k.damage());
                    Vector v = dir.clone().multiply(0.8);
                    v.setY(0.25);
                    e.setVelocity(v);
                    fx(e.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 1, 0, 0, 0, 0);
                }
            }
            cur.add(dir.clone().multiply(0.5));
        }
        sound(p.getLocation(), Sound.ENTITY_PHANTOM_FLAP, 1.5f, 1.6f);
        return true;
    }

    private boolean ruzgar4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        sound(c, Sound.ENTITY_PHANTOM_FLAP, 2f, 0.5f);
        int total = k.ticks();
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= total || !running(p)) {
                    cancel();
                    return;
                }
                double ang = t * 0.25;
                for (int h = 0; h < 8; h++) {
                    double r = 0.6 + h * 0.5;
                    double a = ang + h * 0.8;
                    fx(c.clone().add(Math.cos(a) * r, h * 0.6, Math.sin(a) * r), Particle.CLOUD, 2, 0.05, 0.05, 0.05, 0);
                }
                for (LivingEntity e : enemies(p, c, k.range())) {
                    Vector to = c.toVector().subtract(e.getLocation().toVector());
                    to.setY(0);
                    Vector v = e.getVelocity();
                    if (to.lengthSquared() > 0.01) {
                        to.normalize().multiply(0.35);
                        v.setX(to.getX());
                        v.setZ(to.getZ());
                    }
                    v.setY(0.35);
                    e.setVelocity(v);
                    if (t % 20 == 0) {
                        e.damage(k.damage(), p);
                    }
                }
                t += 2;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    // ================================================================== SU

    private boolean su1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        beam(p, t.getEyeLocation(), Particle.SPLASH);
        hurt(p, t, k.damage());
        push(t, p.getLocation().toVector(), 1.5, 0.4);
        fx(t.getLocation().add(0, 1, 0), Particle.SPLASH, 60, 0.5, 0.6, 0.5, 0.1);
        p.setFireTicks(0);
        sound(t.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1.5f, 1f);
        return true;
    }

    private boolean su2(Player p, Power.Skill k) {
        effect(p, PotionEffectType.ABSORPTION, k.ticks(), 1);
        effect(p, PotionEffectType.RESISTANCE, k.ticks(), 0);
        effect(p, PotionEffectType.DOLPHINS_GRACE, k.ticks(), 1);
        p.setFireTicks(0);
        ring(p.getLocation(), 1.5, Particle.BUBBLE_POP);
        ring(p.getLocation().add(0, 1, 0), 1.2, Particle.SPLASH);
        sound(p.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1.2f, 0.8f);
        return true;
    }

    /** Girdap: hedefi sana doğru çeker, hasar verir ve yavaşlatır. */
    private boolean su3(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        beam(p, t.getEyeLocation(), Particle.BUBBLE_POP);
        Vector pull = p.getLocation().toVector().subtract(t.getLocation().toVector());
        double dist = pull.length();
        if (dist > 0.01) {
            pull.normalize().multiply(Math.min(1.8, 0.4 + dist * 0.12));
        }
        pull.setY(0.35);
        t.setVelocity(pull);
        hurt(p, t, k.damage());
        effect(t, PotionEffectType.SLOWNESS, k.ticks(), 1);
        fx(t.getLocation().add(0, 1, 0), Particle.SPLASH, 50, 0.5, 0.7, 0.5, 0.1);
        sound(t.getLocation(), Sound.ENTITY_PLAYER_SPLASH, 1.5f, 0.6f);
        return true;
    }

    private boolean su4(Player p, Power.Skill k) {
        Vector dir = flat(p);
        Vector side = new Vector(-dir.getZ(), 0, dir.getX());
        Location start = p.getLocation().clone();
        Set<UUID> hit = new HashSet<>();
        // Dalga her 2 tickte bir ilerler: süre (1,4 sn = 28 tick) -> 14 adım, her adım range/adım blok
        int steps = Math.max(1, k.ticks() / 2);
        double stepLen = k.range() / steps;
        sound(start, Sound.ENTITY_PLAYER_SPLASH, 2f, 0.5f);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= steps || !running(p)) {
                    cancel();
                    return;
                }
                Location front = start.clone().add(dir.clone().multiply(2 + t * stepLen));
                for (int w = -4; w <= 4; w++) {
                    Location l = front.clone().add(side.clone().multiply(w)).add(0, 0.5, 0);
                    fx(l, Particle.SPLASH, 10, 0.3, 0.8, 0.3, 0.1);
                    fx(l, Particle.BUBBLE_POP, 3, 0.3, 0.8, 0.3, 0.05);
                }
                for (LivingEntity e : enemies(p, front, 3.5)) {
                    if (hit.add(e.getUniqueId())) {
                        hurt(p, e, k.damage());
                        Vector v = dir.clone().multiply(1.4);
                        v.setY(0.5);
                        e.setVelocity(v);
                        effect(e, PotionEffectType.SLOWNESS, 40, 1);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 2L);
        return true;
    }

    // ================================================================ IŞIK

    private boolean isik1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        beam(p, t.getEyeLocation(), Particle.END_ROD);
        hurt(p, t, k.damage());
        effect(t, PotionEffectType.GLOWING, k.ticks(), 0);
        sound(t.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 1.5f);
        return true;
    }

    private boolean isik2(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            effect(e, PotionEffectType.BLINDNESS, k.ticks(), 0);
            effect(e, PotionEffectType.GLOWING, k.ticks() * 2, 0);
        }
        fx(c.clone().add(0, 1, 0), Particle.END_ROD, 80, 3, 1.5, 3, 0.2);
        ring(c, k.range(), Particle.END_ROD);
        sound(c, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 1.2f);
        return true;
    }

    /** Arınma: iyileşir, kötü etkilerden arınır, kısa süre hızlanırsın. */
    private boolean isik3(Player p, Power.Skill k) {
        heal(p, k.heal());
        PotionEffectType[] bad = {PotionEffectType.POISON, PotionEffectType.WITHER, PotionEffectType.BLINDNESS,
                PotionEffectType.SLOWNESS, PotionEffectType.WEAKNESS, PotionEffectType.NAUSEA,
                PotionEffectType.DARKNESS, PotionEffectType.MINING_FATIGUE};
        for (PotionEffectType type : bad) {
            p.removePotionEffect(type);
        }
        p.setFireTicks(0);
        effect(p, PotionEffectType.SPEED, k.ticks(), 0);
        fx(p.getLocation().add(0, 1, 0), Particle.END_ROD, 40, 0.5, 0.9, 0.5, 0.05);
        fx(p.getLocation().add(0, 1, 0), Particle.HEART, 5, 0.4, 0.6, 0.4, 0);
        sound(p.getLocation(), Sound.BLOCK_AMETHYST_BLOCK_CHIME, 2f, 1.8f);
        return true;
    }

    private boolean isik4(Player p, Power.Skill k) {
        sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 2f, 1.5f);
        int chargeSteps = Math.max(1, k.ticks() / 4);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (!running(p) || p.isDead()) {
                    cancel();
                    return;
                }
                Location pc = p.getLocation();
                if (t < chargeSteps) {
                    ring(pc, Math.max(k.range() - t * (k.range() / chargeSteps), 0.5), Particle.END_ROD);
                    t++;
                    return;
                }
                cancel();
                for (LivingEntity e : enemies(p, pc, k.range())) {
                    hurt(p, e, k.damage());
                    e.setFireTicks(60);
                }
                heal(p, k.heal());
                Location mid = pc.clone().add(0, 1, 0);
                fx(mid, Particle.END_ROD, 200, 4, 2, 4, 0.3);
                fx(mid, Particle.FLAME, 100, 3, 1.5, 3, 0.1);
                fx(mid, Particle.EXPLOSION_EMITTER, 1, 0, 0, 0, 0);
                ring(pc, k.range(), Particle.FLAME);
                sound(pc, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 0.7f);
            }
        }.runTaskTimer(plugin, 0L, 4L);
        return true;
    }

    // =============================================================== DOĞA

    private boolean doga1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        root(t, k.ticks());
        effect(t, PotionEffectType.POISON, k.ticks(), 0);
        hurt(p, t, k.damage());
        blocks(t.getLocation().add(0, 1, 0), 40, Material.OAK_LEAVES);
        fx(t.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 30, 0.5, 0.8, 0.5, 0);
        sound(t.getLocation(), Sound.BLOCK_GRASS_BREAK, 1.5f, 0.8f);
        return true;
    }

    private boolean doga2(Player p, Power.Skill k) {
        heal(p, k.heal());
        effect(p, PotionEffectType.REGENERATION, k.ticks(), 1);
        fx(p.getLocation().add(0, 1, 0), Particle.HEART, 8, 0.5, 0.6, 0.5, 0);
        fx(p.getLocation().add(0, 1, 0), Particle.HAPPY_VILLAGER, 25, 0.5, 0.8, 0.5, 0);
        sound(p.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1f, 1.4f);
        return true;
    }

    /** Diken Atışı: önündeki konide dikenler; hasar + zehir. */
    private boolean doga3(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        for (LivingEntity e : cone(p, k.range(), 0.75)) {
            hurt(p, e, k.damage());
            effect(e, PotionEffectType.POISON, k.ticks(), 0);
            blocks(e.getLocation().add(0, 1, 0), 20, Material.CACTUS);
        }
        for (int i = 1; i <= k.range(); i++) {
            Location l = eye.clone().add(dir.clone().multiply(i));
            fx(l, Particle.CRIT, 4, 0.2 + 0.04 * i, 0.2, 0.2 + 0.04 * i, 0.02);
            blocks(l, 3, Material.CACTUS);
        }
        sound(p.getLocation(), Sound.BLOCK_GRASS_BREAK, 1.5f, 1.5f);
        return true;
    }

    private boolean doga4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            root(e, k.ticks());
            effect(e, PotionEffectType.POISON, k.ticks() * 2, 1);
            hurt(p, e, k.damage());
            blocks(e.getLocation().add(0, 1, 0), 30, Material.OAK_LEAVES);
        }
        effect(p, PotionEffectType.ABSORPTION, 160, 1);
        ring(c, k.range(), Particle.HAPPY_VILLAGER);
        ring(c, k.range() / 2, Particle.HAPPY_VILLAGER);
        blocks(c.clone().add(0, 0.5, 0), 100, Material.OAK_LEAVES);
        sound(c, Sound.BLOCK_GRASS_BREAK, 2f, 0.5f);
        return true;
    }

    // ============================================================== ZAMAN

    private boolean zaman1(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            effect(e, PotionEffectType.SLOWNESS, k.ticks(), 2);
            effect(e, PotionEffectType.MINING_FATIGUE, k.ticks(), 1);
            effect(e, PotionEffectType.WEAKNESS, k.ticks(), 0);
        }
        effect(p, PotionEffectType.SPEED, k.ticks(), 1);
        ring(c, k.range(), Particle.END_ROD);
        sound(c, Sound.BLOCK_BEACON_ACTIVATE, 1.5f, 0.6f);
        return true;
    }

    /** Zaman Sıçraması: konum geçmişinden TAM 5 sn (veya biraz) önceki konuma döner. */
    private boolean zaman2(Player p, Power.Skill k) {
        Location past = mgr.pastLocation(p.getUniqueId(), Math.round(k.duration() * 1000));
        if (past == null || past.getWorld() != p.getWorld()) {
            p.sendActionBar(Util.text("&cGeri dönecek " + (int) k.duration() + " sn'lik geçmiş yok, biraz bekle!"));
            return false;
        }
        past.setYaw(p.getLocation().getYaw());
        past.setPitch(p.getLocation().getPitch());
        fx(p.getLocation().add(0, 1, 0), Particle.REVERSE_PORTAL, 40, 0.3, 0.6, 0.3, 0.1);
        p.teleport(past);
        fx(past.clone().add(0, 1, 0), Particle.REVERSE_PORTAL, 40, 0.3, 0.6, 0.3, 0.1);
        p.setFallDistance(0);
        heal(p, k.heal());
        sound(past, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 0.5f);
        return true;
    }

    private boolean zaman3(Player p, Power.Skill k) {
        effect(p, PotionEffectType.SPEED, k.ticks(), 2);
        effect(p, PotionEffectType.HASTE, k.ticks(), 1);
        fx(p.getLocation().add(0, 1, 0), Particle.END_ROD, 40, 0.5, 0.8, 0.5, 0.1);
        ring(p.getLocation(), 1.5, Particle.REVERSE_PORTAL);
        sound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1.2f, 1.6f);
        return true;
    }

    /** Zaman Durdurma: düşmanlar süre boyunca kıpırdayamaz, vuramaz, yetenek kullanamaz; mobların zekâsı kapanır. */
    private boolean zaman4(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            root(e, k.ticks());
            effect(e, PotionEffectType.SLOWNESS, k.ticks(), 10);
            if (e instanceof Player victim) {
                victim.sendActionBar(Util.text("&b&lZAMAN DURDU!"));
            }
        }
        effect(p, PotionEffectType.SPEED, k.ticks(), 1);
        effect(p, PotionEffectType.STRENGTH, k.ticks(), 0);
        ring(c, k.range(), Particle.END_ROD);
        ring(c, k.range() / 2, Particle.ENCHANT);
        fx(c.clone().add(0, 1, 0), Particle.ENCHANT, 150, 5, 2, 5, 0.5);
        sound(c, Sound.ENTITY_ELDER_GUARDIAN_CURSE, 2f, 0.6f);
        return true;
    }

    // ============================================================ İLLÜZYON

    /** Yanılsama: hedefle yer değiştirir, onu sersemletir. */
    private boolean illuzyon1(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        if (t == null) {
            return noTarget(p);
        }
        Location a = p.getLocation().clone();
        Location b = t.getLocation().clone();
        Location toP = b.clone();
        toP.setYaw(a.getYaw());
        toP.setPitch(a.getPitch());
        Location toT = a.clone();
        toT.setYaw(b.getYaw());
        toT.setPitch(b.getPitch());
        fx(a.clone().add(0, 1, 0), Particle.PORTAL, 40, 0.4, 0.7, 0.4, 0.3);
        fx(b.clone().add(0, 1, 0), Particle.PORTAL, 40, 0.4, 0.7, 0.4, 0.3);
        p.teleport(toP);
        t.teleport(toT);
        effect(t, PotionEffectType.NAUSEA, k.ticks(), 0);
        effect(t, PotionEffectType.SLOWNESS, 20, 1);
        effect(p, PotionEffectType.INVISIBILITY, 40, 0);
        sound(b, Sound.ENTITY_ENDERMAN_TELEPORT, 1f, 1.3f);
        return true;
    }

    private boolean illuzyon2(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        List<LivingEntity> victims = enemies(p, c, k.range());
        for (LivingEntity e : victims) {
            effect(e, PotionEffectType.NAUSEA, k.ticks(), 0);
            effect(e, PotionEffectType.SLOWNESS, 100, 0);
            effect(e, PotionEffectType.BLINDNESS, 40, 0);
        }
        spinVictims(p, victims, 4, 10L);
        ring(c, k.range(), Particle.WITCH);
        fx(c.clone().add(0, 1, 0), Particle.WITCH, 60, 4, 1.5, 4, 0.05);
        sound(c, Sound.ENTITY_EVOKER_CAST_SPELL, 1.5f, 1f);
        return true;
    }

    /** Hayal Bombası: baktığın noktada sahte patlama; alandakilere hasar + yavaşlık + baş dönmesi. */
    private boolean illuzyon3(Player p, Power.Skill k) {
        LivingEntity t = target(p, k.range());
        Location at = t != null ? t.getLocation().clone() : rayEnd(p, k.range()).clone();
        fx(at, Particle.EXPLOSION, 3, 1, 0.5, 1, 0);
        fx(at.clone().add(0, 1, 0), Particle.WITCH, 80, 2.5, 1.2, 2.5, 0.1);
        ring(at, 5, Particle.WITCH);
        sound(at, Sound.ENTITY_FIREWORK_ROCKET_BLAST, 2f, 0.5f);
        for (LivingEntity e : enemies(p, at, 5)) {
            hurt(p, e, k.damage());
            effect(e, PotionEffectType.SLOWNESS, k.ticks(), 1);
            effect(e, PotionEffectType.NAUSEA, k.ticks(), 0);
        }
        return true;
    }

    private boolean illuzyon4(Player p, Power.Skill k) {
        effect(p, PotionEffectType.INVISIBILITY, k.ticks(), 0);
        effect(p, PotionEffectType.SPEED, k.ticks(), 1);
        sound(p.getLocation(), Sound.ENTITY_EVOKER_CAST_SPELL, 2f, 0.6f);
        pulses(p, (int) k.duration(), 20L, () -> {
            Location c = p.getLocation();
            ring(c, k.range(), Particle.WITCH);
            for (LivingEntity e : enemies(p, c, k.range())) {
                effect(e, PotionEffectType.NAUSEA, 100, 0);
                effect(e, PotionEffectType.DARKNESS, 60, 0);
                effect(e, PotionEffectType.WEAKNESS, 60, 0);
                e.setRotation(rng.nextFloat() * 360f - 180f, e.getLocation().getPitch());
                fx(e.getLocation().add(0, 1, 0), Particle.PORTAL, 20, 0.4, 0.7, 0.4, 0.3);
            }
        });
        return true;
    }

    private void spinVictims(Player caster, List<LivingEntity> victims, int times, long period) {
        pulses(caster, times, period, () -> {
            for (LivingEntity e : victims) {
                if (!e.isDead()) {
                    e.setRotation(rng.nextFloat() * 360f - 180f, e.getLocation().getPitch());
                }
            }
        });
    }

    // ============================================================= EJDERHA

    /**
     * Ejderha Nefesi: süre boyunca (3 sn) her 0,25 sn mor alev parçacıkları, her 0,5 sn
     * konideki düşmanlara hasar + Solma. Konideki hedefler anlık yönüne göre belirlenir.
     */
    private boolean ejderha1(Player p, Power.Skill k) {
        sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.5f, 1.2f);
        int total = (int) (k.duration() * 4);
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= total || !running(p) || p.isDead()) {
                    cancel();
                    return;
                }
                Location eye = p.getEyeLocation();
                Vector dir = eye.getDirection();
                for (int i = 1; i <= k.range(); i++) {
                    dust(eye.clone().add(dir.clone().multiply(i)), 6, 0.15 + i * 0.07, PURPLE, 1.6f);
                }
                if (t % 2 == 0) {
                    for (LivingEntity e : cone(p, k.range(), 0.7)) {
                        e.damage(k.damage(), p);
                        effect(e, PotionEffectType.WITHER, 60, 0);
                    }
                }
                t++;
            }
        }.runTaskTimer(plugin, 0L, 5L);
        return true;
    }

    private boolean ejderha2(Player p, Power.Skill k) {
        Location c = p.getLocation().clone();
        for (LivingEntity e : enemies(p, c, k.range())) {
            hurt(p, e, k.damage());
            push(e, c.toVector(), 1.8, 0.6);
        }
        p.setVelocity(new Vector(0, 1.0, 0));
        effect(p, PotionEffectType.SLOW_FALLING, k.ticks(), 0);
        ring(c, k.range(), Particle.CLOUD);
        for (int i = 0; i < 24; i++) {
            double a = Math.PI * 2 * i / 24;
            dust(c.clone().add(Math.cos(a) * 3, 0.5, Math.sin(a) * 3), 3, 0.2, PURPLE, 1.5f);
        }
        sound(c, Sound.ENTITY_ENDER_DRAGON_FLAP, 2f, 1f);
        return true;
    }

    /** Ejderha Pençesi: 4 blok içinde ağır darbe + Solma. */
    private boolean ejderha3(Player p, Power.Skill k) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        List<LivingEntity> targets = cone(p, k.range(), 0.5);
        for (LivingEntity e : targets) {
            hurt(p, e, k.damage());
            effect(e, PotionEffectType.WITHER, k.ticks(), 0);
            fx(e.getLocation().add(0, 1, 0), Particle.SWEEP_ATTACK, 2, 0.3, 0.3, 0.3, 0);
        }
        for (int i = -2; i <= 2; i++) {
            Location l = eye.clone().add(dir.clone().multiply(2)).add(new Vector(-dir.getZ(), 0, dir.getX()).multiply(i * 0.4));
            dust(l, 8, 0.15, PURPLE, 1.6f);
        }
        sound(p.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
        if (targets.isEmpty()) {
            p.sendActionBar(Util.text("&7Pençe boşa gitti..."));
        }
        return true;
    }

    private boolean ejderha4(Player p, Power.Skill k) {
        effect(p, PotionEffectType.STRENGTH, k.ticks(), 1);
        effect(p, PotionEffectType.RESISTANCE, k.ticks(), 0);
        effect(p, PotionEffectType.SPEED, k.ticks(), 0);
        sound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2f, 0.7f);
        pulses(p, (int) (k.duration() * 2), 10L, () -> {
            Location c = p.getLocation();
            ring(c, k.range(), Particle.WITCH);
            for (int i = 0; i < 20; i++) {
                double a = Math.PI * 2 * i / 20;
                dust(c.clone().add(Math.cos(a) * 5, 0.8, Math.sin(a) * 5), 3, 0.3, PURPLE, 1.8f);
            }
            for (LivingEntity e : enemies(p, c, k.range())) {
                e.damage(k.damage(), p);
                effect(e, PotionEffectType.WITHER, 60, 0);
            }
        });
        return true;
    }

    // =========================================================== yardımcılar

    private boolean running(Player p) {
        return p.isOnline() && mgr.isActive();
    }

    /** Belirli sayıda, belirli aralıkla çalışan görev; maç bitince veya oyuncu çıkınca durur. */
    private void pulses(Player p, int count, long periodTicks, Runnable action) {
        new BukkitRunnable() {
            int t = 0;

            @Override
            public void run() {
                if (t++ >= count || !running(p)) {
                    cancel();
                    return;
                }
                action.run();
            }
        }.runTaskTimer(plugin, 0L, periodTicks);
    }

    private boolean noTarget(Player p) {
        p.sendActionBar(Util.text("&cHedef bulunamadı!"));
        return false;
    }

    private boolean standable(Location dest) {
        return dest.getBlock().isPassable() && dest.clone().add(0, 1, 0).getBlock().isPassable();
    }

    private List<LivingEntity> enemies(Player p, Location c, double r) {
        List<LivingEntity> out = new ArrayList<>();
        for (Entity en : c.getWorld().getNearbyEntities(c, r, r, r)) {
            if (!(en instanceof LivingEntity le) || en == p || en instanceof ArmorStand || le.isDead()) {
                continue;
            }
            if (en instanceof Player pl && pl.getGameMode() == GameMode.SPECTATOR) {
                continue;
            }
            if (le.getLocation().distanceSquared(c) > r * r) {
                continue;
            }
            out.add(le);
        }
        return out;
    }

    private List<LivingEntity> cone(Player p, double range, double minDot) {
        Location eye = p.getEyeLocation();
        Vector dir = eye.getDirection();
        List<LivingEntity> out = new ArrayList<>();
        for (LivingEntity le : enemies(p, eye, range)) {
            Vector to = le.getLocation().add(0, le.getHeight() / 2, 0).toVector().subtract(eye.toVector());
            if (to.lengthSquared() < 0.01) {
                out.add(le);
                continue;
            }
            if (to.normalize().dot(dir) >= minDot) {
                out.add(le);
            }
        }
        return out;
    }

    private LivingEntity target(Player p, double range) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTrace(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true, 0.6,
                en -> en != p && en instanceof LivingEntity && !(en instanceof ArmorStand));
        if (r == null || !(r.getHitEntity() instanceof LivingEntity le)) {
            return null;
        }
        return le;
    }

    private Location rayEnd(Player p, double range) {
        Location eye = p.getEyeLocation();
        RayTraceResult r = p.getWorld().rayTraceBlocks(eye, eye.getDirection(), range, FluidCollisionMode.NEVER, true);
        if (r != null && r.getHitPosition() != null) {
            return r.getHitPosition().toLocation(p.getWorld());
        }
        return eye.clone().add(eye.getDirection().multiply(range));
    }

    private Vector flat(Player p) {
        Vector v = p.getLocation().getDirection().setY(0);
        if (v.lengthSquared() < 0.0001) {
            return new Vector(0, 0, 1);
        }
        return v.normalize();
    }

    private void hurt(Player src, LivingEntity t, double dmg) {
        t.damage(dmg, src);
    }

    private void push(LivingEntity t, Vector from, double force, double up) {
        Vector v = t.getLocation().toVector().subtract(from);
        v.setY(0);
        if (v.lengthSquared() < 0.0001) {
            v = new Vector(0, 0, 1);
        }
        v.normalize().multiply(force);
        v.setY(up);
        t.setVelocity(v);
    }

    /**
     * Eklentinin efekti: ambient + parçacıksız imzayla verilir; maç bitince yalnızca bu imzalı efektler silinir.
     * Hedefin kendi (eklenti dışı) daha güçlü/uzun efekti varsa ona dokunulmaz.
     */
    private void effect(LivingEntity t, PotionEffectType type, int ticks, int amp) {
        int dur = Math.max(1, ticks);
        PotionEffect cur = t.getPotionEffect(type);
        if (cur != null && !PowerManager.isOurEffect(cur)
                && (cur.getAmplifier() > amp || (cur.getAmplifier() == amp && cur.getDuration() >= dur))) {
            return;
        }
        t.addPotionEffect(new PotionEffect(type, dur, amp, true, false, true));
    }

    /** Hedefi yerine bağlar: oyuncular hareket/etkileşim/saldırı yapamaz, mobların zekâsı kapanır. */
    private void root(LivingEntity t, int ticks) {
        mgr.freeze(t.getUniqueId(), ticks);
        effect(t, PotionEffectType.SLOWNESS, ticks, 6);
        t.setVelocity(new Vector(0, 0, 0));
        if (t instanceof Mob mob) {
            boolean wasAware = mob.isAware();
            mob.setAware(false);
            Bukkit.getScheduler().runTaskLater(plugin, () -> {
                if (!mob.isDead()) {
                    mob.setAware(wasAware);
                }
            }, ticks);
        }
    }

    private void heal(Player p, double amount) {
        var attr = p.getAttribute(Attribute.MAX_HEALTH);
        double max = attr == null ? 20 : attr.getValue();
        p.setHealth(Math.min(max, p.getHealth() + amount));
    }

    /** Geçici blok: sadece boş (hava) bloğa konur, içinde canlı varsa konmaz; süre sonunda silinir. */
    private boolean tempBlock(Block b, Material m, int ticks) {
        if (!b.getType().isAir()) {
            return false;
        }
        for (Entity en : b.getWorld().getNearbyEntities(BoundingBox.of(b))) {
            if (en instanceof LivingEntity) {
                return false;
            }
        }
        b.setType(m);
        mgr.addTemp(b, m);
        Bukkit.getScheduler().runTaskLater(plugin, () -> mgr.expireTemp(b), ticks);
        return true;
    }

    private void sound(Location l, Sound s, float vol, float pitch) {
        l.getWorld().playSound(l, s, vol, pitch);
    }

    private void fx(Location l, Particle pt, int n, double ox, double oy, double oz, double speed) {
        l.getWorld().spawnParticle(pt, l, n, ox, oy, oz, speed);
    }

    private void dust(Location l, int n, double spread, Color color, float size) {
        l.getWorld().spawnParticle(Particle.DUST, l, n, spread, spread, spread, 0, new Particle.DustOptions(color, size));
    }

    private void blocks(Location l, int n, Material m) {
        l.getWorld().spawnParticle(Particle.BLOCK, l, n, 0.4, 0.4, 0.4, 0, m.createBlockData());
    }

    private void ring(Location c, double r, Particle pt) {
        for (int i = 0; i < 32; i++) {
            double a = Math.PI * 2 * i / 32;
            fx(c.clone().add(Math.cos(a) * r, 0.2, Math.sin(a) * r), pt, 1, 0, 0, 0, 0);
        }
    }

    private void line(Location from, Location to, Particle pt) {
        Vector d = to.toVector().subtract(from.toVector());
        double len = d.length();
        if (len < 0.1) {
            return;
        }
        d.normalize();
        for (double i = 0; i < len; i += 0.5) {
            fx(from.clone().add(d.clone().multiply(i)), pt, 1, 0, 0, 0, 0);
        }
    }

    private void beam(Player p, Location end, Particle pt) {
        Location eye = p.getEyeLocation();
        Location start = eye.clone().add(eye.getDirection().multiply(0.6)).subtract(0, 0.25, 0);
        line(start, end, pt);
    }
}
