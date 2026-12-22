# VaniFlow — Free Mobile Wispr Flow Alternative

A completely free, minimal, cute **sky-blue & frosted-white glassmorphism** voice dictation app for mobile—built to match and beat Wispr Flow Android (`$12/mo`) for **₹0 / $0 forever**.

## Download for Android (v2.0.0)

**[⬇ Download `VaniFlow-v2.0.0.apk` (9.4 MB, Android 8.0+)](https://github.com/gromolabs/VaniFlow/releases/download/v2.0.0/VaniFlow-v2.0.0.apk)**

*(Universal APK, APK Signature Scheme v2 verified. On your phone, tap the downloaded file and allow "Install unknown apps" if Android asks.)*

## Highlights
- **Wispr Flow Mode (Keep Gboard / Samsung Keyboard)**: Uses `VaniFlowAccessibilityService` + floating sky-blue cloud bubble to auto-appear when typing, hide on password fields, switch tone per app, and **paste polished text directly at your cursor**.
- **Voice Keyboard + Unlimited Clipboard Vault**: Optional built-in keyboard (`VaniFlow Voice`) with a `Clip` drawer storing pinned & recent clipboard items with unlimited expiry.
- **Per-App Rules**: Auto-switch tone per app (`WhatsApp -> Chat`, `Gmail -> Email`, `ChatGPT/Keep -> Notes`, `GitHub -> Code`) and exclude banking/game apps in 1 tap.
- **100% Free Dual Engine**:
  - **On-Device Free** (default): zero signup, zero API keys, instant offline-capable dictation + smart local cleanup.
  - **Groq Turbo AI** (optional free key from `console.groq.com/keys`): Whisper Large v3 Turbo + Llama 3.3 (~0.3s) across English, Hindi, Hinglish, Bengali, Tamil, Telugu, and 90+ languages.
- **Smart Cleanup**: removes `um`/`uh`/`basically`/stutters, fixes self-corrections (`3 no wait 4 -> 4`), handles spoken punctuation, custom dictionary, voice snippets, and 6 tone modes (`Auto`, `Chat`, `Email`, `Formal`, `Notes`, `Code`).

## Quick Setup & Guide
See [USER_GUIDE.md](USER_GUIDE.md) for simple step-by-step setup instructions in **English & বাংলা**.

## iPhone / Web PWA
The installable mobile web app lives in [`web/`](web/index.html) (`manifest.json`, `sw.js`, `icon.svg`).
