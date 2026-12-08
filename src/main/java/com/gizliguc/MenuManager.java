package com.gizliguc;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Tüm menüler vanilla envanter arayüzüdür. Menüdeki hiçbir eşya alınamaz/taşınamaz. */
public final class MenuManager implements Listener {

    public enum Type { CATALOG, DETAIL, PLAYER }

    public static final class MenuHolder implements InventoryHolder {
        public final Type type;
        public final Power power;
        private Inventory inventory;

        MenuHolder(Type type, Power power) {
            this.type = type;
            this.power = power;
        }

        void setInventory(Inventory inventory) {
            this.inventory = inventory;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    /** /bilgi: 27 slotluk menüde 12 güç (üst sıra 5, orta sıra 7). */
    private static final int[] CATALOG_SLOTS = {2, 3, 4, 5, 6, 10, 11, 12, 13, 14, 15, 16};
    private static final String[] KEY_LABELS = {"Z", "X", "G"};
    /** Detay sayfasında 3 normal yetenek (ultimate 16. slotta). */
    private static final int[] DETAIL_SKILL_SLOTS = {12, 13, 14};
    /** Oyuncu menüsünde 3 normal yetenek + ultimate. */
    private static final int[] PLAYER_SKILL_SLOTS = {10, 12, 14, 16};

    private final GizliGucler plugin;

    public MenuManager(GizliGucler plugin) {
        this.plugin = plugin;
    }

    private void fill(Inventory inv, Material pane) {
        ItemStack filler = Util.item(pane, " ", null);
        for (int i = 0; i < inv.getSize(); i++) {
            inv.setItem(i, filler);
        }
    }

    // ---------------------------------------------------------- /bilgi katalog

    public void openCatalog(Player p) {
        MenuHolder holder = new MenuHolder(Type.CATALOG, null);
        Inventory inv = Bukkit.createInventory(holder, 27, Util.text("&8Tılsım Kataloğu"));
        holder.setInventory(inv);
        fill(inv, Material.GRAY_STAINED_GLASS_PANE);

        PowerManager mgr = plugin.manager();
        Power own = mgr.isActive() ? mgr.getPower(p.getUniqueId()) : null;
        Power[] all = Power.values();
        for (int i = 0; i < all.length; i++) {
            Power pw = all[i];
            boolean mine = pw == own;
            List<String> lore = new ArrayList<>();
            lore.add("&7" + pw.tagline());
            lore.add("");
            lore.add("&8Pasif: " + pw.color() + pw.passiveName());
            lore.add("&8Yetenekler: &7" + pw.skill(0).name() + ", " + pw.skill(1).name() + ", " + pw.skill(2).name());
            lore.add("&8Ultimate: &7" + pw.skill(Power.ULT_SLOT).name());
            lore.add("");
            if (mine) {
                lore.add("&a&lBU SENİN GÜCÜN");
            }
            lore.add("&eTıkla: &fdetayları gör");
            String name = (mine ? "&a» " : "") + pw.color() + "&l" + pw.display() + (mine ? " &a(Senin gücün)" : "");
            ItemStack it = Util.item(pw.item(), name, lore);
            if (mine) {
                ItemMeta meta = it.getItemMeta();
                meta.setEnchantmentGlintOverride(true);
                it.setItemMeta(meta);
            }
            inv.setItem(CATALOG_SLOTS[i], it);
        }
        inv.setItem(22, Util.item(Material.BOOK, "&6Bilgi", List.of(
                "&7Bir tılsıma tıklayarak detaylarını görebilirsin.",
                "&7Buradan tılsım alınamaz ve güç kazanılmaz.")));
        p.openInventory(inv);
    }

    // ------------------------------------------------------------ detay sayfası

    private static String fmt(double d) {
        if (d == Math.floor(d)) {
            return String.valueOf((int) d);
        }
        return String.valueOf(d).replace('.', ',');
    }

    /** Her yeteneğin hasar, menzil, süre, bekleme ve enerji değerlerini açıkça yazar. */
    private List<String> statLines(Power.Skill s, boolean ult) {
        List<String> l = new ArrayList<>();
        l.add(s.damage() > 0 ? "&cHasar: &f" + fmt(s.damage()) + " &7(" + fmt(s.damage() / 2) + " kalp)" : "&cHasar: &7yok");
        if (s.heal() > 0) {
            l.add("&aİyileşme: &f" + fmt(s.heal()) + " &7(" + fmt(s.heal() / 2) + " kalp)");
        }
        l.add(s.range() > 0 ? "&bMenzil/Alan: &f" + fmt(s.range()) + " blok" : "&bMenzil/Alan: &7kendi üzerinde");
        l.add(s.duration() > 0 ? "&bSüre: &f" + fmt(s.duration()) + " sn" : "&bSüre: &7anlık");
        if (ult) {
            l.add("&dEnerji maliyeti: &f" + s.energy() + " &7(zamanla ve vurdukça dolar)");
        } else {
            l.add("&eBekleme: &f" + s.cooldown() + " sn");
        }
        return l;
    }

    private ItemStack skillItem(Power.Skill s, boolean ult, String prefix, String key) {
        List<String> lore = new ArrayList<>();
        lore.add("&7" + s.desc());
        lore.add("");
        lore.addAll(statLines(s, ult));
        lore.add("");
        if (ult) {
            lore.add("&eKullanım: &fOTOMATİK");
            lore.add("&8Enerji 100 olunca, menzilde rakip varken kendiliğinden devreye girer.");
        } else {
            lore.add("&eKullanım: &f" + key + " tuşu &7(Fabric modu)");
            lore.add("&8veya tılsıma sağ tık, menüden tıkla.");
        }
        return Util.item(s.icon(), prefix + "&f" + s.name(), lore);
    }

    public void openDetail(Player p, Power pw) {
        MenuHolder holder = new MenuHolder(Type.DETAIL, pw);
        Inventory inv = Bukkit.createInventory(holder, 27, Util.text("&8Güç: " + pw.colored()));
        holder.setInventory(inv);
        fill(inv, Material.BLACK_STAINED_GLASS_PANE);

        inv.setItem(4, Util.item(pw.item(), pw.color() + "&l" + pw.display(), List.of(
                "&7" + pw.tagline(),
                "",
                "&8Her güç yalnızca bir oyuncuya verilir.")));
        inv.setItem(10, Util.item(Material.EXPERIENCE_BOTTLE, "&aPasif: " + pw.color() + pw.passiveName(), List.of(
                "&7" + pw.passiveDesc(),
                "",
                "&bSüre: &7her zaman otomatik aktif")));
        for (int i = 0; i < Power.NORMAL_SKILLS; i++) {
            inv.setItem(DETAIL_SKILL_SLOTS[i], skillItem(pw.skill(i), false, "&bYetenek " + (i + 1) + ": ", KEY_LABELS[i]));
        }
        inv.setItem(16, skillItem(pw.skill(Power.ULT_SLOT), true, "&dUltimate: ", ""));
        inv.setItem(22, Util.item(Material.ARROW, "&eGeri dön", List.of("&7Tılsım kataloğuna döner.")));
        p.openInventory(inv);
    }

    // -------------------------------------------------------- oyuncu yetenek menüsü

    public void openPlayerMenu(Player p, Power pw) {
        MenuHolder holder = new MenuHolder(Type.PLAYER, pw);
        Inventory inv = Bukkit.createInventory(holder, 27, Util.text("&8Güç Menüsü: " + pw.colored()));
        holder.setInventory(inv);
        fill(inv, Material.BLACK_STAINED_GLASS_PANE);

        UUID id = p.getUniqueId();
        PowerManager mgr = plugin.manager();

        inv.setItem(4, Util.item(pw.item(), pw.color() + "&l" + pw.display(), List.of(
                "&7" + pw.tagline(),
                "",
                "&aPasif: " + pw.color() + pw.passiveName(),
                "&7" + pw.passiveDesc())));

        for (int i = 0; i < Power.NORMAL_SKILLS; i++) {
            Power.Skill s = pw.skill(i);
            long left = mgr.cooldownLeftMillis(id, i);
            List<String> lore = new ArrayList<>();
            lore.add("&7" + s.desc());
            lore.add("");
            lore.addAll(statLines(s, false));
            lore.add("");
            lore.add("&eTuş: &f" + KEY_LABELS[i] + " &7(Fabric modu)");
            lore.add(left > 0 ? "&cHazır değil: " + ((left + 999) / 1000) + " sn" : "&aHazır! &7Tıkla ve kullan");
            inv.setItem(PLAYER_SKILL_SLOTS[i], Util.item(s.icon(), pw.color() + "&l" + s.name(), lore));
        }

        Power.Skill ult = pw.skill(Power.ULT_SLOT);
        int energy = mgr.energy(id);
        List<String> ultLore = new ArrayList<>();
        ultLore.add("&7" + ult.desc());
        ultLore.add("");
        ultLore.addAll(statLines(ult, true));
        ultLore.add("");
        ultLore.add("&eEnerjin: &f" + energy + "&7/&f" + ult.energy());
        ultLore.add("&eKullanım: &fOTOMATİK &7(tıklanamaz)");
        ultLore.add(energy >= ult.energy() ? "&a&lHAZIR! &7Menzilde rakip olunca devreye girer" : "&cEnerji yetersiz");
        ItemStack ultItem = Util.item(ult.icon(), "&d&l" + ult.name() + " &7(Ultimate)", ultLore);
        if (energy >= ult.energy()) {
            ItemMeta m = ultItem.getItemMeta();
            m.setEnchantmentGlintOverride(true);
            ultItem.setItemMeta(m);
        }
        inv.setItem(PLAYER_SKILL_SLOTS[Power.ULT_SLOT], ultItem);

        inv.setItem(22, Util.item(Material.EXPERIENCE_BOTTLE, "&eUltimate enerjisi: &f" + energy + "&7/&f" + ult.energy(),
                List.of("&7Zamanla (+" + PowerManager.ENERGY_PER_SEC + "/sn) ve düşmana vurdukça (+" + PowerManager.ENERGY_PER_HIT + ") dolar.")));
        p.openInventory(inv);
    }

    // ------------------------------------------------------------ tıklama

    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder(false) instanceof MenuHolder holder)) {
            return;
        }
        e.setCancelled(true); // menüdeki hiçbir şey alınamaz, taşınamaz, sürüklenemez
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        if (e.getClickedInventory() == null || e.getClickedInventory() != e.getInventory()) {
            return;
        }
        int slot = e.getSlot();

