package com.gizliguc;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

public final class GizliGucler extends JavaPlugin {

    private TalismanItem talisman;
    private PowerManager manager;
    private AbilityService abilities;
    private MenuManager menus;
    private ModBridge bridge;

    @Override
    public void onEnable() {
        talisman = new TalismanItem(this);
        manager = new PowerManager(this);
        manager.load();
        bridge = new ModBridge(this);
        bridge.register();
        abilities = new AbilityService(this, manager);
        menus = new MenuManager(this);

        getServer().getPluginManager().registerEvents(menus, this);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);

        GizliGucCommand cmd = new GizliGucCommand(this);
        for (String name : new String[]{"gizliguc", "bilgi"}) {
            PluginCommand pc = getCommand(name);
            if (pc != null) {
                pc.setExecutor(cmd);
                pc.setTabCompleter(cmd);
            }
        }

        new BukkitRunnable() {
            @Override
            public void run() {
                manager.tick();
            }
        }.runTaskTimer(this, 20L, 20L);

        new BukkitRunnable() {
            @Override
            public void run() {
                manager.sample();
                abilities.autoUltimates();
            }
        }.runTaskTimer(this, 5L, 5L);

        getLogger().info("GizliGucler etkinleştirildi.");
    }

    @Override
    public void onDisable() {
        if (manager != null) {
            manager.shutdown();
        }
        if (bridge != null) {
            bridge.unregister();
        }
    }

    public TalismanItem talisman() {
        return talisman;
    }

    public PowerManager manager() {
        return manager;
    }

    public AbilityService abilities() {
        return abilities;
    }

    public MenuManager menus() {
        return menus;
    }

    public ModBridge bridge() {
        return bridge;
    }
}
