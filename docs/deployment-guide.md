# AuraFit — Production Deployment Guide

## 1. Local Offline Build & Release Signing (APK + Play Store AAB)

### Step A: Generate your release keystore (one-time)
```powershell
keytool -genkey -v -keystore aurafit-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias aurafit
```
Copy `keystore.properties.example` to `keystore.properties` (git-ignored) and fill in your keystore credentials.

### Step B: Build signed, R8-minified Release APK & Play Store AAB
```powershell
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleRelease   # Output: app/build/outputs/apk/release/app-release.apk
.\gradlew.bat bundleRelease     # Output: app/build/outputs/bundle/release/app-release.aab
```

---

## 2. Optional Cloud Backend Deployment (Supabase + Secure Gemini Proxy)

1. Create a free Supabase project at https://supabase.com.
2. Run [001_aurafit_schema.sql](../backend/supabase/migrations/001_aurafit_schema.sql) in the Supabase SQL Editor (creates tables + strict Row-Level Security).
3. Deploy the server-side Gemini Edge Function so your `GEMINI_API_KEY` never ships inside the APK:
   ```bash
   supabase login
   supabase link --project-ref <YOUR_PROJECT_REF>
   supabase secrets set GEMINI_API_KEY=<YOUR_AI_STUDIO_KEY>
   supabase functions deploy generate-workout
   ```
4. In AuraFit **Settings → Supabase Cloud Sync & AI Proxy**, enter your Supabase URL, Anon Key, and user JWT token, then tap **Sync Now**. WorkManager automatically syncs offline logs whenever connectivity returns.
