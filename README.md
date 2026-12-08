# GizliGucler — Paper eklentisi (Minecraft 1.21.11 / Java 21)

Her oyuncuya rastgele, benzersiz bir element gücü veren mini oyun. Her güç: **1 pasif + 3 normal yetenek + 1 ultimate**.
Bütün oyun kuralları bu eklentide çalışır; Fabric istemci modu (GizliGuclerClient) yalnızca tuş ve HUD yardımcısıdır.

## Derleme
Java 21 + Maven: `mvn clean package` -> `target/GizliGucler.jar` -> sunucunun `plugins/` klasörüne at, sunucuyu yeniden başlat.

## Komutlar
- `/gizliguc baslat` : oyuncuları daire şeklinde güvenli konumlara ışınlar, sonra güçleri dağıtır ve tılsımları verir (en fazla 12 oyuncu)
- `/gizliguc bitir`  : maçı bitirir; **yalnızca tılsımlar ve eklentinin koyduğu efekt/bloklar** temizlenir
- `/gizliguc durum`  : maç durumu ve Fabric modlu oyuncu sayısı
- `/bilgi` veya `/gizliguc bilgi` : 27 slotluk tılsım kataloğu (sadece bilgi)
- Yetki: `gizliguc.admin` (varsayılan: OP)

