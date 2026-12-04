# RSPmusic

**RSPmusic** adalah pemutar video YouTube dan media lokal beresolusi tinggi (FLAC, WAV, MP3, MP4) berbasis Android native (Kotlin + Jetpack Compose + Media3 ExoPlayer) yang dilengkapi mesin pemrosesan audio **DSP (Digital Signal Processing)** real-time tingkat audiophile.

## Fitur Utama

- **Dual Source Player**:
  - **YouTube Player Wrapper**: Pemutar IFrame YouTube dalam WebView dengan dukungan tempel URL/ID maupun pencarian langsung, serta manajemen siklus hidup & Web Audio bebas memory leak.
  - **Local Hi-Res Media3 ExoPlayer**: Mendukung FLAC, WAV, MP3, dan MP4 menggunakan custom `DspAudioProcessor` (pemrosesan internal 64-bit/32-bit float berlatensi rendah).
- **Antarmuka Dark Mode Glassmorphism**:
  - Tata letak adaptif Landscape (panel DSP di sisi kanan) dan Portrait (panel DSP di bawah).
  - Tombol panah mengambang (`AnimatedVisibility`) untuk menyembunyikan/memunculkan panel DSP agar video tampil layar penuh.
  - Real-Time Spectrum Analyzer (RTA) 32-band + indikator **Red Clipping Meter**.
- **Mesin DSP Lengkap (Tanpa Vocal Remover)**:
  1. **Sub & Bass Precision Engine**: Sub-Bass Boost (20Hz–80Hz), Sub-Harmonic Synthesizer, Low-Pass Crossover, serta kenop putar *Punch Bass* & *Vocal & Treble Clarity*.
  2. **10-Band EQ Interaktif & Preset**: Kurva visual 31Hz–16kHz dengan preset *Pure Flat*, *Audiophile Clear*, *Deep Sub Clean*, *Cinema*, dan *Custom Save* (tersimpan di DataStore).
  3. **Dynamics & Anti-Distortion**: Multi-Band Compressor 3-band (Low/Mid/High), Precision Limiter, dan Auto-Gain Normalizer.
  4. **Spatial & Headphone Acoustics**: Reverb Room/Hall, M/S Stereo Widener, dan Headphone Crossfeed.
  5. **Time Alignment, Phase & Pitch**: Delay L/R (ms & cm), Phase Flip (0°/180°), serta Pitch (Key Changer) & Tempo.
  6. **Hi-Res Output, DAC & Export**: Pilihan output (Speaker HP, Cable/USB DAC, Bluetooth Audio), TPDF Dithering, Master Bypass, serta **Export 24-bit Mastered WAV**.
- **Zero-Crash Audio Architecture**:
  - Menggunakan `DynamicsProcessing` pada Android API 28+ dengan fallback otomatis ke `Equalizer` + `BassBoost` + `LoudnessEnhancer` pada API < 28.
  - Validasi ketat `audioSessionId > 0` dan blok `try-catch` di seluruh inisialisasi `Visualizer` dan `AudioEffect`.

## Struktur Proyek (MVVM)

```
app/src/main/java/com/example/
├── MainActivity.kt
├── model/DspModels.kt
├── audio/
│   ├── BiquadFilter.kt
│   ├── AudiophileDspKernel.kt
│   ├── DspAudioProcessor.kt
│   ├── HardwareAudioEffectManager.kt
│   └── AudioExportEngine.kt
├── player/
│   ├── LocalMediaController.kt
│   └── YouTubePlayerUtils.kt
├── data/DspPreferencesRepository.kt
├── viewmodel/RspMusicViewModel.kt
└── ui/
    ├── RspMusicScreen.kt
    ├── components/
    │   ├── GlassSurface.kt
    │   ├── RotaryKnob.kt
    │   ├── SpectrumAnalyzerHeader.kt
    │   ├── YouTubeWebPlayer.kt
    │   ├── LocalMediaPlayerSurface.kt
    │   └── DspControlTabs.kt
    └── theme/
        ├── Color.kt
        ├── Theme.kt
        └── Type.kt
```

## Cara Build APK

### 1. Menggunakan Android Studio / Gradle Lokal (JDK 17+)
```bash
git clone <repository-url>
cd RSPmusic
./gradlew assembleDebug
```
File APK hasil build akan berada di:
`app/build/outputs/apk/debug/app-debug.apk`

Untuk build Release APK:
```bash
./gradlew assembleRelease
```

### 2. Auto-Build via GitHub Actions
Repository ini sudah menyertakan `.github/workflows/build-apk.yml`. Setiap kali Anda melakukan `push` ke branch `main` atau `master`:
1. Buka tab **Actions** di repository GitHub Anda.
2. Pilih workflow **Android Debug APK CI** terbaru.
3. Unduh artefak **RSPmusic-debug-apk** (`app-debug.apk`) yang siap dipasang di perangkat Android.
