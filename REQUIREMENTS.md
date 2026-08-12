# Hanedan — Ürün Gereksinimleri

## Amaç

Hanedan, aile üyelerinin ortak kasaya yaptığı katkıları ve kasadaki varlıkların güncel değerini yerel olarak izleyen Windows masaüstü uygulamasıdır. Katkı, para çekimi ve piyasa getirisi birbirinden ayrı hesaplanır.

## Temel kabul kriterleri

- Aile üyeleri ad, renk ve aktiflik bilgisiyle yönetilebilir.
- Hisse, fon, nakit/döviz, vadeli TL ve değerli metal varlıkları yönetilebilir.
- Kasaya ekleme, kasadan çıkarma ve geçmiş işlem güncelleme yapılabilir.
- Hisse, fon, döviz ve değerli metal satışları aynı üyeye ait TRY nakit bakiyesine atomik olarak aktarılır; satış net katkıyı değiştirmez.
- TRY para çekiminin tamamı, zorunlu kullanım/yön açıklamasıyla parayı alan aile üyesine loglanır ve yalnızca o kişinin net katkısından düşer. Kendi TRY nakdi yetmezse eksik tutar seçilen başka bir üyenin nakdinden katkısız bağlantılı kayıtlarla karşılanır; karşılayan üyenin net katkısı değişmez.
- Her işlem üye, varlık, miktar, işlem anındaki TL fiyatı ve tarih ile kayıt altına alınır.
- Güncel değer ile net katkı arasındaki fark piyasa getirisi olarak gösterilir.
- Kasa dağılımı aile üyesi ve varlık türü olmak üzere iki modda incelenebilir.
- Toplam büyüme ve varlık türü bazında tarihsel grafikler bulunur.
- Uygulama açılışında internet fiyat güncellemesi arka planda çalışır; hata halinde son bilinen değer korunur.
- Hisse, fon, nakit/döviz ve değerli metal için ayrı, değiştirilebilir fiyat sağlayıcıları bulunur.
- Uygulama çevrimdışı açılabilir ve bütün kullanıcı verileri yerel SQLite veritabanında tutulur.
- Windows paketi kendi Java çalışma ortamını içerir ve banka kasası ikonuyla masaüstünden açılabilir.
- Vadeli TL günlük veya 32 günlük seçilebilir; yıllık faiz kullanıcı tarafından girilir ve yalnızca tamamlanan vade dönemleri kazanca yazılır.
- Vadeli TL kasa işleminde sonuç tarihi, stopaj sonrası net faiz ve vade sonu bakiye kaydetmeden önce ve işlem defterinde gösterilir.
- Vadeli TL net faizi `%17,5` stopaj düşüldükten sonra hesaplanır; ana para net katkı, net faiz piyasa getirisi/kazanç olarak tutulur.
- Günlük vade satılmadığı müddetçe stopaj sonrası sonuç bakiyeye eklenir ve yeni bakiye ertesi günlük döneme otomatik olarak girer.
- Cuma başlayan veya cuma yenilenen günlük vade pazartesi sonuçlanır, cuma-pazartesi arasındaki üç takvim günü için faiz üretir ve hafta sonu ara yenileme yapılmaz.
- Günlük vadeye yeni aktarım ve günlük vadeyi bozma işlemleri cumartesi/pazar yapılamaz; para pazartesi sonucuna kadar vadede kalır.
- Günlük vadeli hesap satıldığında o günkü bileşik bakiye aynı üyeye ait TRY nakit bakiyesine atomik olarak aktarılır; net katkı değişmez.
- Satıştan veya başka bir kaynaktan oluşmuş mevcut TRY nakit, aynı kişi için `TRY'den Vadeye Aktar` işlemiyle yeni katkı oluşturmadan vadeli ana paraya dönüştürülebilir. Aktarılabilir tutar, kişinin TRY bakiyesi ile ortak kasadaki toplam TRY nakdin düşük olanını aşamaz.
- Yeni vadeli para doğrudan `Kasaya Ekle` ile girilemez; dışarıdan gelen para önce kişinin TRY nakit katkısı olarak kaydedilir, sonra vadeye iç transfer yapılır. Mevcut geçmiş vadeli giriş kayıtları korunur.
- Tamamlanan 32 günlük vadelerin net faiz sonucu otomatik olarak aynı üyeye ait TRY nakit bakiyesine yazılır ve tekrar kontrolde ikinci kez eklenmez.
- Ayrı `Vadeli Hesaplar` ekranı faizde duran güncel parayı, ana parayı, birikmiş net faizi, sıradaki sonuç tarihini ve beklenen bakiyeyi gösterir.
- Üst çubuktaki görünürlük düğmesi parasal bakiyeleri ve hassas miktarları ekranda maskeleyebilir.

## Muhasebe sözleşmesi

- `EKLEME`: Üyenin kasaya aktardığı varlık miktarını ve katkı maliyetini artırır.
- `ÇIKARMA`: Üyenin kasadaki varlık miktarını ve net katkısını azaltır.
- `SATIŞ`: Satılan varlığı azaltır ve satış bedelini TRY nakitte artırır; net katkı etkisi sıfırdır.
- `GÜNLÜK VADE YENİLEME`: Net faiz vade bakiyesine eklenir; satışa kadar TRY nakdi etkilemez.
- `32 GÜNLÜK VADE FAİZİ`: Tamamlanan dönem için net faizi TRY nakitte artırır; net katkı etkisi sıfırdır.
- `VADELİ SATIŞ`: Günlük bileşik veya kalan 32 günlük ana para bakiyesini TRY nakde aktarır; net katkı etkisi sıfırdır.
- `TRY → VADE İÇ TRANSFERİ`: Aynı kişinin TRY nakdini azaltıp vadeli ana parasını artırır; net katkı etkisi sıfırdır.
- TRY para çekiminde limit ortak kasadaki toplam TRY nakittir. Parayı alan kişinin kendi TRY nakdi yetmezse eksik tutarı karşılayan üye açıkça seçilir; bağlantılı iç transfer onun nakdini azaltır fakat net katkısını değiştirmez. Çekimin tamamı parayı alan kişinin net katkısını azaltabildiği için bu değer negatif olabilir.
- Güncel üye payı, üyenin elde tuttuğu miktarların son fiyatlarla değeridir.
- Net katkı, işlemlerin işlem günündeki TL fiyatlarıyla hesaplanır.
- Piyasa getirisi = güncel kasa değeri − net katkı.
- Geçmiş kayıtlar silinmek yerine düzenlenebilir; gerçek kullanımda silme yalnızca hatalı giriş düzeltmesi içindir.

## Sonraki aşamalar

- Kredi taksit planı
- Gelecek nakit akışı ve ödeme uyarıları
- Şifreleme, yedekleme ve dışa aktarma