## Maç başlangıcı (daire ışınlaması)
1. Ana dünya (Overworld) spawn noktası merkez alınır; daire yarıçapı **110 blok** (hiçbir oyuncu spawn'a 100 bloktan yakın olamaz).
2. N oyuncu varsa N nokta **eşit açı aralığıyla** yerleştirilir; **başlangıç açısı her maçta rastgeledir**. 12 oyuncuda komşular ~57 blok arayla durur.
3. Her nokta için chunk'lar yüklenir ve **güvenli zemin** aranır: zemin katı olmalı; ayak ve baş bloğu boş olmalı; su, lava, ateş, magma, kaktüs, tatlı meyve çalısı, toz kar, sarkıt, örümcek ağı, kamp ateşi olmamalı; dünya sınırı içinde olmalı.
4. Uygun yer yoksa önce aynı açıda 12 blok çevrede, sonra farklı açı/yarıçapla (en fazla 15 deneme) başka güvenli yer aranır. Hiç bulunamazsa maç **başlatılmaz** ve açıklayıcı mesaj yazılır.
5. Işınlama tamamlandıktan sonra güçler rastgele dağıtılır ve tılsımlar verilir. 12'den fazla oyuncu varsa maç başlamaz.

## Tuşlar ve ultimate
- **Z / X / G** = 1. / 2. / 3. normal yetenek (Fabric modu gerekir; Ayarlar > Tuşlar'dan değiştirilebilir).
- Fabric modu olmayan oyuncular da oynayabilir: tılsıma **sağ tıklayıp** menüden yetenek kullanırlar. Maç sırasında bir kez bu konuda bilgilendirilirler.
- **Ultimate'in tuşu yoktur, otomatiktir.** Enerji saniyede +2, düşmana vurdukça +8 dolar. Enerji **100 olduğunda ve ultimate menzilinde (en az 8 blok) maçtaki başka bir oyuncu varken** ultimate kendiliğinden devreye girer ve 100 enerji harcar. Menüde tıklanamaz.
- Bekleme biter bitmez yetenek tekrar kullanılabilir; sunucu her isteği doğrular (güç sahibi mi, bekleme, donma, çift tetikleme koruması 250 ms).

## Kurallar
- Tılsım **9. hotbar slotunda sabittir**: atılamaz, sandığa/başka envantere konamaz, kaydırılamaz, başka oyuncuya aktarılamaz. Her saniye doğrulanır; ölünce düşmez, yeniden doğunca geri gelir.
- Sahte tılsım çalışmaz (kimlik PersistentDataContainer'da: güç + sahip UUID).
- Oyuncu çıkıp girse de güç ve tılsım korunur. Atamalar, ultimate enerjisi ve bekleme süreleri `plugins/GizliGucler/data.yml` dosyasındadır (atomik yazım, `.bak` yedeği, bozulursa `.corrupt-*` olarak saklanır). Sunucu yeniden başlasa da maç kaldığı yerden devam eder.
- Maç bitince: tılsımlar toplanır; eklentinin verdiği efektler (ambient + parçacıksız imza) silinir, **oyuncunun kendi efektlerine dokunulmaz**; buz duvarı gibi geçici bloklar yalnızca hâlâ bizim koyduğumuz blok yerindeyse silinir (oyuncunun koyduğu/kırdığı bloklar silinmez; patlama ve piston bu blokları bozamaz).
- Hasar birimi: can puanı (2 = 1 kalp). Menzil: blok. Süreler/beklemeler: saniye.

## Yetenek tablosu
(`Power.java` dosyasından üretilmiştir; oyundaki ve menüdeki değerler aynıdır.)

### Ateş — tılsım: `FIRE_CHARGE`
Pasif: **Yangın Bağışıklığı** — Ateşten ve lavdan hasar almazsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Ateş Topu | 6 | - | 30 blok | 4 sn | 8 sn |
| X | Alev Dalgası | 5 | - | 9 blok | 5 sn | 14 sn |
| G | Alev Tuzağı | 1 | - | 20 blok | 6 sn | 18 sn |
| Otomatik | Cehennem | 1,5 | - | 8 blok | 5 sn | 100 enerji (otomatik) |

### Buz — tılsım: `PACKED_ICE`
Pasif: **Buz Teni** — Hız I kazanırsın, donma hasarı almazsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Buz Oku | 5 | - | 25 blok | 4 sn | 8 sn |
| X | Buz Duvarı | - | - | 3 blok | 8 sn | 16 sn |
| G | Buz Zırhı | - | - | kendi üzerinde | 8 sn | 20 sn |
| Otomatik | Dondurucu Alan | 4 | - | 7 blok | 6 sn | 100 enerji (otomatik) |

### Yıldırım — tılsım: `LIGHTNING_ROD`
Pasif: **Statik Enerji** — Acele I kazanırsın, yıldırım hasarı almazsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Yıldırım | 7 | - | 30 blok | anlık | 10 sn |
| X | Elektrik Atılımı | 5 | - | 8 blok | 2 sn | 12 sn |
| G | Zincir Şimşek | 5 | - | 20 blok | anlık | 14 sn |
| Otomatik | Fırtına | 4 | - | 14 blok | 6 sn | 100 enerji (otomatik) |

### Gölge — tılsım: `ECHO_SHARD`
Pasif: **Gece Gözü** — Karanlıkta rahatça görürsün.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Gölge Sıçraması | - | - | 10 blok | anlık | 8 sn |
| X | Görünmezlik | - | - | kendi üzerinde | 8 sn | 20 sn |
| G | Gölge Hançeri | 6 | - | 15 blok | 4 sn | 14 sn |
| Otomatik | Karanlık Alan | - | - | 8 blok | 8 sn | 100 enerji (otomatik) |

### Toprak — tılsım: `AMETHYST_SHARD`
Pasif: **Taş Deri** — Hasar direnci I kazanırsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Taş Darbesi | 6 | - | 15 blok | anlık | 9 sn |
| X | Taş Kalkanı | - | - | kendi üzerinde | 10 sn | 18 sn |
| G | Deprem | 4 | - | 6 blok | 3 sn | 16 sn |
| Otomatik | Kaya Zırhı | 5 | - | 5 blok | 12 sn | 100 enerji (otomatik) |

### Rüzgâr — tılsım: `FEATHER`
Pasif: **Hafif Adım** — Yüksek zıplarsın, düşme hasarı almazsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Hava Darbesi | 3 | - | 10 blok | anlık | 8 sn |
| X | Yüksek Sıçrayış | - | - | kendi üzerinde | 6 sn | 10 sn |
| G | Rüzgâr Bıçağı | 4 | - | 20 blok | anlık | 11 sn |
| Otomatik | Kasırga | 2 | - | 7 blok | 6 sn | 100 enerji (otomatik) |

### Su — tılsım: `HEART_OF_THE_SEA`
Pasif: **Derin Nefes** — Suda nefes alır ve hızlı yüzersin.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Su Darbesi | 5 | - | 20 blok | anlık | 8 sn |
| X | Su Kalkanı | - | - | kendi üzerinde | 8 sn | 18 sn |
| G | Girdap | 3 | - | 18 blok | 3 sn | 13 sn |
| Otomatik | Tsunami | 4 | - | 14 blok | 1,4 sn | 100 enerji (otomatik) |

### Işık — tılsım: `GLOWSTONE_DUST`
Pasif: **Parlak Kalp** — Maksimum canın 2 kalp artar.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Işık Işını | 6 | - | 25 blok | 6 sn | 8 sn |
| X | Kör Edici Parlama | - | - | 9 blok | 4 sn | 18 sn |
| G | Arınma | - | 6 | kendi üzerinde | 3 sn | 20 sn |
| Otomatik | Güneş Patlaması | 8 | 6 | 9 blok | 2 sn | 100 enerji (otomatik) |

### Doğa — tılsım: `OAK_SAPLING`
Pasif: **Yaşam Gücü** — Canın sürekli yavaşça yenilenir.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Sarmaşık Tuzağı | 2 | - | 15 blok | 3 sn | 12 sn |
| X | Şifa Çiçeği | - | 8 | kendi üzerinde | 5 sn | 20 sn |
| G | Diken Atışı | 4 | - | 8 blok | 3 sn | 11 sn |
| Otomatik | Orman Öfkesi | 4 | - | 8 blok | 3 sn | 100 enerji (otomatik) |

### Zaman — tılsım: `CLOCK`
Pasif: **Hızlı Akış** — Hız I kazanırsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Yavaşlatma | - | - | 8 blok | 5 sn | 14 sn |
| X | Zaman Sıçraması | - | 6 | kendi üzerinde | 5 sn | 22 sn |
| G | Hız Dalgası | - | - | kendi üzerinde | 6 sn | 18 sn |
| Otomatik | Zaman Durdurma | - | - | 12 blok | 4 sn | 100 enerji (otomatik) |

### İllüzyon — tılsım: `ENDER_EYE`
Pasif: **Hafif Gölge** — Yavaş düşersin.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Yanılsama | - | - | 20 blok | 5 sn | 12 sn |
| X | Kafa Karışıklığı | - | - | 10 blok | 8 sn | 18 sn |
| G | Hayal Bombası | 3 | - | 20 blok | 4 sn | 15 sn |
| Otomatik | Sahte Dünya | - | - | 12 blok | 8 sn | 100 enerji (otomatik) |

### Ejderha — tılsım: `DRAGON_BREATH`
Pasif: **Ejderha Kanı** — Güç I kazanırsın.

| Tuş | Yetenek | Hasar | İyileşme | Menzil/Alan | Süre | Bekleme / Enerji |
|---|---|---|---|---|---|---|
| Z | Ejderha Nefesi | 2 | - | 9 blok | 3 sn | 14 sn |
| X | Kanat Çırpışı | 3 | - | 6 blok | 5 sn | 14 sn |
| G | Ejderha Pençesi | 7 | - | 4 blok | 4 sn | 10 sn |
| Otomatik | Ejderha Öfkesi | 2,5 | - | 7 blok | 6 sn | 100 enerji (otomatik) |

## Test
`tools/` ve `src/test/java/com/gizliguc/LogicCheck.java` — Bukkit gerektirmeyen mantık testleri (güç dağıtımı, 5 sn geri sarma, bekleme, daire geometrisi, protokol).
