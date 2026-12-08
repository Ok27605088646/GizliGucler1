package com.gizliguc;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Fabric istemci modu ile iletişim köprüsü (kanal: gizliguc:main).
 * Sunucu otoritedir: istemci yalnızca "Z/X/G'ye basıldı" der, çalışıp çalışmayacağına burada karar verilir.
 *
 * Modsuz oyuncular: sunucuya girebilirler ve oynayabilirler. Z/X/G çalışmaz; bunun yerine tılsıma sağ tıklayıp
 * menüden yetenek kullanırlar. Maç sırasında bir kez bilgilendirilirler.
 */
public final class ModBridge implements PluginMessageListener {

    /** Aynı oyuncudan iki yetenek isteği arasındaki asgari süre (ms): paket seli ve çift tetiklemeye karşı. */
    private static final long MIN_REQUEST_GAP_MS = 60;

    private final GizliGucler plugin;
    private final Set<UUID> modded = new HashSet<>();
    private final Set<UUID> noticed = new HashSet<>();
    private final Map<UUID, Long> lastRequest = new HashMap<>();

    public ModBridge(GizliGucler plugin) {
        this.plugin = plugin;
    }

    public void register() {
        Bukkit.getMessenger().registerIncomingPluginChannel(plugin, ModProtocol.CHANNEL, this);
        Bukkit.getMessenger().registerOutgoingPluginChannel(plugin, ModProtocol.CHANNEL);
    }

    public void unregister() {
        Bukkit.getMessenger().unregisterIncomingPluginChannel(plugin, ModProtocol.CHANNEL, this);
        Bukkit.getMessenger().unregisterOutgoingPluginChannel(plugin, ModProtocol.CHANNEL);
    }

    public boolean isModded(Player p) {
        return modded.contains(p.getUniqueId());
    }

    public int moddedCount() {
        return modded.size();
    }

    // ------------------------------------------------------------ gelen paketler

    @Override
    public void onPluginMessageReceived(String channel, Player player, byte[] message) {
        if (!ModProtocol.CHANNEL.equals(channel)) {
            return;
        }
        ModProtocol.Request req = ModProtocol.decodeRequest(message);
        if (req == null) {
            plugin.getLogger().fine("Geçersiz Gizli Güçler paketi yok sayıldı: " + player.getName());
            return;
        }
        UUID id = player.getUniqueId();
        switch (req.type()) {
            case ModProtocol.C2S_HELLO -> {
                modded.add(id);
                sendState(player);
            }
            case ModProtocol.C2S_ABILITY -> {
                long now = System.currentTimeMillis();
                Long last = lastRequest.get(id);
                if (last != null && now - last < MIN_REQUEST_GAP_MS) {
                    return;
                }
                lastRequest.put(id, now);
                modded.add(id);
                // Doğrulama (güç sahibi mi, bekleme, donmuş mu...) AbilityService.use içinde yapılır.
                plugin.abilities().use(player, req.slot());
            }
            default -> {
            }
        }
    }

    // ------------------------------------------------------------ giden paketler

    /** Oyuncunun HUD durumunu gönderir (modlu değilse hiçbir şey yapmaz). */
    public void sendState(Player p) {
        if (!modded.contains(p.getUniqueId())) {
            return;
        }
        PowerManager mgr = plugin.manager();
        Power power = mgr.isActive() ? mgr.getPower(p.getUniqueId()) : null;
        ModProtocol.State state;
        if (power == null) {
            state = ModProtocol.State.inactive();
        } else {
            UUID id = p.getUniqueId();
            String[] names = new String[3];
            int[] total = new int[3];
            int[] left = new int[3];
            for (int i = 0; i < 3; i++) {
                Power.Skill s = power.skill(i);
                names[i] = s.name();
                total[i] = s.cooldown() * 1000;
                left[i] = (int) Math.min(Integer.MAX_VALUE, mgr.cooldownLeftMillis(id, i));
            }
            Power.Skill ult = power.skill(Power.ULT_SLOT);
            state = new ModProtocol.State(true, power.ordinal(), power.display(),
                    ModProtocol.legacyColorToRgb(power.color()), names, total, left,
                    ult.name(), mgr.energy(id), ult.energy());
        }
        send(p, ModProtocol.encodeState(state));
    }

    /** Saniyede bir: bütün modlu oyunculara güncel durum. */
    public void broadcastStates() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (modded.contains(p.getUniqueId())) {
                sendState(p);
            }
        }
    }

    private void send(Player p, byte[] data) {
        try {
            p.sendPluginMessage(plugin, ModProtocol.CHANNEL, data);
        } catch (RuntimeException ex) {
            plugin.getLogger().fine("Gizli Güçler paketi gönderilemedi (" + p.getName() + "): " + ex.getMessage());
        }
    }

    // ------------------------------------------------------------ giriş / çıkış

    public void onQuit(Player p) {
        UUID id = p.getUniqueId();
        modded.remove(id);
        noticed.remove(id);
        lastRequest.remove(id);
    }

    /** Girişten kısa süre sonra, modu yoksa bilgilendir (bir kez). */
    public void scheduleNotice(Player p) {
        Bukkit.getScheduler().runTaskLater(plugin, () -> noticeIfNoMod(p), 100L);
    }

    public void noticeIfNoMod(Player p) {
        PowerManager mgr = plugin.manager();
        if (!p.isOnline() || !mgr.isActive() || mgr.getPower(p.getUniqueId()) == null) {
            return;
        }
        if (modded.contains(p.getUniqueId()) || !noticed.add(p.getUniqueId())) {
            return;
        }
        Util.msg(p, "&eFabric istemci modun (GizliGuclerClient) yok: &7Z/X/G tuşları ve HUD kullanılamaz.");
        Util.msg(p, "&7Yeteneklerini &eTılsıma sağ tıklayıp&7 menüden kullanabilirsin. Ultimate her durumda otomatiktir.");
    }
}
