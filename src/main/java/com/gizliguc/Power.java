package com.gizliguc;

import org.bukkit.Material;
import org.bukkit.potion.PotionEffectType;

/**
 * 12 gücün tamamı. Her güç: 1 tılsım eşyası, 1 pasif, 3 normal yetenek, 1 ultimate.
 * Sayılar (hasar, menzil, süre, bekleme) AbilityService tarafından doğrudan buradan okunur;
 * menülerde gösterilen değerlerle oyundaki değerler aynıdır.
 * Hasar birimi: can puanı (2 = 1 kalp). Menzil: blok. Süre/bekleme: saniye.
 */
public enum Power {

    ATES("Ateş", "&c", Material.FIRE_CHARGE, "Alevlerin efendisi.",
            "Yangın Bağışıklığı", "Ateşten ve lavdan hasar almazsın.",
            Skill.normal("Ateş Topu", Material.BLAZE_POWDER, "Baktığın yöne ateş topu atar; çarptığı yerde 3 blokluk alanda patlar ve yakar.", 6, 0, 30, 4, 8),
            Skill.normal("Alev Dalgası", Material.BLAZE_ROD, "Önündeki konide düşmanları yakar ve geri iter.", 5, 0, 9, 5, 14),
            Skill.normal("Alev Tuzağı", Material.MAGMA_CREAM, "Baktığın noktada 3 blokluk yanan alan bırakır (her 0,5 sn hasar).", 1, 0, 20, 6, 18),
            Skill.ult("Cehennem", Material.LAVA_BUCKET, "Çevrendeki alanı cehenneme çevirir (her 0,5 sn hasar ve yanma).", 1.5, 0, 8, 5),
            new PassiveEffect(PotionEffectType.FIRE_RESISTANCE, 0)),

    BUZ("Buz", "&b", Material.PACKED_ICE, "Soğuğun hükümdarı.",
            "Buz Teni", "Hız I kazanırsın, donma hasarı almazsın.",
            Skill.normal("Buz Oku", Material.SNOWBALL, "Hedefi vurur, yavaşlatır ve dondurur.", 5, 0, 25, 4, 8),
            Skill.normal("Buz Duvarı", Material.BLUE_ICE, "Önünde 5 geniş, 3 yüksek geçici buz duvarı kurar.", 0, 0, 3, 8, 16),
            Skill.normal("Buz Zırhı", Material.SNOW_BLOCK, "Direnç I ve Emilim I kazanırsın.", 0, 0, 0, 8, 20),
            Skill.ult("Dondurucu Alan", Material.POWDER_SNOW_BUCKET, "Alandaki herkesi dondurur ve ağır yavaşlatır.", 4, 0, 7, 6),
            new PassiveEffect(PotionEffectType.SPEED, 0)),

    YILDIRIM("Yıldırım", "&e", Material.LIGHTNING_ROD, "Gökgürültüsünün sahibi.",
            "Statik Enerji", "Acele I kazanırsın, yıldırım hasarı almazsın.",
            Skill.normal("Yıldırım", Material.REDSTONE, "Hedef noktaya yıldırım düşürür (3 blokluk alan).", 7, 0, 30, 0, 10),
            Skill.normal("Elektrik Atılımı", Material.SUGAR, "İleri atılırsın, yoldaki düşmanları çarpıp yavaşlatırsın.", 5, 0, 8, 2, 12),
            Skill.normal("Zincir Şimşek", Material.COPPER_INGOT, "Hedefe çarpar, 6 blok içindeki en yakın 2 düşmana %60 hasarla sıçrar.", 5, 0, 20, 0, 14),
            Skill.ult("Fırtına", Material.NETHER_STAR, "Her saniye alandaki düşmanlara yıldırım düşürür.", 4, 0, 14, 6),
            new PassiveEffect(PotionEffectType.HASTE, 0)),

    GOLGE("Gölge", "&8", Material.ECHO_SHARD, "Karanlığın çocuğu.",
            "Gece Gözü", "Karanlıkta rahatça görürsün.",
            Skill.normal("Gölge Sıçraması", Material.ENDER_PEARL, "Baktığın yönde ışınlanırsın.", 0, 0, 10, 0, 8),
            Skill.normal("Görünmezlik", Material.FERMENTED_SPIDER_EYE, "Görünmez olursun ve 5 sn Hız II kazanırsın.", 0, 0, 0, 8, 20),
            Skill.normal("Gölge Hançeri", Material.DIAMOND_SWORD, "Hedefin arkasına ışınlanır, vurur ve zayıflatırsın.", 6, 0, 15, 4, 14),
            Skill.ult("Karanlık Alan", Material.WITHER_SKELETON_SKULL, "Alandaki düşmanlara Karanlık, Körlük ve Zayıflık verir.", 0, 0, 8, 8),
            new PassiveEffect(PotionEffectType.NIGHT_VISION, 0)),

