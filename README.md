# RSPmusic — Studio Gold & Obsidian Audiophile Player

**RSPmusic** adalah aplikasi pemutar video YouTube dan media lokal beresolusi tinggi (FLAC, WAV, MP3, MP4) berbasis Android native (Kotlin, Jetpack Compose, Media3 ExoPlayer) dengan mesin pemrosesan suara (DSP) real-time yang terhubung ke **Global Audio Output Mix (`audioSessionId = 0`)**.

## Pembaruan Arsitektur Utama

- **Global Output Mix DSP (`sessionId = 0`)**:
  - Memasang `DynamicsProcessing` (API 28+) dengan fallback otomatis ke `Equalizer`, `BassBoost`, `PresetReverb`, dan `LoudnessEnhancer` pada `audioSessionId = 0`, sehingga **audio YouTube IFrame maupun Media3 lokal** diproses secara nyata dan real-time.
  - Indikator status mesin suara di header atas: **`DSP ON • 24-BIT`** (emas/hijau) atau **`DSP STANDBY`** (disertai panduan menonaktifkan Dolby Atmos / SoundAlive jika tertahan efek bawaan perangkat).
- **Real-Time 28-Band Gold-Amber FFT Spectrum Analyzer**:
  - Menggunakan `android.media.audiofx.Visualizer(0)` pada `getMaxCaptureRate()` dengan dialog penjelasan izin `RECORD_AUDIO` yang ramah (khusus membaca spektrum internal, tanpa merekam mikrofon).
  - Menampilkan 28 batang spektrum logaritmik (Sub-Bass kiri, Vokal tengah, Treble kanan) dengan **peak-hold dot** dan **smooth gravity decay**.
- **Antarmuka Studio Gold & Obsidian (`16:9` Clean YouTube & Landscape Floating DSP)**:
  - Palet Obsidian pekat (`#0A0A0C`), kartu `#141519`, tepi emas `#3D321C`, aksen Emas (`#D4AF37`) & Amber (`#FFB300`).
  - Header minimalis: Logo `RSPmusic` di kiri, pill status DSP di tengah, dan ikon kaca pembesar di kanan (kolom URL YouTube + tombol **Paste Link** clipboard hanya muncul saat ikon diklik).
  - Video YouTube diputar bersih di dalam container `16:9` bersudut 16dp dengan pendaran emas lembut (tanpa halaman web atau komentar YouTube).
- **4 Tab Panel DSP Minimalis (Tanpa Vocal Remover)**:
  1. **SUB & BASS**: 2 kenop logam besar (*Sub-Bass 20-80Hz* & *Punch Bass*), slider *Treble Clarity*, *Low-Pass Crossover*, dan sakelar utama *Bypass (ON/OFF)*.
  2. **EQUALIZER**: Kurva 10-Band EQ (`31Hz - 16kHz`) interaktif yang dapat disentuh langsung + preset *Pure Flat*, *Audiophile Clear*, *Deep Sub Clean*, *Cinema*, dan *Custom Save*.
  3. **PRO DSP**: *Multi-Band Compressor* (Low/Mid/High), *Precision Limiter*, *Auto-Gain Normalizer*, *Stereo Widener*, *Headphone Crossfeed*, dan *Reverb Room/Hall*.
  4. **OUTPUT & TIME**: *Time Alignment Delay* (ms/cm), *Phase Flip* (`0°/180°`), *Pitch & Tempo*, *Output Routing* (Speaker HP, USB DAC, Bluetooth), serta tombol **Pilih File Musik Lokal**.

## Auto-Build APK (GitHub Actions)

Workflow `.github/workflows/build-apk.yml` menggunakan:
- JDK 17 (`temurin`)
- Android SDK bawaan GitHub Runner (`ANDROID_HOME=/usr/local/lib/android/sdk`)
- Pembuatan otomatis `debug.keystore` via `keytool`
- `./gradlew testDebugUnitTest` & `./gradlew assembleDebug`
- Unggah artefak `app/build/outputs/apk/debug/app-debug.apk` melalui `actions/upload-artifact@v4`.
