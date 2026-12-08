package com.gizliguc;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Paper plugin <-> Fabric istemci modu iletişim protokolü (Bukkit'e bağımlı değildir).
 * Kanal: {@value #CHANNEL}. Fabric tarafındaki karşılığı: GizliGuclerClient/.../Wire.java
 *
 * Bütün mesajlar şu başlıkla başlar: [byte sürüm][byte tür]
 *
 * İstemci -> Sunucu:
 *   HELLO   : [1][0]            mod yüklü olduğunu bildirir
 *   ABILITY : [1][1][slot]      slot 0 = Z, 1 = X, 2 = G  (ultimate istenemez, otomatiktir)
 *
 * Sunucu -> İstemci:
 *   STATE   : [1][2][active]
 *             active = 0 ise biter. active = 1 ise devamı:
 *             [powerId byte][string güç adı][int accentRgb]
 *             3 kez { [string yetenek adı][int toplamBeklemeMs][int kalanBeklemeMs] }
 *             [string ultimate adı][int enerji][int enerjiMaliyeti]
 *
 * string = [varint bayt uzunluğu][UTF-8 baytlar]  (Minecraft'ın kendi string biçimi)
 * int    = 4 bayt, big-endian (Minecraft'ın writeInt biçimi)
 *
 * Sunucu her gelen mesajı doğrular; hatalı/yanlış uzunluktaki mesajlar yok sayılır.
 */
public final class ModProtocol {

    public static final String CHANNEL = "gizliguc:main";
    public static final int VERSION = 1;

    public static final int C2S_HELLO = 0;
    public static final int C2S_ABILITY = 1;
    public static final int S2C_STATE = 2;

    public static final int MAX_STRING_BYTES = 64;

    private ModProtocol() {
    }

    // -------------------------------------------------------------- modeller

    public record Request(int type, int slot) {
    }

    public record State(boolean active, int powerId, String powerName, int accentRgb,
                        String[] abilityNames, int[] cooldownTotalMs, int[] cooldownLeftMs,
                        String ultName, int energy, int energyCost) {

        public static State inactive() {
            return new State(false, 0, "", 0xFFFFFF, new String[3], new int[3], new int[3], "", 0, 100);
        }
    }

    // ------------------------------------------------------------ sunucu -> istemci

    public static byte[] encodeState(State s) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(128);
        out.write(VERSION);
        out.write(S2C_STATE);
        out.write(s.active() ? 1 : 0);
        if (!s.active()) {
            return out.toByteArray();
        }
        out.write(s.powerId());
        writeString(out, s.powerName());
        writeInt(out, s.accentRgb());
        for (int i = 0; i < 3; i++) {
            writeString(out, s.abilityNames()[i]);
            writeInt(out, s.cooldownTotalMs()[i]);
            writeInt(out, s.cooldownLeftMs()[i]);
        }
        writeString(out, s.ultName());
        writeInt(out, s.energy());
        writeInt(out, s.energyCost());
        return out.toByteArray();
    }

    // ------------------------------------------------------------ istemci -> sunucu

    /** Geçerli bir istek ise Request, aksi halde null (kötü amaçlı/bozuk paketler yok sayılır). */
    public static Request decodeRequest(byte[] data) {
        if (data == null || data.length < 2 || data.length > 8) {
            return null;
        }
        if ((data[0] & 0xFF) != VERSION) {
            return null;
        }
        int type = data[1] & 0xFF;
        if (type == C2S_HELLO && data.length == 2) {
            return new Request(C2S_HELLO, 0);
        }
        if (type == C2S_ABILITY && data.length == 3) {
            int slot = data[2] & 0xFF;
            if (slot >= 0 && slot < Power.NORMAL_SKILLS) {
                return new Request(C2S_ABILITY, slot);
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ yardımcılar

    public static int legacyColorToRgb(String legacy) {
        if (legacy == null || legacy.length() < 2) {
            return 0xFFFFFF;
        }
        return switch (Character.toLowerCase(legacy.charAt(1))) {
            case '0' -> 0x000000;
            case '1' -> 0x0000AA;
            case '2' -> 0x00AA00;
            case '3' -> 0x00AAAA;
            case '4' -> 0xAA0000;
            case '5' -> 0xAA00AA;
            case '6' -> 0xFFAA00;
            case '7' -> 0xAAAAAA;
            case '8' -> 0x555555;
            case '9' -> 0x5555FF;
            case 'a' -> 0x55FF55;
            case 'b' -> 0x55FFFF;
            case 'c' -> 0xFF5555;
            case 'd' -> 0xFF55FF;
            case 'e' -> 0xFFFF55;
            default -> 0xFFFFFF;
        };
    }

    private static void writeInt(ByteArrayOutputStream out, int v) {
        out.write((v >>> 24) & 0xFF);
        out.write((v >>> 16) & 0xFF);
        out.write((v >>> 8) & 0xFF);
        out.write(v & 0xFF);
    }

    private static void writeVarInt(ByteArrayOutputStream out, int value) {
        while ((value & ~0x7F) != 0) {
            out.write((value & 0x7F) | 0x80);
            value >>>= 7;
        }
        out.write(value);
    }

    private static void writeString(ByteArrayOutputStream out, String s) {
        byte[] b = (s == null ? "" : s).getBytes(StandardCharsets.UTF_8);
        if (b.length > MAX_STRING_BYTES) {
            byte[] cut = new byte[MAX_STRING_BYTES];
            System.arraycopy(b, 0, cut, 0, MAX_STRING_BYTES);
            b = cut;
        }
        writeVarInt(out, b.length);
        out.write(b, 0, b.length);
    }
}
