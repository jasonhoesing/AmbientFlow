# AmbientFlow

A native Kotlin + Jetpack Compose ambient soundscape & sleep mixer for Android (`minSdk 29`, `targetSdk 36` / Android 16, package ID `io.github.jasonhoesing.ambientflow`), hardened for phones, foldables, and tablets of all screen sizes.

- **Privacy Policy:** [jasonhoesing.github.io/AmbientFlow/privacy-policy.html](https://jasonhoesing.github.io/AmbientFlow/privacy-policy.html)
- **Google Play Submission Checklist:** [PLAY_STORE_LISTING.md](PLAY_STORE_LISTING.md)

Designed for uninterrupted overnight playback with phone-only controls, zero wearable/watch media hijacking, real CC0 field recordings seamlessly crossfaded at 48 kHz stereo, and a collapsible 2D Color Noise spectrum synthesizer.

---

## Features

### Soundscapes & Real-Time Mixer
Mix and layer any combination of sounds with independent per-layer mix sliders and an independent software background volume control:

- **Color Noise** *(Collapsible 2D Spectrum Pad)*
  - Smoothly morph across **Brown → Pink → Green → White → Blue → Violet** and vertical tonal focus (`Sub / Deep` to `Full Spectrum`), with quick-jump color presets.
  - Collapses cleanly when unselected (or via the chevron while playing) for effortless scrolling.
- **Nature Ambiance**
  - **Babbling Brook** — seamless woodland stream + toggleable **Occasional Soft Bird Chirps** with independent intensity sliders.
  - **Blizzard** — multi-layered procedural arctic storm with sweeping stereo gale gusts and sub-bass pressure rumble.
  - **Crackling Campfire** — warm crackling wood fire loop.
  - **Crickets** — sample-accurate multi-voice sequencer built from 12 click-free CC0 cricket chirps with **1 / 4 / 16 / 32 voice** mixes (*Solo, Few, Chorus, Field*) and a **Chirp Speed** tempo slider that speeds up/slows down rhythm without pitch-warping individual chirps.
  - **Ocean Waves** — continuous rolling coastal surf.
  - **Rainmaker** — build custom rainstorms with 3 rain varieties (**Soft Patter**, **Tin Roof**, **Forest**) plus independent toggles and intensity sliders for **Rain**, **Wind**, and **Occasional Rolling Thunder**.
- **Travel Ambience**
  - **Airplane Cabin** — real in-flight cabin acoustics + toggleable **Occasional Cabin Chimes** (off by default).
  - **Boat Ride** — gentle hull motion and steady water lapping.
  - **Car Ride** — smooth highway cabin hum and tire wash.
  - **Train Ride** — rhythmic rail cadence and coach ambiance.

### Overnight Lock-Screen Reliability & Phone-Only Controls
- **Screen-Off & Overnight Stability**: Foreground `mediaPlayback` service promoted before audio start, `START_STICKY` automatic recovery, 350 ms stereo `AudioTrack` buffer with underrun recovery, and bounded `PARTIAL_WAKE_LOCK` heartbeats.
- **No Wearable / Watch Media Controls**: Uses `USAGE_GAME` + `CONTENT_TYPE_SONIFICATION` without a `MediaSession` and posts a local-only (`setLocalOnly(true)`) phone notification so wrist movements on Wear OS watches cannot accidentally pause sleep audio.
- **Dismissible Phone Notification**: Start/Stop, Next, and Dismiss controls directly from the notification shade; swipe away cleanly once stopped.
- **Mix with Other Apps**: Enabled by default so AmbientFlow plays alongside Spotify, podcasts, YouTube, and audiobooks with independent background volume control.
- **Bluetooth Ready**: Glowing upper-right audio routing button (**Red** = Phone Audio, **Deep Blue** = Bluetooth Audio; tap to open Bluetooth settings) plus optional auto-pause on Bluetooth disconnect and phone calls.
- **Direct Voice Control**: Built-in `SpeechRecognizer` button and `MEDIA_PLAY_FROM_SEARCH` intent support (`"Play campfire"`, `"Play rainmaker"`, `"Play train"`, `"Play boat"`, `"Play car"`, `"Play crickets"`, `"Play white noise"`, `"Volume 35%"`, `"Sleep timer 30 minutes"`, `"Stop"`).
- **OLED Dark Screen & Troubleshooting Log**: Pure `#000000` OLED aesthetic with a one-tap blackout overlay and a copyable Troubleshooting Log inside Settings.

---

## Android 14–16 & Multi-Device Compatibility

- Pure Kotlin + Jetpack Compose with zero native `.so` dependencies (runs across `arm64-v8a`, `armeabi-v7a`, `x86_64`, and `x86`, and automatically satisfies Google Play's 16 KB page-size requirement).
- Responsive layout scales cleanly across compact phones, large phones, foldables, and tablets (2-column grids on phones, 3-column centered layouts on wide screens, edge-to-edge status/navigation bar insets).
- Optional hardware features (`microphone`, `bluetooth`, `bluetooth_le` marked `required="false"`), predictive back gesture support (`enableOnBackInvokedCallback="true"`), Material You monochrome adaptive icon, and seamless configuration handling across rotation, fold/unfold, and split-screen.

---

## Build & Test

Requires **JDK 17+** and the **Android SDK (API 36)**.

```bash
# Run unit tests and build debug APK
./gradlew testDebugUnitTest assembleDebug

# Build signed Play Store Android App Bundle (.aab) and release APK
# (requires a git-ignored keystore.properties or AMBIENTFLOW_* signing env vars)
./gradlew testDebugUnitTest bundleRelease assembleRelease

# Install to a connected Android device via ADB
adb install -r app/build/outputs/apk/release/app-release.apk
```

---

## Audio Credits

All bundled field recordings in `app/src/main/res/raw/` are sourced from **CC0 1.0 Universal (Public Domain)** audio assets (including Freesound CC0 recordings such as `#414767`, `#558967`, `#360631`, `#860717`, `#197124`, `#587366`, `#322200`, and additional CC0 nature, rain, thunder, brook, bird, ocean, and airplane cabin recordings), resampled and seamlessly loop-crossfaded for continuous 48 kHz stereo playback.

---

## License

Released under the [MIT License](LICENSE).