    TOPRAK("Toprak", "&6", Material.AMETHYST_SHARD, "Dağların gücü.",
            "Taş Deri", "Hasar direnci I kazanırsın.",
            Skill.normal("Taş Darbesi", Material.STONE_PICKAXE, "Hedefi havaya fırlatıp hasar verir.", 6, 0, 15, 0, 9),
            Skill.normal("Taş Kalkanı", Material.SHIELD, "Emilim II ve Direnç II (süre x0,6) kazanırsın.", 0, 0, 0, 10, 18),
            Skill.normal("Deprem", Material.DIRT, "Çevrendeki düşmanları sarsar, havaya kaldırır, yavaşlatır.", 4, 0, 6, 3, 16),
            Skill.ult("Kaya Zırhı", Material.IRON_CHESTPLATE, "Direnç II + Emilim III kazanırsın ve çevrene şok dalgası yayarsın.", 5, 0, 5, 12),
            new PassiveEffect(PotionEffectType.RESISTANCE, 0)),

    RUZGAR("Rüzgâr", "&7", Material.FEATHER, "Gökyüzünün yolcusu.",
            "Hafif Adım", "Yüksek zıplarsın, düşme hasarı almazsın.",
            Skill.normal("Hava Darbesi", Material.PHANTOM_MEMBRANE, "Önündeki düşmanları savurur.", 3, 0, 10, 0, 8),
            Skill.normal("Yüksek Sıçrayış", Material.RABBIT_FOOT, "Havaya fırlarsın ve yavaş düşersin.", 0, 0, 0, 6, 10),
            Skill.normal("Rüzgâr Bıçağı", Material.WIND_CHARGE, "Düz bir çizgideki tüm düşmanları deler geçer.", 4, 0, 20, 0, 11),
            Skill.ult("Kasırga", Material.FIREWORK_ROCKET, "Düşmanları çeken ve savuran kasırga (saniyede bir hasar).", 2, 0, 7, 6),
            new PassiveEffect(PotionEffectType.JUMP_BOOST, 0)),

    SU("Su", "&9", Material.HEART_OF_THE_SEA, "Okyanusların hâkimi.",
            "Derin Nefes", "Suda nefes alır ve hızlı yüzersin.",
            Skill.normal("Su Darbesi", Material.PRISMARINE_SHARD, "Hedefi suyla iter ve yaralar.", 5, 0, 20, 0, 8),
            Skill.normal("Su Kalkanı", Material.NAUTILUS_SHELL, "Emilim II, Direnç I ve Yunus Hızı kazanırsın; yanmayı söndürür.", 0, 0, 0, 8, 18),
            Skill.normal("Girdap", Material.FISHING_ROD, "Hedefi sana doğru çeker ve yavaşlatır.", 3, 0, 18, 3, 13),
            Skill.ult("Tsunami", Material.TRIDENT, "Önündeki alanı süpüren dev dalga.", 4, 0, 14, 1.4),
            new PassiveEffect(PotionEffectType.WATER_BREATHING, 0),
            new PassiveEffect(PotionEffectType.DOLPHINS_GRACE, 0)),

    ISIK("Işık", "&f", Material.GLOWSTONE_DUST, "Güneşin evladı.",
            "Parlak Kalp", "Maksimum canın 2 kalp artar.",
            Skill.normal("Işık Işını", Material.END_ROD, "Hedefe ışın atar ve parlatır.", 6, 0, 25, 6, 8),
            Skill.normal("Kör Edici Parlama", Material.GLOWSTONE, "Alandakileri kör eder, 2 kat süre parlatır.", 0, 0, 9, 4, 18),
            Skill.normal("Arınma", Material.GOLDEN_APPLE, "İyileşir, kötü etkilerden arınır ve kısa süre hızlanırsın.", 0, 6, 0, 3, 20),
            Skill.ult("Güneş Patlaması", Material.SUNFLOWER, "Şarjdan sonra patlar, düşmanları yakar; sen iyileşirsin.", 8, 6, 9, 2),
            new PassiveEffect(PotionEffectType.HEALTH_BOOST, 0)),

    DOGA("Doğa", "&a", Material.OAK_SAPLING, "Ormanın koruyucusu.",
            "Yaşam Gücü", "Canın sürekli yavaşça yenilenir.",
            Skill.normal("Sarmaşık Tuzağı", Material.VINE, "Hedefi sarmaşıkla yerine bağlar ve zehirler.", 2, 0, 15, 3, 12),
            Skill.normal("Şifa Çiçeği", Material.POPPY, "İyileşirsin ve Yenilenme II kazanırsın.", 0, 8, 0, 5, 20),
            Skill.normal("Diken Atışı", Material.CACTUS, "Önündeki konide dikenler fırlatır ve zehirler.", 4, 0, 8, 3, 11),
            Skill.ult("Orman Öfkesi", Material.OAK_LOG, "Alandaki düşmanları bağlar ve güçlü zehirler.", 4, 0, 8, 3),
            new PassiveEffect(PotionEffectType.REGENERATION, 0)),

