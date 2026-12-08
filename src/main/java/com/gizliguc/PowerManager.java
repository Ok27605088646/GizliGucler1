package com.gizliguc;

import net.kyori.adventure.title.Title;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.util.Vector;

import java.io.File;
import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Maç durumu: güç atamaları, bekleme süreleri, enerji, dondurma, geçici bloklar, kalıcı kayıt. */
public final class PowerManager {

    public static final int MAX_PLAYERS = 12;
    public static final int ULT_COST = 100;
    public static final int ENERGY_PER_SEC = 2;
    public static final int ENERGY_PER_HIT = 8;
    /** Konum geçmişinde tutulan en uzun süre (ms); Zaman Sıçraması en fazla 5 sn geri gider. */
    public static final long REWIND_MILLIS = 5000L;
    private static final int AUTOSAVE_SECONDS = 30;

    private final GizliGucler plugin;
    private final Map<UUID, Power> assigned = new LinkedHashMap<>();
    private final Cooldowns cooldowns = new Cooldowns();
    private final Map<UUID, Integer> energy = new HashMap<>();
    private final Map<UUID, Long> frozen = new HashMap<>();
    private final Map<UUID, TimedHistory<Location>> history = new HashMap<>();
    /** Yetenekle koyduğumuz geçici bloklar ve koyulan malzeme (silerken yalnızca bu malzeme silinir). */
    private final Map<Block, Material> tempBlocks = new HashMap<>();
    private boolean active;
    private boolean starting;
    private boolean cancelStart;
    private int autosaveCounter;

    public PowerManager(GizliGucler plugin) {
        this.plugin = plugin;
    }

    // ------------------------------------------------------------------ durum

    public boolean isActive() {
        return active;
    }

    public boolean isStarting() {
        return starting;
    }

    public Power getPower(UUID id) {
        return assigned.get(id);
    }

    public int assignedCount() {
        return assigned.size();
    }

    /** Bu efekt eklentinin koyduğu efekt mi? (ambient + parçacıksız imza; oyuncuya ait efektlerden ayırt eder) */
    public static boolean isOurEffect(PotionEffect e) {
        return e.isAmbient() && !e.hasParticles();
    }

