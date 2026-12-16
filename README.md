# Privacy Display (Android)

Simulasi software fitur Privacy Display ala Samsung S26 Ultra.

## Build
- Android Studio (Koala+ / JDK 17): File > Open folder ini > Sync > Run.
- Atau push ke GitHub: workflow `.github/workflows/build.yml` menghasilkan APK debug (Actions > Artifacts).
- Terminal: `gradle assembleDebug` (Gradle 8.7) -> app/build/outputs/apk/debug/

## Fitur
Redup / Pola piksel / Jendela baca, gelap saat miring (sensor), auto saat PIN/kata sandi,
auto per aplikasi, jadwal, samarkan isi notifikasi, Quick Settings tile, auto-start saat boot.
