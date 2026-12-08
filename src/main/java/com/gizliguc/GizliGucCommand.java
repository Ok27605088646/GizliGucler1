package com.gizliguc;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class GizliGucCommand implements CommandExecutor, TabCompleter {

    private final GizliGucler plugin;

    public GizliGucCommand(GizliGucler plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("bilgi")) {
            openCatalog(sender);
            return true;
        }
        if (args.length == 0) {
            Util.msg(sender, "Kullanım: /gizliguc <baslat|bitir|durum|bilgi>");
            return true;
        }
        PowerManager mgr = plugin.manager();
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "baslat", "başlat" -> {
                if (!sender.hasPermission("gizliguc.admin")) {
                    Util.msg(sender, "&cBu komutu kullanma yetkin yok.");
                    return true;
                }
                String error = mgr.start();
                if (error != null) {
                    Util.msg(sender, "&c" + error);
                }
            }
            case "bitir" -> {
                if (!sender.hasPermission("gizliguc.admin")) {
                    Util.msg(sender, "&cBu komutu kullanma yetkin yok.");
                    return true;
                }
                if (!mgr.isActive() && !mgr.isStarting()) {
                    Util.msg(sender, "&cŞu an aktif bir maç yok.");
                    return true;
                }
                int removed = mgr.stop();
                org.bukkit.Bukkit.broadcast(Util.text(Util.PREFIX + "&6Maç bitti. &7" + removed
                        + " tılsım toplandı. Oyuncuların diğer eşyalarına dokunulmadı."));
            }
            case "durum" -> {
                if (!sender.hasPermission("gizliguc.admin")) {
                    Util.msg(sender, "&cBu komutu kullanma yetkin yok.");
                    return true;
                }
                Util.msg(sender, mgr.isActive()
                        ? "Maç aktif. Güç verilen oyuncu: &e" + mgr.assignedCount()
                                + "&7 | Fabric modlu oyuncu: &e" + plugin.bridge().moddedCount()
                        : (mgr.isStarting() ? "Maç başlatılıyor (oyuncular ışınlanıyor)." : "Maç aktif değil."));
            }
            case "bilgi" -> openCatalog(sender);
            default -> Util.msg(sender, "Kullanım: /gizliguc <baslat|bitir|durum|bilgi>");
        }
        return true;
    }

    private void openCatalog(CommandSender sender) {
        if (sender instanceof Player p) {
            plugin.menus().openCatalog(p);
        } else {
            Util.msg(sender, "Bu komut sadece oyuncular içindir.");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> out = new ArrayList<>();
        if (command.getName().equalsIgnoreCase("gizliguc") && args.length == 1) {
            for (String s : List.of("baslat", "bitir", "durum", "bilgi")) {
                if (s.startsWith(args[0].toLowerCase(Locale.ROOT))) {
                    out.add(s);
                }
            }
        }
        return out;
    }
}
