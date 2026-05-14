# MedsEye 👁

**AI Drug Safety · Lebanon**

> A privacy-first Android app that identifies medications from drug-box photos and explains them in Lebanese Arabic — entirely offline using Gemma 4 on-device AI.

![MedsEye Card](card.png)

---

## The Problem

In Lebanon, patients — especially the elderly and those with limited literacy — struggle to understand drug packaging often printed in English, French, or dense medical jargon. With unreliable internet access across much of the country, cloud-based tools are not an option.

MedsEye solves this with a single camera scan: identify the drug, verify it against official Lebanese health authority data, and explain it in plain Arabic. All on-device. No internet. No accounts.

---

## What It Does

| Step | Description |
|---|---|
| 📷 **Scan** | Point your camera at any drug box or label |
| 🔍 **Identify** | Gemma 4 multimodal vision extracts the drug name from packaging |
| ✅ **Verify** | Cross-references against the Lebanese Ministry of Health drug registry |
| 🗣️ **Explain** | Plain Lebanese-dialect Arabic explanation of usage and dosage |
| 🔊 **Listen** | Full text-to-speech readout for visually impaired or low-literacy users |
| 📋 **History** | Persistent local scan history for all identified medications |

---

## How It Works — Technical

### Gemma 4 on-device with LiteRT-LM

The app uses the **LiteRT-LM** framework (`com.google.ai.edge.litertlm`) to run a quantized **Gemma 4 E2B** model directly on the device. The model file (`.litertlm` format) is bundled in `app/src/main/assets/` and loaded via memory-mapping — no network calls, ever.

The vision pipeline works in two passes:
1. **Vision pass** — Gemma 4 multimodal receives the drug-box photo and a structured prompt instructing it to act as a "Medical Label Parser," returning a clean JSON object with the drug name.
2. **Text pass** — A follow-up prompt generates the full Arabic explanation, grounded in the verified registry entry.

### Local Drug Registry

A Room/SQLite database seeded with official Lebanese health authority data serves as the ground truth. After Gemma identifies the drug name, a fuzzy-match query finds the official record — handling OCR typos and name variants. The verification result determines the safety badge shown to the user (`Verified`, `Warning`, `Suggestion`, or `Not Found`).

### Architecture

```
CameraX → Bitmap → GemmaInferenceManager (LiteRT-LM)
                          ↓
                   DrugRepository (Room)
                          ↓
               PrescriptionViewModel (Hilt + StateFlow)
                          ↓
                 Jetpack Compose UI (100% Compose)
                          ↓
                  ArabicTtsManager (TTS)
```

**Stack:** Kotlin · Jetpack Compose · Hilt · Room · CameraX · LiteRT-LM · Gemma 4

---

## Model Setup

> ⚠️ The Gemma 4 model file (2.4 GB) is **not included** in this repository due to its size. You must download it separately.

1. Download `gemma-4-E2B-it-litert-lm` from [HuggingFace LiteRT Community](https://huggingface.co/litert-community)
2. Rename it to `gemma4_multimodal.litertlm`
3. Place it at: `app/src/main/assets/gemma4_multimodal.litertlm`
4. Build and run

See [`app/src/main/assets/MODEL_SETUP.txt`](app/src/main/assets/MODEL_SETUP.txt) for full hardware requirements and build notes.

**Hardware requirements:**
- Minimum: Snapdragon 8 Gen 2 / Dimensity 9200 · 8 GB RAM
- Optimal: Snapdragon 8 Elite / Tensor G4 · 12 GB RAM

---

## Privacy

- `INTERNET` permission is **not declared** in the manifest
- No analytics, no crash reporting, no remote calls
- All data (scan history, photos) stays on-device
- Scan history can be deleted from within the app

---

## Project Structure

```
app/src/main/java/com/kanzati/prescriptioneye/
├── ai/
│   └── GemmaInferenceManager.kt     # LiteRT-LM inference, two-pass pipeline
├── camera/
│   └── CameraManager.kt             # CameraX capture
├── data/
│   └── db/
│       ├── DrugDatabase.kt          # Room database
│       ├── DrugEntity.kt            # Lebanese registry entry
│       ├── DrugDatabaseSeeder.kt    # Official data seeding
│       └── ScanHistoryEntity.kt     # Per-scan history record
├── domain/
│   ├── model/
│   │   ├── DrugVerificationResult.kt
│   │   └── PrescriptionUiState.kt
│   └── repository/DrugRepository.kt
├── tts/
│   └── ArabicTtsManager.kt          # Lebanese Arabic TTS
├── ui/
│   ├── components/
│   │   └── PrescriptionResultCard.kt
│   └── screens/
│       ├── MainScreen.kt            # Root screen + camera UI
│       ├── HistoryScreen.kt         # Scan history list
│       ├── HistoryDetailScreen.kt   # Full detail for a past scan
│       └── AboutScreen.kt           # About / developer info
└── ui/viewmodel/
    └── PrescriptionViewModel.kt     # Hilt ViewModel, core logic
```

---

## Hackathon

**Gemma 4 Good Hackathon · 2025**

This project was built for the Gemma 4 Good Hackathon, demonstrating that frontier AI can serve as a vital utility in underserved and connectivity-limited regions.

---

## Developer

**Ziad Khazzaka** — Full-Stack App Developer
*iOS · Android · .NET · React · macOS*
Zahle, Beqaa Governorate, Lebanon

Founder of **KANZATI – Ziad Khazzaka & Co.**

- 🌐 [kanzati.com](https://www.kanzati.com)
- 💼 [LinkedIn](https://www.linkedin.com/in/ziad-khazzaka-788526362)
- 🐙 [GitHub](https://github.com/zkhazaka/MedsEye)

---

## License

This project is submitted as part of the Gemma 4 Good Hackathon. Source code is provided for evaluation purposes.
