# AuraFit

**AI-Powered Workout Planning, Training, and Progress Tracking** — Native Android application built with Kotlin, Jetpack Compose, Material 3, Room, DataStore, and Gemini AI.

## Core Modules (Tier 1 MVP)
- **Plan:** 5,632-exercise OpenGym text catalogue (search, muscle/equipment/type filters, favorites, custom exercises, alternatives), Routine Builder (create, edit, duplicate, delete, reorder, customize sets/reps/rest), 4 editable starter templates (PPL, Upper/Lower, Full Body, 5×5), and Weekly Planner.
- **AI Workout Generator:** Gemini REST integration with structured JSON schema output, safety system prompt, strict response validation, automatic retry, editable pre-save review, and offline template fallback.
- **Train:** Guided Active Workout with prefilled previous performance, immediate Room persistence per set, swap exercise picker, configurable Rest Timer (auto-start, pause/resume/skip/±15s), and Workout Summary with feedback.
- **Progress & History:** Double Progression recommendations (accept to update routine target weights), deterministic Personal Record detection (max weight, best reps at weight, estimated Epley 1RM, longest hold), exercise weight progression chart, weekly frequency chart, consistency heatmap, and workout history.

## Setup
1. Copy `local.properties.example` to `local.properties` and set `sdk.dir` and (optionally) `GEMINI_API_KEY`. You can also enter or override your Gemini API key inside **Settings → Gemini AI Settings**.
2. Build & test:
   ```powershell
   .\gradlew.bat testDebugUnitTest
   .\gradlew.bat assembleDebug
   ```

## Dataset Attribution
See [NOTICE.md](NOTICE.md). Exercise text metadata is derived from [openGym](https://github.com/DuarteSantos8/openGym) (AGPL-3.0 / MIT `exercisedb` text entries). No visual media from openGym or GymVisual is included.