    /** Yalnızca eklentinin koyduğu efektleri siler; oyuncunun kendi efektlerine dokunmaz. */
    public static void clearOurEffects(Player p) {
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) {
            if (isOurEffect(e)) {
                p.removePotionEffect(e.getType());
            }
        }
    }

    // ------------------------------------------------------------- başlatma

    /**
     * Maçı başlatır. Hata varsa mesajını, başarılıysa null döndürür.
     * Sıra: doğrulama -> daire planı (güvenli zemin, asenkron chunk) -> ışınlama -> güç dağıtımı -> tılsımlar.
     */
    public String start() {
        if (active) {
            return "Maç zaten başlamış. Önce /gizliguc bitir yaz.";
        }
        if (starting) {
            return "Maç zaten başlatılıyor, oyuncular ışınlanıyor. Biraz bekle.";
        }
        List<Player> players = new ArrayList<>(Bukkit.getOnlinePlayers());
        if (players.isEmpty()) {
            return "Çevrimiçi oyuncu yok.";
        }
        if (players.size() > MAX_PLAYERS) {
            return "Maç en fazla " + MAX_PLAYERS + " oyuncu ile başlatılabilir. Şu an " + players.size() + " oyuncu var.";
        }
        World world = Bukkit.getWorlds().get(0);
        if (world.getEnvironment() != World.Environment.NORMAL) {
            return "Ana dünya Overworld değil; daire ışınlaması yapılamıyor.";
        }

        starting = true;
        cancelStart = false;
        Bukkit.broadcast(Util.text(Util.PREFIX + "&6Maç hazırlanıyor... &7Oyuncular spawn'dan en az "
                + (int) SafeSpot.MIN_DISTANCE + " blok uzağa, daire şeklinde ışınlanacak."));
        SafeSpot.planCircle(plugin, world, players.size(), new Random(), plan -> onPlanReady(players, plan));
        return null;
    }

    private void onPlanReady(List<Player> players, SafeSpot.Plan plan) {
        if (cancelStart) {
            starting = false;
            return;
        }
        if (plan.error() != null) {
            starting = false;
            Bukkit.broadcast(Util.text(Util.PREFIX + "&cMaç başlatılamadı: " + plan.error()));
            return;
        }
        List<Player> online = new ArrayList<>();
        for (Player p : players) {
            if (p.isOnline()) {
                online.add(p);
            }
        }
        if (online.isEmpty()) {
            starting = false;
            return;
        }
        Collections.shuffle(online);

        List<CompletableFuture<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < online.size(); i++) {
            Player p = online.get(i);
            Location spot = plan.spots().get(i);
            p.leaveVehicle();
            p.setFallDistance(0);
            p.setVelocity(new Vector(0, 0, 0));
            results.add(p.teleportAsync(spot));
        }
        CompletableFuture.allOf(results.toArray(new CompletableFuture[0])).whenComplete((v, ex) ->
                Bukkit.getScheduler().runTask(plugin, () -> onTeleported(online, results, ex)));
    }

    private void onTeleported(List<Player> online, List<CompletableFuture<Boolean>> results, Throwable error) {
        starting = false;
        if (cancelStart) {
            return;
        }
        boolean failed = error != null;
        if (!failed) {
            for (CompletableFuture<Boolean> r : results) {
                if (!Boolean.TRUE.equals(r.getNow(Boolean.FALSE))) {
                    failed = true;
                }
            }
        }
        if (failed) {
            Bukkit.broadcast(Util.text(Util.PREFIX + "&cIşınlama başarısız oldu, maç başlatılmadı. Tekrar dene."));
            return;
        }
        List<Player> stillOnline = new ArrayList<>();
        for (Player p : online) {
            if (p.isOnline()) {
                stillOnline.add(p);
            }
        }
        if (stillOnline.isEmpty()) {
            return;
        }
        beginMatch(stillOnline);
    }

    /** Işınlama bittikten sonra: güçleri rastgele dağıt, tılsımları ver. */
    private void beginMatch(List<Player> players) {
        List<UUID> ids = new ArrayList<>();
        for (Player p : players) {
            ids.add(p.getUniqueId());
        }
        Map<UUID, Power> result = PowerAssigner.assign(ids, List.of(Power.values()), new Random());

        assigned.clear();
        assigned.putAll(result);
        cooldowns.clear();
        energy.clear();
        frozen.clear();
        history.clear();
        active = true;
        save();

        Bukkit.broadcast(Util.text(Util.PREFIX + "&6Maç başladı! &7Herkese gizli bir güç verildi. Katalog için &e/bilgi"));
        for (Player p : players) {
            Power power = assigned.get(p.getUniqueId());
            plugin.talisman().give(p, power);
            p.showTitle(Title.title(
                    Util.text(power.color() + "&l" + power.display()),
                    Util.text("&7Gizli gücün bu! Z/X/G veya tılsımına sağ tık."),
                    Title.Times.times(Duration.ofMillis(300), Duration.ofSeconds(3), Duration.ofMillis(600))));
            Util.msg(p, "Gücün: " + power.colored() + "&7 - " + power.tagline());
            Util.msg(p, "&8Diğer oyuncuların güçleri gizlidir. Sen de kimseye söyleme!");
            plugin.bridge().sendState(p);
            plugin.bridge().noticeIfNoMod(p);
        }
    }

    // --------------------------------------------------------------- bitirme

    /**
     * Maçı bitirir. SADECE tılsımlar ve eklentinin koyduğu efektler/bloklar temizlenir; oyuncuların diğer eşyalarına
     * ve kendi efektlerine dokunulmaz. Geriye toplanan tılsım sayısı döner.
     */
    public int stop() {
        if (starting) {
            cancelStart = true;
            starting = false;
        }
        int removed = 0;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof MenuManager.MenuHolder h
                    && h.type == MenuManager.Type.PLAYER) {
                p.closeInventory();
            }
            removed += plugin.talisman().removeAll(p);
            clearOurEffects(p);
        }
        active = false;
        assigned.clear();
        cooldowns.clear();
        energy.clear();
        frozen.clear();
        history.clear();
        revertTempBlocks();
        save();
        for (Player p : Bukkit.getOnlinePlayers()) {
            plugin.bridge().sendState(p);
        }
        return removed;
    }

    public void shutdown() {
        revertTempBlocks();
        save();
    }

    /**
     * Oyuncu girince / yeniden doğunca: maç yoksa veya gücü yoksa tılsım ve eklenti efektleri temizlenir,
     * gücü varsa tılsım 9. slota geri sabitlenir.
     */
    public void onJoin(Player p) {
        Power power = active ? assigned.get(p.getUniqueId()) : null;
        if (power == null) {
            plugin.talisman().removeAll(p);
            clearOurEffects(p);
            return;
        }
        plugin.talisman().enforce(p, power);
    }

    public void onDeath(UUID id) {
        energy.put(id, 0);
        history.remove(id);
        frozen.remove(id);
    }

    // ------------------------------------------------------------ döngüler

    /** Her 5 tickte (0,25 sn) konum örneği alır; Zaman Sıçraması buradan okur. */
    public void sample() {
        if (!active) {
            return;
        }
        long now = System.currentTimeMillis();
        for (UUID id : assigned.keySet()) {
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline() || p.isDead()) {
                continue;
            }
            history.computeIfAbsent(id, k -> new TimedHistory<>(REWIND_MILLIS + 3000L))
                    .add(now, p.getLocation().clone());
        }
    }

    /** Saniyede bir: pasifler, enerji, tılsım sabitleme, action bar, mod durumu, otomatik kayıt. */
    public void tick() {
        if (!active) {
            return;
        }
        long now = System.currentTimeMillis();
        frozen.values().removeIf(until -> until <= now);

        for (Map.Entry<UUID, Power> en : assigned.entrySet()) {
            UUID id = en.getKey();
            Player p = Bukkit.getPlayer(id);
            if (p == null || !p.isOnline() || p.isDead()) {
                continue;
            }
            Power power = en.getValue();

            plugin.talisman().enforce(p, power);

            for (Power.PassiveEffect pe : power.effects()) {
                PotionEffect cur = p.getPotionEffect(pe.type());
                // Oyuncunun kendi efekti varsa dokunma; kendi (eklenti) efektimiz daha güçlüyse de dokunma.
                if (cur != null && (!isOurEffect(cur) || cur.getAmplifier() > pe.amplifier())) {
                    continue;
                }
                p.addPotionEffect(new PotionEffect(pe.type(), 120, pe.amplifier(), true, false, true));
            }

            int e = Math.min(ULT_COST, energy.getOrDefault(id, 0) + ENERGY_PER_SEC);
            energy.put(id, e);

            String bar = e >= ULT_COST
                    ? power.colored() + " &8| &a&lULTIMATE HAZIR - rakip yaklaşınca otomatik"
                    : power.colored() + " &8| &fUltimate: &e%" + e;
            p.sendActionBar(Util.text(bar));
        }
        plugin.bridge().broadcastStates();

        if (++autosaveCounter >= AUTOSAVE_SECONDS) {
            autosaveCounter = 0;
            save();
        }
    }

    // ------------------------------------------------------- enerji / bekleme

    public int energy(UUID id) {
        return energy.getOrDefault(id, 0);
    }

    public void setEnergy(UUID id, int value) {
        energy.put(id, Math.max(0, Math.min(ULT_COST, value)));
    }

    public void addEnergy(UUID id, int amount) {
        setEnergy(id, energy(id) + amount);
    }

    public long cooldownLeftMillis(UUID id, int slot) {
        return cooldowns.left(id + ":" + slot, System.currentTimeMillis());
    }

    public void setCooldown(UUID id, int slot, int seconds) {
        cooldowns.set(id + ":" + slot, System.currentTimeMillis(), seconds * 1000L);
    }

    // -------------------------------------------------------------- dondurma

    public void freeze(UUID id, int ticks) {
        frozen.put(id, System.currentTimeMillis() + ticks * 50L);
    }

    public boolean isFrozen(UUID id) {
        Long until = frozen.get(id);
        return until != null && until > System.currentTimeMillis();
    }

    public boolean hasFrozen() {
        return !frozen.isEmpty();
    }

    // --------------------------------------------------------------- zaman

    /** Tam millisAgo (Zaman Sıçraması: 5 sn) veya en fazla 0,25 sn daha önceki konum; geçmiş yeterli değilse null. */
    public Location pastLocation(UUID id, long millisAgo) {
        TimedHistory<Location> h = history.get(id);
        if (h == null) {
            return null;
        }
        Location loc = h.find(System.currentTimeMillis(), millisAgo);
        return loc == null ? null : loc.clone();
    }

    // --------------------------------------------------------- geçici bloklar

    public void addTemp(Block b, Material placed) {
        tempBlocks.put(b, placed);
    }

    /** Oyuncu kırdı/yok oldu: takipten çıkar (blok silinmez). */
    public boolean removeTemp(Block b) {
        return tempBlocks.remove(b) != null;
    }

    public boolean isTemp(Block b) {
        return tempBlocks.containsKey(b);
    }

    public boolean hasTemp() {
        return !tempBlocks.isEmpty();
    }

    /** Süre doldu: yalnızca hâlâ bizim koyduğumuz blok yerindeyse siler; başkasının bloğuna dokunmaz. */
    public void expireTemp(Block b) {
        Material placed = tempBlocks.remove(b);
        if (placed != null && b.getType() == placed) {
            b.setType(Material.AIR);
        }
    }

    private void revertTempBlocks() {
        for (Map.Entry<Block, Material> en : new ArrayList<>(tempBlocks.entrySet())) {
            if (en.getKey().getType() == en.getValue()) {
                en.getKey().setType(Material.AIR);
            }
        }
        tempBlocks.clear();
    }

    // ------------------------------------------------------------ kayıt

    private File dataFile() {
        return new File(plugin.getDataFolder(), "data.yml");
    }

    /** Atomik kayıt: önce geçici dosyaya yazılır, eski dosya .bak olarak saklanır, sonra yerine taşınır. */
    public void save() {
        try {
            File dir = plugin.getDataFolder();
            dir.mkdirs();
            YamlConfiguration cfg = new YamlConfiguration();
            cfg.set("active", active);
            long now = System.currentTimeMillis();
            for (Map.Entry<UUID, Power> en : assigned.entrySet()) {
                cfg.set("powers." + en.getKey(), en.getValue().name());
            }
            for (Map.Entry<UUID, Integer> en : energy.entrySet()) {
                if (assigned.containsKey(en.getKey())) {
                    cfg.set("energy." + en.getKey(), en.getValue());
                }
            }
            for (Map.Entry<String, Long> en : cooldowns.snapshot(now).entrySet()) {
                String[] parts = en.getKey().split(":");
                if (parts.length == 2) {
                    cfg.set("cooldowns." + parts[0] + "." + parts[1], en.getValue());
                }
            }
            File target = dataFile();
            File tmp = new File(dir, "data.yml.tmp");
            cfg.save(tmp);
            if (target.exists()) {
                Files.copy(target.toPath(), new File(dir, "data.yml.bak").toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
            try {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException ex) {
            plugin.getLogger().warning("data.yml kaydedilemedi: " + ex.getMessage());
        }
    }

    public void load() {
        File f = dataFile();
        if (!f.exists()) {
            return;
        }
        YamlConfiguration cfg = new YamlConfiguration();
        try {
            cfg.load(f);
        } catch (IOException | InvalidConfigurationException ex) {
            // Bozuk dosyayı ezmeden yedekle; yedekten (.bak) kurtarmayı dene.
            File corrupt = new File(f.getParentFile(), "data.yml.corrupt-" + System.currentTimeMillis());
            try {
                Files.copy(f.toPath(), corrupt.toPath(), StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException ignored) {
                // yedek alınamadı
            }
            plugin.getLogger().severe("data.yml okunamadı (" + ex.getMessage() + "). Bozuk dosya " + corrupt.getName()
                    + " olarak saklandı; data.yml.bak deneniyor.");
            cfg = new YamlConfiguration();
            File bak = new File(f.getParentFile(), "data.yml.bak");
            try {
                if (bak.exists()) {
                    cfg.load(bak);
                }
            } catch (IOException | InvalidConfigurationException ex2) {
                plugin.getLogger().severe("data.yml.bak da okunamadı; maç verisi sıfırlandı.");
                cfg = new YamlConfiguration();
            }
        }

        active = cfg.getBoolean("active", false);
        ConfigurationSection sec = cfg.getConfigurationSection("powers");
        if (sec != null) {
            for (String key : sec.getKeys(false)) {
                try {
                    assigned.put(UUID.fromString(key), Power.valueOf(sec.getString(key, "")));
                } catch (IllegalArgumentException ignored) {
                    // bozuk satırı atla
                }
            }
        }
        if (assigned.isEmpty()) {
            active = false;
            return;
        }
        ConfigurationSection en = cfg.getConfigurationSection("energy");
        if (en != null) {
            for (String key : en.getKeys(false)) {
                try {
                    energy.put(UUID.fromString(key), Math.max(0, Math.min(ULT_COST, en.getInt(key))));
                } catch (IllegalArgumentException ignored) {
                    // bozuk satırı atla
                }
            }
        }
        ConfigurationSection cd = cfg.getConfigurationSection("cooldowns");
        if (cd != null) {
            long now = System.currentTimeMillis();
            for (String uuid : cd.getKeys(false)) {
                ConfigurationSection slots = cd.getConfigurationSection(uuid);
                if (slots == null) {
                    continue;
                }
                for (String slot : slots.getKeys(false)) {
                    cooldowns.restore(uuid + ":" + slot, slots.getLong(slot), now);
                }
            }
        }
    }
}
