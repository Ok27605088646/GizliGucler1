package com.gizliguc;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.ArrayList;
import java.util.List;

/** Küçük yardımcı fonksiyonlar: renkli metin, eşya oluşturma, mesaj. */
public final class Util {

    public static final String PREFIX = "&8[&6GizliGüçler&8] &7";
    private static final LegacyComponentSerializer LEGACY = LegacyComponentSerializer.legacyAmpersand();

    private Util() {
    }

    public static Component text(String legacy) {
        return LEGACY.deserialize(legacy).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    public static List<Component> texts(List<String> lines) {
        List<Component> out = new ArrayList<>();
        for (String line : lines) {
            out.add(text(line));
        }
        return out;
    }

    public static ItemStack item(Material material, String name, List<String> lore) {
        ItemStack stack = new ItemStack(material);
        ItemMeta meta = stack.getItemMeta();
        meta.displayName(text(name));
        if (lore != null && !lore.isEmpty()) {
            meta.lore(texts(lore));
        }
        stack.setItemMeta(meta);
        return stack;
    }

    public static void msg(CommandSender target, String message) {
        target.sendMessage(text(PREFIX + message));
    }
}
