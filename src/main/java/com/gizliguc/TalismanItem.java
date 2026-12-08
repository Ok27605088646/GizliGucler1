package com.gizliguc;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Tılsım eşyası. Kimlik PersistentDataContainer içinde tutulur; ismi/lore'u
 * değiştirerek sahte tılsım yapmak mümkün değildir.
 */
public final class TalismanItem {

    /** Tılsım her zaman 9. hotbar slotundadır (indeks 8). */
    public static final int SLOT = 8;

    private final NamespacedKey powerKey;
    private final NamespacedKey ownerKey;

    public TalismanItem(Plugin plugin) {
        this.powerKey = new NamespacedKey(plugin, "talisman_power");
        this.ownerKey = new NamespacedKey(plugin, "talisman_owner");
    }

    public ItemStack create(Power power, UUID owner) {
        ItemStack stack = new ItemStack(power.item());
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(Util.text(power.color() + "&l" + power.display() + " Tılsımı"));
        meta.lore(Util.texts(List.of(
                "&7" + power.tagline(),
                "",
                "&8Pasif: " + power.color() + power.passiveName(),
                "",
                "&eSağ tık: &fGüç menüsünü aç",
                "&8Bu tılsım yalnızca sana aittir.")));
        meta.setEnchantmentGlintOverride(true);
        meta.setMaxStackSize(1);
        PersistentDataContainer pdc = meta.getPersistentDataContainer();
        pdc.set(powerKey, PersistentDataType.STRING, power.name());
        pdc.set(ownerKey, PersistentDataType.STRING, owner.toString());
        stack.setItemMeta(meta);
        return stack;
    }

    public boolean isTalismanItem(ItemStack stack) {
        if (stack == null || !stack.hasItemMeta()) {
            return false;
        }
        return stack.getItemMeta().getPersistentDataContainer().has(powerKey, PersistentDataType.STRING);
    }

    public Power getPower(ItemStack stack) {
        if (!isTalismanItem(stack)) {
            return null;
        }
        String raw = stack.getItemMeta().getPersistentDataContainer().get(powerKey, PersistentDataType.STRING);
        try {
            return raw == null ? null : Power.valueOf(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    public UUID getOwner(ItemStack stack) {
        if (!isTalismanItem(stack)) {
            return null;
        }
        String raw = stack.getItemMeta().getPersistentDataContainer().get(ownerKey, PersistentDataType.STRING);
        try {
            return raw == null ? null : UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            return null;
        }
    }

    /** Tılsım gerçekten bu oyuncuya ait ve maçtaki ataması ile uyuşuyor mu? */
    public boolean isValidFor(ItemStack stack, Player player, PowerManager manager) {
        if (!manager.isActive() || !isTalismanItem(stack)) {
            return false;
        }
        UUID owner = getOwner(stack);
        Power power = getPower(stack);
        return owner != null && power != null
                && owner.equals(player.getUniqueId())
                && manager.getPower(owner) == power;
    }

    public boolean has(Player player) {
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isTalismanItem(inv.getItem(i))) {
                return true;
            }
        }
        return false;
    }

    /** Oyuncunun envanterindeki (ve imlecindeki) tüm tılsımları siler; başka eşyaya dokunmaz. */
    public int removeAll(Player player) {
        int removed = 0;
        PlayerInventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            if (isTalismanItem(inv.getItem(i))) {
                inv.setItem(i, null);
                removed++;
            }
        }
        if (isTalismanItem(player.getItemOnCursor())) {
            player.setItemOnCursor(null);
            removed++;
        }
        return removed;
    }

    /** Oyuncuya kendi tılsımını verir (eskileri silinir), 9. slota sabitler. */
    public void give(Player player, Power power) {
        removeAll(player);
        PlayerInventory inv = player.getInventory();
        ItemStack old = inv.getItem(SLOT);
        inv.setItem(SLOT, create(power, player.getUniqueId()));
        if (old != null && !old.getType().isAir()) {
            Map<Integer, ItemStack> left = inv.addItem(old);
            for (ItemStack rest : left.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), rest);
            }
        }
    }

    /**
     * Tılsımın doğru yerde ve doğru sahipte olduğunu garanti eder: 9. slotta yoksa,
     * başka yerde kopyası varsa ya da başkasının tılsımıysa envanteri düzeltir.
     */
    public void enforce(Player player, Power power) {
        PlayerInventory inv = player.getInventory();
        boolean stray = isTalismanItem(player.getItemOnCursor());
        for (int i = 0; i < inv.getSize(); i++) {
            if (i != SLOT && isTalismanItem(inv.getItem(i))) {
                stray = true;
            }
        }
        ItemStack slot = inv.getItem(SLOT);
        boolean ok = isTalismanItem(slot)
                && player.getUniqueId().equals(getOwner(slot))
                && getPower(slot) == power;
        if (!ok || stray) {
            give(player, power);
        }
    }
}
