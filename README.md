# Boring

Telefon kullanımını bilinçli hale getirmek ve gün içindeki dikkat dağıtıcı alışkanlıkları azaltmak için tasarlanmış minimalist Android uygulaması.

## İndirme

En son sürümü doğrudan [GitHub Releases](https://github.com/kursatkaankara/boring/releases/latest) sayfasından veya aşağıdaki sabit bağlantıdan indirebilirsiniz:

- **Son Sürüm APK:** [`boring-latest.apk`](https://github.com/kursatkaankara/boring/releases/latest/download/boring-latest.apk)

`main` dalına yapılan her kod değişikliğinde GitHub Actions uygulamayı otomatik olarak test eder, derler ve yeni sürümü **Latest Release** olarak yayınlar.

## Özellikler

- **Sadece saat içeren sade ekran:** Tam siyah (OLED dostu) arka plan ve ekranın ortasında yalnızca saat.
- **Kilit açılınca otomatik açılma (varsayılan açık):** Telefon kilidini her açtığınızda Boring ekranı otomatik olarak açılır.
- **Günlük kapatma sayacı:** Uygulama ekranını o gün kaç kez kapattığınız ekran üzerinde görünür ve her gece `00:00`'da otomatik sıfırlanır.
- **Ayarlardan aç/kapa kontrolü:** Uygulama ayarlarından kilit açılınca otomatik açılma özelliğini tek dokunuşla açıp kapatabilirsiniz.
- **Akıllı oturum takibi:** Ekranı kapatmadan telefonunuzu geri kilitlerseniz veya Ayarlar'a girerseniz sayaç artmaz; yalnızca uygulama ekranını kapatıp telefon kullanmaya devam ettiğinizde artar.

## İlk Kurulum İzinleri

Modern Android sürümlerinde (Android 10+) kilit açıldığında bir uygulamanın otomatik açılabilmesi için:

1. Uygulamayı ilk kez açın ve sağ üstteki **Ayarlar** simgesine (veya üstteki uyarı çubuğuna) dokunun.
2. **Diğer uygulamaların üzerinde göster** (*Display over other apps*) iznini verin.
3. (Önerilen) Arka planda kesintisiz çalışması için **Bildirim izni** ve **Pil optimizasyonunu kapat** seçeneklerini etkinleştirin.

## Geliştirme ve Derleme

```bash
./gradlew testReleaseUnitTest
./gradlew assembleRelease
```

### Özel İmza Anahtarı (İsteğe Bağlı)

GitHub Releases üzerinden indirilen yeni sürümlerin önceki sürümün üzerine sorunsuz kurulabilmesi için varsayılan olarak tutarlı bir geliştirme keystore'u (`app/debug.keystore`) kullanılır. Kendi özel release anahtarınızı kullanmak isterseniz şu GitHub Actions Secret'larını tanımlayabilirsiniz:

- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
