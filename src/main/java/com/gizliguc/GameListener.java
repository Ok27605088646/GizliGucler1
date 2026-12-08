package com.gizliguc;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerArmorStandManipulateEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.event.player.PlayerSwapHandItemsEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.UUID;

/** Tılsım kuralları, pasif bağışıklıklar, ölüm/giriş yönetimi, dondurma. */
public final class GameListener implements Listener {

    private final GizliGucler plugin;
    private final PowerManager mgr;
    private final TalismanItem tal;
    private final MenuManager menus;

    public GameListener(GizliGucler plugin) {
        this.plugin = plugin;
        this.mgr = plugin.manager();
        this.tal = plugin.talisman();
        this.menus = plugin.menus();
    }

    // ------------------------------------------------------- tılsım kullanımı

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        if (mgr.isFrozen(p.getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        ItemStack item = e.getItem();
        if (!tal.isTalismanItem(item)) {
            return;
        }
        // Vanilla eşya kullanımı her zaman iptal
        e.setUseItemInHand(Event.Result.DENY);
        e.setUseInteractedBlock(Event.Result.DENY);
        e.setCancelled(true);

        if (e.getHand() != EquipmentSlot.HAND) {
            return;
        }
        Action a = e.getAction();
        if (a != Action.RIGHT_CLICK_AIR && a != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (!tal.isValidFor(item, p, mgr)) {
            p.getInventory().setItemInMainHand(null);
            Util.msg(p, "&cGeçersiz veya sana ait olmayan tılsım silindi.");
            return;
        }
        menus.openPlayerMenu(p, mgr.getPower(p.getUniqueId()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteractEntity(PlayerInteractEntityEvent e) {
        ItemStack item = e.getPlayer().getInventory().getItem(e.getHand());
        if (tal.isTalismanItem(item) || mgr.isFrozen(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlace(BlockPlaceEvent e) {
        if (tal.isTalismanItem(e.getItemInHand()) || mgr.isFrozen(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onDrop(PlayerDropItemEvent e) {
        if (tal.isTalismanItem(e.getItemDrop().getItemStack())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (tal.isTalismanItem(e.getMainHandItem()) || tal.isTalismanItem(e.getOffHandItem())) {
            e.setCancelled(true);
        }
    }

    /**
     * Tılsım 9. slota sabittir: hiçbir envanterde taşınamaz, yer değiştirilemez, sandığa/başka
     * envantere konamaz, atılamaz, başka oyuncuya aktarılamaz.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) {
            return;
        }
        Inventory top = e.getView().getTopInventory();
        if (top.getHolder(false) instanceof MenuManager.MenuHolder) {
            return; // menüleri MenuManager yönetir
        }
        boolean involves = tal.isTalismanItem(e.getCurrentItem()) || tal.isTalismanItem(e.getCursor());
        if (!involves && e.getClick() == ClickType.NUMBER_KEY) {
            int b = e.getHotbarButton();
            if (b >= 0) {
                involves = tal.isTalismanItem(p.getInventory().getItem(b));
            }
        }
        if (!involves && e.getClick() == ClickType.SWAP_OFFHAND) {
            involves = tal.isTalismanItem(p.getInventory().getItemInOffHand());
        }
        if (involves) {
            e.setCancelled(true);
        }
    }

    /** Yaratıcı mod envanteri: tılsım silinemez, taşınamaz, kopyalanamaz. */
    @EventHandler(priority = EventPriority.HIGH)
    public void onCreativeClick(InventoryCreativeEvent e) {
        if (tal.isTalismanItem(e.getCurrentItem()) || tal.isTalismanItem(e.getCursor())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onArmorStand(PlayerArmorStandManipulateEvent e) {
        if (tal.isTalismanItem(e.getPlayerItem()) || tal.isTalismanItem(e.getArmorStandItem())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDrag(InventoryDragEvent e) {
        if (e.getView().getTopInventory().getHolder(false) instanceof MenuManager.MenuHolder) {
            return;
        }
        if (tal.isTalismanItem(e.getOldCursor())) {
            e.setCancelled(true);
        }
    }

    // ------------------------------------------------------- ölüm / giriş

    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        UUID id = e.getEntity().getUniqueId();
        if (!mgr.isActive() || mgr.getPower(id) == null) {
            return;
        }
        // Güç değişmez; tılsım yere düşmez, yeniden doğunca geri gelir.
        e.getDrops().removeIf(tal::isTalismanItem);
        mgr.onDeath(id);
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        Player p = e.getPlayer();
        Bukkit.getScheduler().runTaskLater(plugin, () -> mgr.onJoin(p), 2L);
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        Player p = e.getPlayer();
        // Gücü ve tılsımı korunur: atama data.yml'de, tılsım oyuncu verisinde durur.
        Bukkit.getScheduler().runTaskLater(plugin, () -> {
            mgr.onJoin(p);
            plugin.bridge().sendState(p);
            if (mgr.isActive() && mgr.getPower(p.getUniqueId()) == null) {
                Util.msg(p, "&7Maç başlamış, bu maçta senin için boş güç ayrılmadı.");
            }
        }, 5L);
        plugin.bridge().scheduleNotice(p);
    }

    // ------------------------------------------------------- hasar / pasifler

    @EventHandler(ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p) || !mgr.isActive()) {
            return;
        }
        Power pw = mgr.getPower(p.getUniqueId());
        if (pw == null) {
            return;
        }
        switch (e.getCause()) {
            case FALL -> {
                if (pw == Power.RUZGAR) {
                    e.setCancelled(true);
                }
            }
            case FREEZE -> {
                if (pw == Power.BUZ) {
                    e.setCancelled(true);
                }
            }
            case LIGHTNING -> {
                if (pw == Power.YILDIRIM) {
                    e.setCancelled(true);
                }
            }
            default -> {
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onFrozenAttack(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player d && mgr.isFrozen(d.getUniqueId())) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent e) {
        if (e.getDamager() instanceof Player d && mgr.isActive() && mgr.getPower(d.getUniqueId()) != null) {
            mgr.addEnergy(d.getUniqueId(), PowerManager.ENERGY_PER_HIT);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        if (!mgr.hasFrozen() || !mgr.isFrozen(e.getPlayer().getUniqueId())) {
            return;
        }
        Location from = e.getFrom();
        Location to = e.getTo();
        if (to == null) {
            return;
        }
        if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
            Location fixed = from.clone();
            fixed.setYaw(to.getYaw());
            fixed.setPitch(to.getPitch());
            e.setTo(fixed);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        plugin.bridge().onQuit(e.getPlayer());
    }

    // Buz duvarı gibi geçici bloklar: patlama ve piston bunları bozamaz/taşıyamaz (başkasının bloğu silinmesin)
    @EventHandler(ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent e) {
        if (mgr.hasTemp()) {
            e.blockList().removeIf(mgr::isTemp);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent e) {
        if (mgr.hasTemp()) {
            e.blockList().removeIf(mgr::isTemp);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent e) {
        if (mgr.hasTemp() && e.getBlocks().stream().anyMatch(mgr::isTemp)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent e) {
        if (mgr.hasTemp() && e.getBlocks().stream().anyMatch(mgr::isTemp)) {
            e.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (mgr.isFrozen(e.getPlayer().getUniqueId())) {
            e.setCancelled(true);
            return;
        }
        if (mgr.isTemp(e.getBlock())) {
            mgr.removeTemp(e.getBlock());
            e.setDropItems(false);
        }
    }
}