    ZAMAN("Zaman", "&3", Material.CLOCK, "Zamanın efendisi.",
            "Hızlı Akış", "Hız I kazanırsın.",
            Skill.normal("Yavaşlatma", Material.COBWEB, "Alandaki düşmanları yavaşlatır, sen hızlanırsın.", 0, 0, 8, 5, 14),
            Skill.normal("Zaman Sıçraması", Material.COMPASS, "Tam 5 saniye önceki konumuna dönersin ve iyileşirsin.", 0, 6, 0, 5, 22),
            Skill.normal("Hız Dalgası", Material.GOLDEN_BOOTS, "Hız III ve Acele II kazanırsın.", 0, 0, 0, 6, 18),
            Skill.ult("Zaman Durdurma", Material.RECOVERY_COMPASS, "Alandaki düşmanlar tamamen hareketsiz ve etkisiz kalır.", 0, 0, 12, 4),
            new PassiveEffect(PotionEffectType.SPEED, 0)),

    ILLUZYON("İllüzyon", "&d", Material.ENDER_EYE, "Gerçeğin yalancısı.",
            "Hafif Gölge", "Yavaş düşersin.",
            Skill.normal("Yanılsama", Material.SPYGLASS, "Hedefle yer değiştirir ve onu sersemletirsin.", 0, 0, 20, 5, 12),
            Skill.normal("Kafa Karışıklığı", Material.CHORUS_FRUIT, "Alandakileri şaşırtır, yönlerini döndürür.", 0, 0, 10, 8, 18),
            Skill.normal("Hayal Bombası", Material.FIREWORK_STAR, "Baktığın noktada sahte patlama; 5 blok içindekilere hasar, yavaşlık ve baş dönmesi.", 3, 0, 20, 4, 15),
            Skill.ult("Sahte Dünya", Material.ENDER_CHEST, "Görünmez ve hızlısın; alandaki düşmanlar yönünü kaybeder.", 0, 0, 12, 8),
            new PassiveEffect(PotionEffectType.SLOW_FALLING, 0)),

    EJDERHA("Ejderha", "&5", Material.DRAGON_BREATH, "Ejderhaların soyundan.",
            "Ejderha Kanı", "Güç I kazanırsın.",
            Skill.normal("Ejderha Nefesi", Material.DRAGON_HEAD, "Önündeki konide mor alev püskürtür (her 0,5 sn hasar + Solma).", 2, 0, 9, 3, 14),
            Skill.normal("Kanat Çırpışı", Material.ELYTRA, "Düşmanları savurur; sen havalanıp süzülürsün.", 3, 0, 6, 5, 14),
            Skill.normal("Ejderha Pençesi", Material.DIAMOND_AXE, "Yakın mesafede ağır darbe vurur ve Solma verir.", 7, 0, 4, 4, 10),
            Skill.ult("Ejderha Öfkesi", Material.DRAGON_EGG, "Güçlenirsin ve çevrene ejderha nefesi saçarsın (her 0,5 sn hasar).", 2.5, 0, 7, 6),
            new PassiveEffect(PotionEffectType.STRENGTH, 0));

    /** Menü ve kodun ortak kaynağı olan yetenek verisi. */
    public record Skill(String name, Material icon, String desc, double damage, double heal,
                        double range, double duration, int cooldown, int energy) {

        public static Skill normal(String name, Material icon, String desc,
                                   double damage, double heal, double range, double duration, int cooldown) {
            return new Skill(name, icon, desc, damage, heal, range, duration, cooldown, 0);
        }

        public static Skill ult(String name, Material icon, String desc,
                                double damage, double heal, double range, double duration) {
            return new Skill(name, icon, desc, damage, heal, range, duration, 0, PowerManager.ULT_COST);
        }

        public int ticks() {
            return (int) Math.round(duration * 20);
        }
    }

    public record PassiveEffect(PotionEffectType type, int amplifier) {
    }

    /** Normal yetenek sayısı. Ultimate slotu = NORMAL_SKILLS. */
    public static final int NORMAL_SKILLS = 3;
    public static final int ULT_SLOT = NORMAL_SKILLS;

    private final String display;
    private final String color;
    private final Material item;
    private final String tagline;
    private final String passiveName;
    private final String passiveDesc;
    private final Skill[] skills;
    private final PassiveEffect[] effects;

    Power(String display, String color, Material item, String tagline, String passiveName, String passiveDesc,
          Skill s1, Skill s2, Skill s3, Skill ult, PassiveEffect... effects) {
        this.display = display;
        this.color = color;
        this.item = item;
        this.tagline = tagline;
        this.passiveName = passiveName;
        this.passiveDesc = passiveDesc;
        this.skills = new Skill[]{s1, s2, s3, ult};
        this.effects = effects;
    }

    public String display() {
        return display;
    }

    public String color() {
        return color;
    }

    public String colored() {
        return color + display;
    }

    public Material item() {
        return item;
    }

    public String tagline() {
        return tagline;
    }

    public String passiveName() {
        return passiveName;
    }

    public String passiveDesc() {
        return passiveDesc;
    }

    /** 0, 1, 2 = normal yetenekler; 3 = ultimate */
    public Skill skill(int slot) {
        return skills[slot];
    }

    public PassiveEffect[] effects() {
        return effects;
    }
}
