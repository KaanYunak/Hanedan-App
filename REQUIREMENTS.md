# Hanedan — Ürün Gereksinimleri

## Amaç

Hanedan, aile üyelerinin ortak kasaya yaptığı katkıları ve kasadaki varlıkların güncel değerini yerel olarak izleyen Windows masaüstü uygulamasıdır. Katkı, para çekimi ve piyasa getirisi birbirinden ayrı hesaplanır.

## Temel kabul kriterleri

- Aile üyeleri ad, renk ve aktiflik bilgisiyle yönetilebilir.
- Hisse, fon, nakit/döviz, vadeli TL ve değerli metal varlıkları yönetilebilir.
- Kasaya ekleme, kasadan çıkarma ve geçmiş işlem güncelleme yapılabilir.
- Her işlem üye, varlık, miktar, işlem anındaki TL fiyatı ve tarih ile kayıt altına alınır.
- Güncel değer ile net katkı arasındaki fark piyasa getirisi olarak gösterilir.
- Kasa dağılımı aile üyesi ve varlık türü olmak üzere iki modda incelenebilir.
- Toplam büyüme ve varlık türü bazında tarihsel grafikler bulunur.
- Uygulama açılışında internet fiyat güncellemesi arka planda çalışır; hata halinde son bilinen değer korunur.
- Hisse, fon, nakit/döviz ve değerli metal için ayrı, değiştirilebilir fiyat sağlayıcıları bulunur.
- Uygulama çevrimdışı açılabilir ve bütün kullanıcı verileri yerel SQLite veritabanında tutulur.
- Windows paketi kendi Java çalışma ortamını içerir ve banka kasası ikonuyla masaüstünden açılabilir.
- Vadeli TL günlük veya 32 günlük seçilebilir; yıllık faiz kullanıcı tarafından girilir ve yalnızca tamamlanan vade dönemleri kazanca yazılır.
- Vadeli TL net faizi `%17,5` stopaj düşüldükten sonra hesaplanır; ana para net katkı, net faiz piyasa getirisi/kazanç olarak tutulur.

## Muhasebe sözleşmesi

- `EKLEME`: Üyenin kasaya aktardığı varlık miktarını ve katkı maliyetini artırır.
- `ÇIKARMA`: Üyenin kasadaki varlık miktarını ve net katkısını azaltır.
- Güncel üye payı, üyenin elde tuttuğu miktarların son fiyatlarla değeridir.
- Net katkı, işlemlerin işlem günündeki TL fiyatlarıyla hesaplanır.
- Piyasa getirisi = güncel kasa değeri − net katkı.
- Geçmiş kayıtlar silinmek yerine düzenlenebilir; gerçek kullanımda silme yalnızca hatalı giriş düzeltmesi içindir.

## Sonraki aşamalar

- Kredi taksit planı
- Gelecek nakit akışı ve ödeme uyarıları
- Şifreleme, yedekleme ve dışa aktarma
