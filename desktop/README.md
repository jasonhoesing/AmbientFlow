# AmbientFlow Desktop (Windows, macOS & Linux)

Offline-first desktop edition of **AmbientFlow** sharing the exact same 34 CC0 48 kHz stereo audio loops, **Outfit** typography, and real-time 2D Color Noise + Blizzard DSP engine.

## Adaptive Multi-Column Scaling
Resizes fluidly across tiling window managers (**Omarchy / Hyprland**), **GNOME**, **KDE Plasma**, **macOS**, and **Windows** with **independent scrolling per column**:
- **`< 700 px`** (narrow tiled window): 1 column
- **`700 – 1219 px`** (laptop / half-screen tile): **2 independently scrollable columns** (Controls & Color Noise | Nature & Travel)
- **`>= 1220 px`** (widescreen / ultrawide monitor): **3 independently scrollable columns** (Controls & Color Noise | Nature Ambiance | Travel Ambience)

## Download & Install

Prebuilt packages for every platform are published on [GitHub Releases](https://github.com/jasonhoesing/AmbientFlow/releases):

- **Any Linux Distro (Universal — Omarchy, Arch, GNOME, KDE, Ubuntu, Fedora, Mint, NixOS):**
  Download `AmbientFlow-*-linux-x64.AppImage`, mark executable (`chmod +x AmbientFlow-*.AppImage`), and run it. Automatically uses native **Wayland** with crisp fractional HiDPI scaling (`--ozone-platform-hint=auto`) and falls back seamlessly to X11.
- **Omarchy / Arch Linux:**
  Install the native `.pacman` package (`sudo pacman -U AmbientFlow-*-linux-x64.pacman`) or build from [`linux/PKGBUILD`](linux/PKGBUILD) (`makepkg -si`).
- **Ubuntu / Debian / Pop!_OS / Linux Mint (GNOME & KDE):**
  `sudo apt install ./AmbientFlow-*-linux-x64.deb`
- **Fedora / openSUSE / RHEL (GNOME & KDE):**
  `sudo dnf install ./AmbientFlow-*-linux-x64.rpm`
- **Windows (10/11 x64 & ARM64):**
  Run `AmbientFlow-*-win-x64-setup.exe` (or the portable `.exe`).
- **macOS (Apple Silicon & Intel):**
  Open `AmbientFlow-*-mac-arm64.dmg` (Apple Silicon) or `AmbientFlow-*-mac-x64.dmg` (Intel) and drag **AmbientFlow** to Applications.

## Run or Build Locally

```bash
cd desktop
npm install
npm start            # Syncs shared CC0 audio/fonts from ../app and launches AmbientFlow
npm test             # Verifies all 34 CC0 samples, fonts, and DSP/preset math
npm run pack:linux   # Builds AppImage, .deb, .rpm, .pacman, and .tar.gz in desktop/dist/
```
