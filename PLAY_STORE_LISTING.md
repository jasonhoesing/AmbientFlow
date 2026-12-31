# Google Play Store Submission Guide — AmbientFlow

Everything below is ready to copy and paste directly into [Google Play Console](https://play.google.com/console).

---

## 1. App Identity & Technical Details

- **App Name:** `AmbientFlow`
- **Package / Application ID:** `io.github.jasonhoesing.ambientflow`
- **Version:** `2.2.0` (`versionCode: 16`)
- **Min / Target SDK:** `minSdk 29` (Android 10) / `targetSdk 36` (Android 16 — meets Google Play's Aug 31, 2026 requirement)
- **Category:** `Health & Fitness` (or `Music & Audio`)
- **Privacy Policy URL:** `https://jasonhoesing.github.io/AmbientFlow/privacy-policy.html`
- **Support / Website URL:** `https://jasonhoesing.github.io/AmbientFlow/`
- **Release Bundle:** Upload `AmbientFlow-release.aab` (from your private Google Drive `AmbientFlow` folder)
- **Upload Keystore:** Backed up in your private Google Drive `AmbientFlow` folder (`ambientflow-upload.jks` + `keystore-credentials.txt`). Enroll in **Google Play App Signing** when creating the app in Play Console.

---

## 2. Store Listing Copy

### Short Description (78 / 80 characters)
```text
Seamless ambient soundscapes, 2D color noise & sleep mixer with voice control.
```

### Full Description
```text
AmbientFlow is a distraction-free ambient soundscape and sleep mixer designed for uninterrupted overnight playback on Android.

Designed with a pure #000000 OLED dark interface, AmbientFlow combines seamlessly looped CC0 field recordings with a real-time 2D Color Noise spectrum synthesizer so you can craft the exact atmosphere you need for sleep, focus, or travel.

SOUNDSCAPES & LAYERED MIXER
Mix any combination of sounds with independent per-layer volume sliders:

• Color Noise — Collapsible 2D spectrum pad that smoothly morphs across Brown, Pink, Green, White, Blue, and Violet noise with vertical tonal focus and one-tap color presets.
• Nature Ambiance
  - Babbling Brook: Continuous woodland stream with toggleable occasional soft bird chirps.
  - Blizzard: Multi-layered winter wind and drifting snow storm.
  - Crackling Campfire: Warm wood fire ambiance.
  - Crickets: Multi-voice field cricket sequencer (1, 4, 16, or 32 voices) with a natural Chirp Speed tempo slider.
  - Ocean Waves: Continuous rolling coastal surf.
  - Rainmaker: Build custom storms with Soft Patter, Tin Roof, or Forest rain plus independent Rain, Wind, and Occasional Rolling Thunder toggles and sliders.
• Travel Ambience
  - Airplane Cabin (with optional Occasional Cabin Chimes toggle)
  - Boat Ride
  - Car Ride
  - Train Ride

BUILT FOR OVERNIGHT SLEEP & EVERYDAY FOCUS
• Mix with Other Apps: Plays smoothly alongside music, podcasts, audiobooks, and video with an independent Background Volume slider.
• Screen-Off Reliability: Dedicated foreground audio playback with sleep timer, OLED blackout overlay, and a quick link to Android's Battery settings.
• Phone-Only Controls: Local phone notification controls (Start, Stop, Next, Dismiss) that stay off wearables so sleep movements never pause your audio.
• Bluetooth Ready: Instant visual audio routing indicator (Phone vs. Bluetooth) with optional auto-pause on Bluetooth disconnect and phone calls.
• Direct Voice Control: Tap Voice or use Android search intents to say "Play campfire", "Play rainmaker", "Play crickets", "Play train", "Play white noise", or "Stop".
• 100% Offline & Private: No account, no ads, no analytics, and no tracking.
```

---

## 3. Play Console Policy Declarations

### Data Safety Form
- **Does your app collect or share any of the required user data types?** → **No**
- **Is all of the user data collected by your app encrypted in transit?** → *(N/A when No data is collected)*
- **Privacy Policy URL:** `https://jasonhoesing.github.io/AmbientFlow/privacy-policy.html`

### Foreground Service Permissions Declaration
- **Permission:** `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- **Use case:** User-initiated continuous ambient soundscape and sleep audio playback while the app is in the background or the device screen is locked.
- **Demo video to record on your phone (~15–20 seconds):**
  1. Open AmbientFlow and tap any sound (e.g., Rainmaker or Campfire) to start playback.
  2. Press Home / lock screen so the app runs in the background while audio continues.
  3. Pull down the notification shade showing the active AmbientFlow playback notification and tap **Stop** (and optionally swipe to dismiss).

### App Access, Ads, Content Rating & Target Audience
- **App Access:** All functionality is available without special access / no login required.
- **Ads:** No, my app does not contain ads.
- **Content Rating (IARC):** Everyone / PEGI 3 (no violence, no user-generated content, no purchases, no location sharing).
- **Target Audience:** Select `13–15`, `16–17`, and `18 and over` (avoids Families Policy extra review unless you specifically want to target children under 13).

---

## 4. Store Graphics Included (`store-assets/`)

- `store-assets/play-icon-512.png` — Exact `512 × 512` PNG app icon
- `store-assets/feature-graphic-1024x500.png` — Exact `1024 × 500` PNG feature graphic
- **Screenshots (capture 4–6 directly on your phone):**
  1. Main Playback Deck + collapsed Color Noise + Nature & Travel panels
  2. Expanded Color Noise 2D spectrum pad glowing with a selected noise color
  3. Nature Ambiance with Rainmaker (Tin Roof / Wind / Thunder sliders) or Crickets expanded
  4. Travel Ambience with Airplane Cabin / Train / Boat / Car
  5. Settings & Reliability sheet (Sleep Timer + Bluetooth + Troubleshooting Log button)

---

## 5. Launch Track Checklist

1. Create the app in Google Play Console and finish the **Set up your app** checklist using the answers above.
2. Upload `AmbientFlow-release.aab` to **Testing → Closed testing** (if using a personal Play Developer account created after Nov 2023, invite at least **12 testers** and keep them opted in continuously for **14 days** before clicking **Apply for production**).
3. Organization developer accounts can upload `AmbientFlow-release.aab` directly to **Production**.