        switch (holder.type) {
            case CATALOG -> {
                for (int i = 0; i < CATALOG_SLOTS.length; i++) {
                    if (CATALOG_SLOTS[i] == slot) {
                        p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f);
                        openDetail(p, Power.values()[i]);
                        return;
                    }
                }
            }
            case DETAIL -> {
                if (slot == 22) {
                    p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.6f, 1f);
                    openCatalog(p);
                }
            }
            case PLAYER -> {
                int ability = -1;
                for (int i = 0; i < PLAYER_SKILL_SLOTS.length; i++) {
                    if (PLAYER_SKILL_SLOTS[i] == slot) {
                        ability = i;
                    }
                }
                if (ability < 0) {
                    return;
                }
                if (ability == Power.ULT_SLOT) {
                    p.sendActionBar(Util.text("&dUltimate otomatiktir: enerji dolunca ve menzilde rakip olunca kendiliğinden çalışır."));
                    return;
                }
                Power own = plugin.manager().getPower(p.getUniqueId());
                if (!plugin.manager().isActive() || own == null || own != holder.power) {
                    p.closeInventory();
                    return;
                }
                final int chosen = ability;
                Bukkit.getScheduler().runTask(plugin, () -> {
                    p.closeInventory();
                    plugin.abilities().use(p, chosen);
                });
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getInventory().getHolder(false) instanceof MenuHolder) {
            e.setCancelled(true);
        }
    }
}
