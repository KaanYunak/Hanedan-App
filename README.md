# Hanedan

Hanedan, aile üyelerinin ortak kasaya yaptığı net katkıyı, kasadaki varlıkların güncel değerini ve zaman içindeki büyümeyi tek bir yerel Windows masaüstü uygulamasında izlemek için geliştirilmiş JavaFX projesidir.

Uygulama; katkı ile piyasa kazancını birbirinden ayırır, aile üyelerinin paylarını renkleriyle görselleştirir ve hisse, fon, nakit/döviz, vadeli TL ile değerli metal varlıklarını aynı portföy altında toplar.

> Hanedan analiz ve kayıt uygulamasıdır. Alım-satım emri göndermez, banka veya aracı kurum hesabına bağlanmaz ve yatırım tavsiyesi üretmez.

## İçindekiler

- [Başlıca özellikler](#başlıca-özellikler)
- [Ekranlar](#ekranlar)
- [Finansal hesaplama modeli](#finansal-hesaplama-modeli)
- [Vadeli TL hesabı](#vadeli-tl-hesabı)
- [Özel varlık kataloğu](#özel-varlık-kataloğu)
- [Fiyat kaynakları](#fiyat-kaynakları)
- [Gizlilik ve yerel veri](#gizlilik-ve-yerel-veri)
- [Teknik mimari](#teknik-mimari)
- [Gereksinimler](#gereksinimler)
- [Projeyi çalıştırma](#projeyi-çalıştırma)
- [İlk kullanım](#ilk-kullanım)
- [Test ve derleme](#test-ve-derleme)
- [Windows masaüstü paketi](#windows-masaüstü-paketi)
- [Sorun giderme](#sorun-giderme)
- [Mevcut sınırlar ve yol haritası](#mevcut-sınırlar-ve-yol-haritası)

## Başlıca özellikler

- Aile üyelerini ad, renk ve aktiflik durumuyla yönetme
- Üyelerin bu ayki ve toplam net katkılarını sıralı yatay grafiklerle karşılaştırma
- Hisse, fon, nakit/döviz, vadeli TL ve değerli metal varlıklarını yönetme
- Kasaya ekleme, kasadan çıkarma ve hatalı geçmiş kaydı düzeltme
- Hisse, fon, döviz ve değerli metalleri satıp bedelini aynı üyenin TRY nakit bakiyesine aktarma
- Parayı alan kişiyi loglama; çekimin tamamını onun katkısından düşme, eksik nakdi başka üyeden katkısız karşılama ve negatif katkıyı destekleme
- İşlemleri üye, varlık, miktar/ana para, işlem anındaki TL değeri, tarih ve notla saklama
- Güncel kasa değeri, net katkı ve piyasa etkisini ayrı gösterme
- Kasa dağılımını aile üyesi veya varlık türü modunda inceleme
- Pasta grafiklerinde üye/varlık yüzdelerini doğrudan gösterme
- Kasa büyümesini ve varlık sınıflarını tarihsel grafiklerle izleme
- Uygulama açılışında ve kullanıcı isteğiyle internet fiyatlarını arka planda yenileme
- Fiyat servisi başarısız olduğunda son bilinen değeri koruma
- Tamamen yerel SQLite veri saklama; aile ve işlem verileri için bulut hesabı gerektirmeme
- Üst çubuktan parasal bakiyeleri ve hassas miktarları tek tıkla maskeleme
- Banka kasası ikonlu, kendi Java çalışma ortamını içeren Windows masaüstü paketi
- Mock aile üyesi veya mock kasa hareketi oluşturmadan boş portföyle başlama

## Ekranlar

### Genel Bakış

- Toplam kasa, net katkı, piyasa etkisi ve içinde bulunulan ayın net hareketi
- Aile üyesi ve varlık türü arasında değiştirilebilen pasta grafik
- Pasta dilimlerinin içinde yüzdelik paylar
- Kasa değeri ile net katkının tarihsel karşılaştırması
- Güncel değere göre öne çıkan varlıklar ve son kasa hareketleri

### Kasa İşlemleri

- Vadeli TL dışındaki varlıklarda kasaya ekleme ve kasadan çıkarma
- Ortak TRY kasa limitiyle, zorunlu kullanım/yön açıklamalı kişi bazlı para çekme; eksik nakdi seçilen üyeden katkısız bağlantılı kayıtlarla karşılama
- Katkıyı değiştirmeyen atomik `Varlık Satışı → TRY` kaydı
- Günlük vadenin satışa kadar stopaj sonrası yeni bakiyeyle bileşik yenilenmesi
- 32 günlük tamamlanan vade faizlerinin otomatik TRY nakit kaydı
- Üye ve varlık bazında mevcut miktar kontrolü
- Geçmiş kaydı düzenleme ve yalnızca hatalı kayıt için silme
- Eski vadeli girişleri işlem defterinde `Ana para (TL)`, sonuç tarihi ve vade sonu bakiyesiyle gösterme
- Katkı maliyeti ile güncel piyasa değerini birbirine karıştırmayan kayıt modeli

### Aile Üyeleri

- Üye ekleme, düzenleme ve arşivleme
- Her üye için arayüz boyunca kullanılan sabit renk
- Aylık katkı sıralaması ve tüm zamanlar katkı sıralaması
- Üyenin güncel kasa payı ile net katkısının ayrı gösterimi

### Vadeli Hesaplar

- Faizde duran güncel tutar, ana para ve birikmiş net faizi ayrı gösterme
- Sıradaki sonuç tarihi ile beklenen vade sonu bakiyesi
- Günlük vadenin satılmadıkça yeni bakiyeyle otomatik yenilenmesi
- Cuma-pazartesi günlük vadesinde üç günlük faiz ve hafta sonu işlem kilidi
- `Vadeyi Boz / Sat → TRY` ile güncel bakiyeyi aynı kişinin TRY kasasına aktarma
- `TRY'den Vadeye Aktar` ile satış gelirini veya mevcut nakdi yeni katkı oluşturmadan vadeye bağlama; aktarımda hem kişi bakiyesini hem ortak TRY toplamını koruma
- Yeni vade girişlerinde zorunlu `önce TRY nakit katkısı → sonra vadeye iç transfer` akışı

### Varlıklar

- Sembol, varlık adı, tür, para birimi, fiyat sağlayıcısı ve sağlayıcı sembolü yönetimi
- Güncel fiyat veya yıllık vadeli faiz oranı düzenleme
- Otomatik kaynağı olmayan varlıklar için manuel TL fiyatı
- Kullanılmış varlıkları geçmiş kayıtlarını bozmadan arşivleme

### Geçmiş Analizi

- Toplam kasa değeri ve net katkının zaman içindeki seyri
- Hisse, fon, nakit/döviz, vadeli TL ve değerli metal sınıfları için ayrı geçmiş
- Uygulama açılışında, veri değiştiğinde ve başarılı fiyat güncellemesinde kaydedilen günlük görüntüler

### Ayarlar

- Yerel veritabanı yolunu görüntüleme
- Veritabanı klasörünü Windows Gezgini'nde açma
- Kullanılan fiyat kaynaklarını ve uygulama yol haritasını inceleme

## Finansal hesaplama modeli

Hanedan'ın temel amacı katkı ile varlık performansını ayırmaktır.

```text
İşlem katkısı = miktar × işlem günündeki TL birim fiyatı × katkı katsayısı
Net katkı     = katkı etkili girişler − katkı etkili çıkışlar
Güncel değer  = eldeki miktar × varlığın son TL fiyatı
Piyasa etkisi = toplam güncel kasa değeri − toplam net katkı
```

- `Kasaya Ekle`, üyenin miktarını ve net katkısını artırır.
- `Kasadan Çıkar`, üyenin miktarını ve net katkısını azaltır.
- `Varlık Sat`, satılan miktarı azaltıp satış bedelini aynı üyeye ait TRY nakitte artırır; net katkıyı değiştirmez.
- `Para Çek`, ortak kasadaki toplam TRY ile sınırlıdır. Çekimin tamamı parayı alan kişinin net katkısını azaltır. Kendi TRY nakdi yetmezse seçilen başka bir üyenin nakdinden bağlantılı ve katkısız bir karşılama yapılır; karşılayan üyenin net katkısı değişmez. Nereye veya ne için çekildiğini belirten açıklama zorunludur ve İşlem Defteri'ndeki `AÇIKLAMA` sütununda gösterilir.
- `Vade Faizi`, stopaj sonrası sonucu TRY nakitte artırır; katkıyı değiştirmez.
- Geçmiş işlem fiyatı sonradan piyasa fiyatı güncellendiğinde değişmez.
- Aile üyesinin güncel payı, o üyeye ait elde tutulan varlıkların son fiyatlarla toplamıdır.
- Aylık katkı yalnızca içinde bulunulan ayın katkı etkili giriş ve çıkışlarından hesaplanır; satış, nakit karşılama ve vade iç transferleri bu değeri değiştirmez.
- Kullanılmış bir üye veya varlık silinmek yerine arşivlenir; böylece geçmiş analiz korunur.

## Vadeli TL hesabı

Vadeli TL türünde yeni bir varlık oluştururken iki vade seçeneğinden biri seçilir:

- Günlük: iş günlerinde ertesi gün, cuma başlayan/yenilenen dönemde pazartesi sonuçlanır; hafta sonunu kapsayan bu dönemde üç takvim günü için faiz işler.
- 32 Günlük: yalnızca tamamlanan 32 günlük dönemler için faiz işler. Örneğin 31. günde faiz sıfır, 70. günde faiz günü 64'tür.

Yıllık faiz oranı Varlıklar ekranından yüzde olarak girilir. Örneğin yıllık `%45` için alana `45` yazılır. Yeni bir vadeli varlıkta banka oranı tahmin edilmediği için oran `%0` başlar.

Net faiz hesabı:

```text
Tamamlanan faiz günü  = floor(geçen gün / vade günü) × vade günü
Brüt faiz              = ana para × (yıllık faiz / 100) × tamamlanan faiz günü / 365
Net faiz               = brüt faiz × (1 − 17,5 / 100)
Günlük güncel değer    = önceki günün net sonuç bakiyesiyle bileşik yenilenen tutar
32 günlük güncel değer = kalan ana para
32 günlük TRY transfer = tamamlanan ve daha önce aktarılmamış net faiz
```

- Stopaj oranı mevcut ürün sözleşmesinde sabit `%17,5` olarak uygulanır.
- Günlük vadede stopaj sonrası faiz yeni vadeli bakiyeye eklenir ve sıradaki günlük dönemde bu bakiye üzerinden yeniden faiz işler. Cuma-pazartesi tek dönemdir; üç günlük faiz pazartesi sonucunda eklenir, cumartesi/pazar ara yenileme yapılmaz.
- Günlük vadeye cumartesi/pazar yeni aktarım yapılamaz ve günlük vade hafta sonu bozulamaz; para pazartesi sonucuna kadar vadede kalır.
- Günlük vadeli hesap satıldığında bileşik güncel bakiye aynı üyenin TRY nakdine aktarılır; satış net katkıyı değiştirmez.
- Mevcut TRY bakiyesinden vadeye yapılan aktarım bir iç transferdir; TRY azalır, vadeli ana para aynı tutarda artar ve net katkı değişmez.
- Yeni vadeli giriş Kasa İşlemleri'nden doğrudan seçilemez. Para önce TRY olarak katkıya yazılır; vade başlangıcı yalnızca Vadeli Hesaplar ekranındaki iç transferden oluşturulur. Eski kayıtlar geriye dönük olarak değiştirilmez.
- 32 günlük vadede ana para vadeli pozisyonda kalır; tamamlanan dönemin stopaj sonrası faizi aynı üyenin TRY nakit bakiyesine piyasa etkisi/kazanç olarak gider.
- Her yeni para yatırma işlemi kendi başlangıç tarihine sahip ayrı bir vade lotudur.
- Para çekimleri en eski vadeli lottan başlayarak düşülür (FIFO).
- Günlük hesap otomatik bileşik yenilenir; 32 günlük hesap basit faizle çalışır.
- 32 günlük her vade sonucu kaynak yatırma kaydına bağlanır; aynı sonuç tarihi ikinci kez nakde yazılmaz.

## Özel varlık kataloğu

Public kaynak kodu herhangi bir hazır sembol, fon kodu, hisse adı, varlık fiyatı veya portföy tercihi içermez. Yeni bir veritabanında üyeler, varlıklar ve kasa işlemleri tamamen boş başlar. Böylece repoya bakılarak kullanıcının hangi varlıklarda para tuttuğu çıkarılamaz.

Varlıklar yalnızca yerel arayüzden eklenir:

| Varlık türü | Kaynak ayarı |
|---|---|
| Hisse | Manuel fiyat veya `SEMBOL.IS` biçiminde Yahoo uyumlu kaynak sembolü |
| Fon | Manuel fiyat veya özel `FON_KODU` ile TEFAS |
| Nakit / Döviz | Manuel fiyat veya üç harfli ISO döviz kodu |
| Değerli Metal | Manuel fiyat ya da `ONS_SEMBOLÜ|GRAM24`, `GRAM22`, `OUNCE` veya `QUARTER24` birimi |
| Vadeli TL | Günlük/32 günlük vade, yıllık faiz ve sabit stopaj hesabı |

Uygulamanın daha eski yerel sürümünde oluşturulmuş varlıklar güncelleme sırasında silinmez. Bunlar yalnızca kullanıcının bilgisayarındaki SQLite veritabanında kalır; Git tarafından izlenmez.

## Fiyat kaynakları

| Kaynak | Kullanım | Davranış |
|---|---|---|
| Manuel | Her varlık türü | TL fiyatı kullanıcı girer; internet isteği yapılmaz. |
| Frankfurter | Döviz | Döviz kodunun TRY karşılığını alır; `TRY` her zaman `1` kabul edilir. |
| Yahoo Finance uyumlu grafik uç noktası | Hisse ve altın ons | Son piyasa fiyatını okur; hisse fiyatının TRY olması beklenir. |
| Doviz.com halka açık BIST sayfası | Uyumlu BIST sertifikaları | Sayfadaki TL fiyatını okur; sayfa yapısı değişirse manuel fiyat kullanılabilir. |
| TEFAS | Yatırım fonu | Fon koduyla eşleşen en yeni resmi fon fiyatını seçer. |
| Metal ons USD dönüşümü | Altın türleri | Ons USD fiyatını USD/TRY ile birleştirerek seçilen altın birimine dönüştürür. |

Altın dönüşümlerinde:

- 1 troy ons = `31,1034768` gram
- 22 ayar saflık katsayısı = `0,9166`
- Çeyrek altın hesap ağırlığı = `1,754` gram

Uygulama açılışında desteklenen aktif varlıklar tek iş parçacıklı bir arka plan göreviyle güncellenir. Bağlantı, servis veya sembol hatası durumunda veritabanındaki son bilinen fiyat korunur. Kullanıcı `Fiyatları Güncelle` düğmesiyle aynı işlemi yeniden başlatabilir.

> Harici servislerin erişilebilirliği ve veri biçimi uygulamanın kontrolünde değildir. Otomatik fiyat, finansal karar vermeden önce yetkili kaynaktan doğrulanmalıdır.

## Gizlilik ve yerel veri

### Veritabanı konumu

Windows'ta varsayılan veritabanı:

```text
%LOCALAPPDATA%\Hanedan\data\hanedan.db
```

`LOCALAPPDATA` bulunmayan ortamlarda yedek konum:

```text
${user.home}/.hanedan/data/hanedan.db
```

Uygulama aile üyelerini, işlem notlarını, katkıları ve portföy geçmişini bu SQLite dosyasında saklar. Repo içinde veritabanı oluşturulmaz.

### Ağ ve veri paylaşımı

- Hanedan'da kullanıcı hesabı, bulut eşitleme veya uygulama telemetrisi yoktur.
- Aile adları, işlem notları, miktarlar ve toplam kasa bilgileri fiyat servislerine gönderilmez.
- Fiyat güncellemesi sırasında yalnızca ilgili piyasa sembolü/fon kodu ve standart HTTP bağlantı bilgileri harici servise gider.
- Uygulama internet olmadan açılır; yalnızca otomatik fiyat yenilemesi çalışmaz.

### Güvenlik sınırı

SQLite veritabanı şu anda uygulama seviyesinde şifrelenmez. Bilgisayardaki kullanıcı hesabına veya dosya sistemine erişebilen biri dosyayı okuyabilir. Bilgisayar hesabı parolası, disk şifreleme ve güvenli yedekleme kullanılması önerilir.

Uygulama kapalıyken `hanedan.db` dosyasını kopyalamak temel bir yedek oluşturur. Geri yüklemeden önce mevcut dosyanın ayrıca yedeğini alın.

### Repo güvenliği

Kök `.gitignore` aşağıdaki yerel veya hassas dosyaları engeller:

- SQLite veritabanları ile `-wal`, `-shm` ve journal dosyaları
- `output/`, `tmp/`, yerel dışa aktarma, rapor ve yedek klasörleri
- `.env`, kimlik bilgisi, sertifika ve özel anahtar dosyaları
- Log, hata dökümü, heap dump ve geçici dosyalar
- IDE ayarları, derleme/paket çıktıları ve yerel geliştirme aracı kayıtları

Push öncesi güvenlik kontrolü için:

```powershell
git status --short
git diff --cached --name-only
```

Veritabanını, gerçek kullanıcı ekran görüntülerini veya finansal dışa aktarımları repoya zorla eklemeyin.

## Teknik mimari

### Teknoloji yığını

- Java 17
- JavaFX 17
- SQLite + Xerial SQLite JDBC
- Java `HttpClient`
- Gson
- Maven Wrapper
- JUnit 5
- `jpackage` ile Windows uygulama görüntüsü/kurulum paketi

### Katmanlar

```mermaid
flowchart LR
    UI["JavaFX ekranları"] --> CTX["AppContext"]
    CTX --> PORT["PortfolioService"]
    CTX --> QUOTE["QuoteUpdateService"]
    PORT --> REPO["HanedanRepository"]
    QUOTE --> REPO
    QUOTE --> PROVIDERS["Fiyat sağlayıcıları"]
    REPO --> DB[("Yerel SQLite")]
    PROVIDERS --> NET["Harici piyasa servisleri"]
```

- `domain`: değişmez iş nesneleri ve varlık/vade türleri
- `service`: portföy hesapları, vadeli faiz ve fiyat sağlayıcıları
- `persistence`: SQLite şeması, göçler ve repository işlemleri
- `ui`: JavaFX ekranları, diyaloglar, grafikler ve görsel bileşenler
- `resources`: CSS ve banka kasası görselleri
- `scripts`: Windows paketleme ve masaüstü kurulum betikleri

### Proje yapısı

```text
Hanedan-App/
├─ .mvn/wrapper/                 Maven Wrapper yapılandırması
├─ packaging/                    Windows ikon varlıkları
├─ scripts/
│  ├─ package-windows.ps1        jpackage üretimi
│  └─ install-desktop.ps1        Yerel kurulum ve masaüstü kısayolu
├─ src/main/java/com/hanedan/app/
│  ├─ domain/                    İş modeli
│  ├─ persistence/               SQLite ve repository
│  ├─ service/                   Analiz ve fiyat servisleri
│  └─ ui/                        JavaFX arayüzü
├─ src/main/resources/           CSS ve görseller
├─ src/test/java/                Birim ve kalıcılık testleri
├─ pom.xml
└─ REQUIREMENTS.md               Ürün kabul kriterleri
```

## Gereksinimler

### Geliştirme ve çalıştırma

- Windows 10/11
- JDK 17 veya daha yeni bir JDK 17 dağıtımı
- İlk Maven/dependency indirmesi ve otomatik fiyatlar için internet bağlantısı

Sistemde ayrıca Maven kurulması gerekmez. `mvnw.cmd`, Apache Maven'ın sabitlenen sürümünü kullanıcı Maven önbelleğine indirir ve kullanır.

### Windows paketi

- `jpackage` içeren tam JDK 17
- Yalnızca `.exe` kurulum paketi üretilecekse WiX Toolset

## Projeyi çalıştırma

Depoyu klonlayın:

```powershell
git clone https://github.com/KaanYunak/Hanedan-App.git
cd Hanedan-App
```

Java sürümünü doğrulayın:

```powershell
java -version
```

Uygulamayı geliştirme modunda başlatın:

```powershell
.\mvnw.cmd javafx:run
```

İlk çalıştırmada Maven ve bağımlılıklar indirileceği için başlangıç daha uzun sürebilir.

## İlk kullanım

1. `Aile Üyeleri` ekranından üyeleri ve renklerini oluşturun.
2. `Varlıklar` ekranında yalnızca size özel varlık tanımlarını oluşturun.
3. Vadeli TL kullanacaksanız vade türünü seçip bankanın güncel yıllık faiz oranını girin.
4. `Kasa İşlemleri` ekranından üye, varlık, miktar, işlem fiyatı ve tarihiyle ilk katkıyı kaydedin. Yeni vadeli para için katkıyı önce TRY nakit olarak ekleyin.
5. Mevcut TRY nakdi vadeye bağlamak için `Vadeli Hesaplar` ekranındaki `TRY'den Vadeye Aktar` işlemini kullanın; bu iç transfer net katkıyı değiştirmez.
6. `Genel Bakış` ekranında üye/varlık dağılımını ve piyasa etkisini kontrol edin.
7. Zaman içinde `Geçmiş Analizi` ekranından kasa büyümesini inceleyin.

Uygulama aile üyesi, varlık veya kasa hareketi eklemez. Portföyün tamamı yerel arayüzden kullanıcı tarafından oluşturulur.

## Test ve derleme

Birim, repository, muhasebe ve biçimleyici testleri (güncel pakette 25 test):

```powershell
.\mvnw.cmd test
```

Temiz derleme ve çalıştırılabilir JAR hazırlama:

```powershell
.\mvnw.cmd clean package
```

Derleme çıktıları `target/` altında oluşur ve Git tarafından izlenmez.

Test kapsamındaki temel sözleşmeler:

- Net katkı ile piyasa değerinin ayrılması
- Aylık ve toplam üye katkısı
- Varlık türü dağılımı
- Mevcut miktar ve çıkarma sınırı
- Günlük ve 32 günlük vadeli faiz
- `%17,5` stopaj
- Günlük vadenin bileşik yenilenmesi ve satışta TRY'ye aktarılması
- Cuma-pazartesi günlük vadesinin üç günlük faiz ve hafta sonu kilidi
- Satış geliri → TRY → vadeli hesap zincirinde katkısız iç transfer
- 32 günlük vade faizinin TRY nakde tek seferlik aktarımı
- Satışın TRY'ye dönüşmesi ve katkıyı değiştirmemesi
- Zorunlu açıklama, parayı alan kişide negatif katkı ve eksik nakdi seçilen üyeden katkısız karşılama
- Bağlı satış/vade defter kayıtlarının atomik saklanması
- Boş ve özel portföy başlangıcı
- Repository kalıcılığı ve arşivleme
- Fiyat sağlayıcılarının yanıt ayrıştırması

## Windows masaüstü paketi

Paketlemeden önce çalışan Hanedan uygulamasını kapatın.

### Uygulama klasörü üretme

```powershell
.\scripts\package-windows.ps1
```

Çıktı:

```text
dist\Hanedan\
```

Bu klasör uygulama başlatıcısını ve özel Java çalışma ortamını birlikte içerir.

### Kullanıcı profiline kurma

```powershell
.\scripts\install-desktop.ps1
```

Betik uygulamayı şu konuma kopyalar:

```text
%LOCALAPPDATA%\Programs\Hanedan
```

Ardından masaüstünde banka kasası ikonlu `Hanedan` kısayolu oluşturur.

### `.exe` kurulum paketi üretme

WiX Toolset kuruluysa:

```powershell
.\scripts\package-windows.ps1 -Type exe
```

Paket çıktıları `dist/` altında oluşur ve Git tarafından izlenmez.

## Sorun giderme

### PowerShell betik çalıştırmayı engelliyor

Yalnızca ilgili işlem için:

```powershell
powershell.exe -NoProfile -ExecutionPolicy Bypass -File .\scripts\package-windows.ps1
```

### Paketleme açık uygulama nedeniyle duruyor

Hanedan penceresini kapatın ve Görev Yöneticisi'nde kalan `Hanedan` işlemi olmadığını kontrol ettikten sonra paketlemeyi tekrar çalıştırın.

### Fiyatlar güncellenmiyor

- İnternet bağlantısını kontrol edin.
- Varlığın fiyat sağlayıcısı ile kaynak sembolünün uyumlu olduğunu doğrulayın.
- `Fiyatları Güncelle` düğmesini yeniden kullanın.
- Servis erişilemiyorsa son bilinen fiyatın korunduğunu unutmayın.
- Gerekirse varlığı manuel fiyat sağlayıcısına geçirip doğruladığınız TL fiyatını girin.

### Uygulama açılıyor fakat veriler görünmüyor

Ayarlar ekranındaki veritabanı yolunu kontrol edin. Farklı Windows kullanıcı hesapları ayrı `%LOCALAPPDATA%` dizinleri kullandığı için farklı veritabanları görür.

## Mevcut sınırlar ve yol haritası

Henüz tamamlanmayan başlıca alanlar:

- Veritabanı şifreleme ve uygulama kilidi
- Otomatik yedekleme/geri yükleme
- CSV/PDF rapor dışa aktarma
- Kredi taksit planı ve toplam kredi maliyeti
- Gelecek nakit akışı, ödeme uyarıları ve kasa yeterlilik analizi
- Bankaya özgü ek vade/erken bozma kuralları
- Harici fiyat servisleri için sözleşmeli/veri lisanslı üretim entegrasyonu

Ürün kabul kriterleri ve muhasebe sözleşmesi için [`REQUIREMENTS.md`](REQUIREMENTS.md) dosyasına bakın.

## Finansal sorumluluk reddi

Hanedan'daki fiyatlar ve hesaplamalar bilgilendirme amaçlıdır. Gecikmeli, eksik veya hatalı veri oluşabilir. Uygulama yatırım danışmanlığı hizmeti sunmaz; finansal işlem yapmadan önce veriyi yetkili kaynaktan doğrulayın.
