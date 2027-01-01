# Google Play Store Submission Guide — AmbientFlow

Everything below is ready to copy and paste directly into [Google Play Console](https://play.google.com/console).

---

## 1. App Identity & Technical Details

- **App Name:** `AmbientFlow`
- **Package / Application ID:** `io.github.jasonhoesing.ambientflow`
- **Version:** `2.4.0` (`versionCode: 20`)
- **Min / Target SDK:** `minSdk 29` (Android 10) / `targetSdk 36` (Android 16 — meets Google Play's Aug 31, 2026 requirement)
- **Category:** `Health & Fitness` (or `Music & Audio`)
- **Privacy Policy URL:** `https://jasonhoesing.github.io/AmbientFlow/privacy-policy.html`
- **Support / Website URL:** `https://jasonhoesing.github.io/`
- **Release Bundle:** Upload `AmbientFlow-release.aab` (from your private Google Drive `AmbientFlow` folder)
- **Upload Keystore:** Backed up in your private Google Drive `AmbientFlow/Play-Signing-Key-KEEP-PRIVATE` folder (`ambientflow-upload.jks` + `keystore-credentials.txt`). Enroll in **Google Play App Signing** when creating the app in Play Console.

---

## 2. Store Listing Copy

### Short Description (78 / 80 characters)
```text
Seamless ambient soundscapes, 2D color noise & sleep mixer with voice control.
```

### Full Description
```text
AmbientFlow is a distraction-free ambient soundscape and sleep mixer designed for uninterrupted overnight playback on Android.

Designed with a pure #000000 OLED dark interface that adapts cleanly across phones, foldables, and tablets, AmbientFlow combines seamlessly looped CC0 field recordings with a real-time 2D Color Noise spectrum synthesizer so you can craft the exact atmosphere you need for sleep, focus, or travel.

SOUNDSCAPES & LAYERED MIXER
Mix any combination of sounds with independent per-layer volume sliders, and save up to 50 Custom Scenes preserving all assigned audio levels:

• Custom Scenes — Name, save, and instantly load up to 50 custom sound combinations with all layer volumes and settings preserved.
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

### Release Notes (What's New)
```text
AmbientFlow v2.4.0:
• New Custom Scene feature: save and load up to 50 named sound combinations with all assigned audio levels preserved
• Seamless CC0 nature & travel soundscapes plus 2D Color Noise synthesizer
• Screen-off overnight playback with phone-only notification controls and Bluetooth routing indicator
• Responsive single-column (phone) and dual-column (tablet & foldable) layout
```

---

## 3. Play Console Policy Declarations ("App content")

### Data Safety Form
- **Does your app collect or share any of the required user data types?** → **No**
- **Is all of the user data collected by your app encrypted in transit?** → *(N/A when No data is collected)*
- **Privacy Policy URL:** `https://jasonhoesing.github.io/AmbientFlow/privacy-policy.html`

### Foreground Service Permissions Declaration
- **Permission:** `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- **Use case:** User-initiated continuous ambient soundscape and sleep audio playback while the app is in the background or the device screen is locked.
- **Demo video to record on your phone (~15–20 seconds — upload as an unlisted YouTube video or direct link):**
  1. Open AmbientFlow and tap any sound (e.g., Rainmaker or Campfire) to start playback.
  2. Press Home / lock screen so the app runs in the background while audio continues.
  3. Pull down the notification shade showing the active AmbientFlow playback notification and tap **Stop** (and optionally swipe to dismiss).

### Other App Content Declarations
- **App Access:** All functionality is available without special access / no login required.
- **Ads:** No, my app does not contain ads.
- **Advertising ID:** No, my app does not use advertising ID.
- **Content Rating (IARC):** Everyone / PEGI 3 (select **Utility, Productivity, Communication, or Other**; answer **No** to violence, sexuality, language, controlled substances, user interaction, personal info sharing, digital purchases).
- **Target Audience:** Select `13–15`, `16–17`, and `18 and over` (avoids Families Policy extra review unless you specifically want to target children under 13).
- **News apps:** No.
- **Government apps:** No.
- **Financial features:** My app doesn't provide any financial features.
- **Health apps:** Select **Sleep management** (or **My app does not have any health features** if categorizing under `Music & Audio` — `Sleep management` is accurate and lightweight if you want to list under `Health & Fitness`).

---

## 4. Store Graphics Included (`store-assets/` & Google Drive `Play-Store-Assets/`)

- `play-icon-512.png` — Exact `512 × 512` PNG app icon
- `feature-graphic-1024x500.png` — Exact `1024 × 500` PNG feature graphic
- **Screenshots (capture 2–6 directly on your phone — Google Play requires at least 2 phone screenshots):**
  1. Main Playback Deck + collapsed Color Noise + Nature & Travel panels
  2. Expanded Color Noise 2D spectrum pad glowing with a selected noise color
  3. Nature Ambiance with Rainmaker (Tin Roof / Wind / Thunder sliders) or Crickets expanded
  4. Travel Ambience with Airplane Cabin / Train / Boat / Car
  5. Settings & Reliability sheet (Sleep Timer + Bluetooth + Troubleshooting Log button)

---

## 5. Launch Track Checklist

1. **Create App** in [Google Play Console](https://play.google.com/console): Name `AmbientFlow`, Default language `English (United States)`, App or game `App`, Free or paid `Free`.
2. **Finish "Set up your app"** (Dashboard tasks): Paste the Privacy Policy URL, complete Data Safety, Ads, App Access, Content Rating, Target Audience, News/Government/Financial/Health declarations, Store Settings, and Main Store Listing (upload `play-icon-512.png`, `feature-graphic-1024x500.png`, and your phone screenshots).
3. **Upload Bundle**: Go to **Test and release → Testing → Closed testing → Manage track → Create new release**.
   - Keep **Google Play App Signing** enabled (default — Play automatically registers your upload certificate from `AmbientFlow-release.aab`).
   - Upload `AmbientFlow-release.aab` (`v2.4.0`, `versionCode 20`, includes native debug symbols).
   - Complete the **Foreground Service Permissions** (`mediaPlayback`) prompt that appears once the bundle is parsed (paste the short unlisted YouTube demo video link showing Start → Home/Lock → Notification Stop).
4. **Closed Testing (Personal Developer Account Requirement)**:
   - Under the **Testers** tab, add a list of at least **12 testers** (email addresses) and share the opt-in URL with them.
   - Wait for Play review approval of your Closed Test release, then have at least **12 testers stay opted in continuously for 14 days**.
   - After 14 days, **Apply for production** unlocks on the Dashboard and you can promote `AmbientFlow` straight to **Production**!

