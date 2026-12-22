# VaniFlow — Free Mobile Wispr Flow Alternative

A completely free, minimal, cute **sky-blue & frosted-white glassmorphism** voice dictation app for mobile—built to match and beat Wispr Flow (`$12/mo`) for **₹0 / $0 forever**.

## Download for Android (v2.1.0 — Play Protect Safe)

**[⬇ Download `VaniFlow-v2.1.0.apk` (9.4 MB, Android 8.0+)](https://raw.githubusercontent.com/gromolabs/VaniFlow/main/VaniFlow-v2.1.0.apk)**

> **Why v2.1.0?** Google Play Protect's *Enhanced Fraud Protection* (enabled in India and several regions) automatically hard-blocks **any** sideloaded APK that declares `BIND_ACCESSIBILITY_SERVICE`. v2.1.0 removes that manifest declaration so it installs cleanly with Play Protect **left ON**, while keeping the full system-wide **VaniFlow Voice Keyboard** (direct voice typing in WhatsApp, Gmail, ChatGPT, Slack, Instagram + **Unlimited Clipboard Vault**) and **Floating Cloud Mic Bubble** (one-tap dictate + auto-copy)!

## Highlights
- **Voice Keyboard + Unlimited Clipboard Vault**: Direct voice-to-text inside every app (`VaniFlow Voice`), live animated waveform, 6 tone modes, globe switch, and a `Clip` drawer storing pinned & recent clipboard items forever.
- **Floating Sky-Blue Cloud Bubble**: Optional draggable mic bubble hovering over any app — tap to dictate, auto-copies polished text to clipboard.
- **Per-App Auto-Tone**: Automatically adapts tone inside WhatsApp (`Chat`), Gmail (`Email`), ChatGPT/Keep (`Notes`), and GitHub (`Code`).
- **100% Free Dual Engine**:
  - **On-Device Free** (default): zero signup, zero API keys, instant offline-capable dictation + smart local cleanup.
  - **Groq Turbo AI** (optional free key from `console.groq.com/keys`): Whisper Large v3 Turbo + Llama 3.3 (~0.3s) across English, Hindi, Hinglish, Bengali, Tamil, Telugu, and 90+ languages.
- **Smart Cleanup**: removes `um`/`uh`/`basically`/stutters, fixes self-corrections (`3 no wait 4 -> 4`), handles spoken punctuation, custom dictionary, voice snippets, and 6 tone modes (`Auto`, `Chat`, `Email`, `Formal`, `Notes`, `Code`).

## Quick Setup & Guide
See [USER_GUIDE.md](USER_GUIDE.md) for simple step-by-step setup instructions in **English & বাংলা**.

## iPhone / Web PWA
The installable mobile web app lives in [`web/`](web/index.html) (`manifest.json`, `sw.js`, `icon.svg`).
