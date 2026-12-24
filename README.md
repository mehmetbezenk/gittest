# Günün Kelimesi — Android

Her gün yeni bir İngilizce kelime: Türkçe harflerle okunuşu (vurgulu hece BÜYÜK), üç örnek cümle ve Türkçe karşılıkları, İngilizce sesli okuma ve ana ekran widget'ı (küçük, orta, büyük). İnternet gerekmez.

## Kurulum

1. `dist/GununKelimesi.apk` dosyasını telefona indir ve aç.
2. "Bilinmeyen uygulamalar" izni sorulursa: **Ayarlar → İzin ver** (dosyayı açtığın uygulama için, ör. Chrome veya Dosyalar), geri dön, **Yükle**.
3. Play Protect uyarısı çıkarsa: **Ayrıntılar → Yine de yükle**.

## Widget

Uygulamayı aç, en alttaki **Küçük / Orta / Büyük** düğmelerinden birine dokun ve **Ekle** de.
Ya da: ana ekranda boş yere basılı tut → **Widget'lar** → **Günün Kelimesi**.

Widget her gece yeni kelimeye, gün içinde 08:00 ve 16:00'da yeni örnek cümleye geçer. Dokununca kelime kartı açılır.

## Geliştirme

- Java, AndroidX yok. `minSdk 26`, `targetSdk 34`.
- Kelimeler: `app/src/main/assets/words.json` (366 gün; tarih → kelime iPhone sürümüyle aynı).
- Uygulama ekranı: `app/src/main/assets/index.html`.
- Widget: `WordWidget.java` (+ `res/layout/widget_*.xml`). Boyuta göre görünüm: `WordWidget.MIN`.
- Derleme GitHub Actions'ta: `.github/workflows/android.yml` (APK + emülatör ekran görüntüleri `shots/`).
