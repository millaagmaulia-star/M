# RSPmusic — Studio Gold & Obsidian YouTube Audio DSP

**RSPmusic** adalah aplikasi pemutar video YouTube Android native (Kotlin + Jetpack Compose) dengan mesin pemrosesan suara real-time **Global Audio Output Mix (`audioSessionId = 0`)** dan antarmuka mewah **Studio Gold & Obsidian**.

## Fitur Utama

- **Pemutar YouTube 16:9 Bersih & Stabil**:
  - Otomatis mengekstrak Video ID 11 karakter dari `youtu.be/`, `youtube.com/watch?v=`, `m.youtube.com/watch?v=`, `shorts/`, dan `live/`.
  - Langsung memutar video uji suara bawaan saat aplikasi dibuka pertama kali dengan `WebView` Chrome Android User-Agent, `autoplay=1`, `playsinline=1`, serta dukungan layar penuh HTML5.
  - State `WebView` terisolasi penuh dari slider/kenop DSP sehingga video tidak pernah reload saat EQ atau efek audio diubah.
- **Global Output Mix DSP (`audioSessionId = 0`)**:
  - Menggunakan `DynamicsProcessing` (API 28+) dengan fallback otomatis ke `Equalizer`, `BassBoost`, `PresetReverb`, dan `LoudnessEnhancer` pada `sessionId = 0`.
  - Indikator status di header atas: **`DSP ON • 24-BIT`** atau **`DSP STANDBY`** (dilengkapi panduan menonaktifkan Dolby Atmos / SoundAlive jika tertahan efek bawaan HP).
- **Real-Time 28-Band Gold-Amber FFT Spectrum Analyzer**:
  - Menggunakan `android.media.audiofx.Visualizer(0)` pada `getMaxCaptureRate()` dengan dialog penjelasan izin `RECORD_AUDIO` yang ramah.
- **4 Tab Kontrol DSP (Tanpa Vocal Remover)**:
  1. **SUB & BASS**: 2 kenop logam besar (*Sub-Bass 20-80Hz* & *Punch Bass*), *Treble Clarity*, *Low-Pass Crossover*, dan sakelar utama *Bypass (ON/OFF)*.
  2. **EQUALIZER**: Kurva 10-Band EQ (`31Hz - 16kHz`) interaktif + preset *Pure Flat*, *Audiophile Clear*, *Deep Sub Clean*, *Cinema*, dan *Custom Save*.
  3. **PRO DSP**: *Multi-Band Compressor* (Low/Mid/High), *Precision Limiter*, *Auto-Gain Normalizer*, *Stereo Widener*, *Headphone Crossfeed*, dan *Reverb Room/Hall*.
  4. **OUTPUT & TIME**: *Time Alignment Delay* (ms/cm), *Phase Flip* (`0°/180°`), *Pitch & Tempo*, dan pilihan jalur output (*Speaker HP*, *USB DAC*, *Bluetooth Audio*).

## Auto-Build APK (GitHub Actions)

Workflow `.github/workflows/build-apk.yml` otomatis membangun APK debug pada setiap push ke `main` / `master` menggunakan JDK 17, Android SDK bawaan runner, dan `keytool`.
