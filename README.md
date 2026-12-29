# TourNote

**TourNote** turns apartment-tour conversations into organized notes. Record the conversation with the leasing agent (or upload an audio file), and TourNote uses the **Google Gemini API** to produce a transcript, a summary, the key facts (rent, deposit, fees, lease length, pets, parking, agent contact) and the **important dates**, which you can add to your phone's calendar with one tap. Every tour is saved in **Cloud Firestore**, so you can review past tours.

Final project for Android Application Development (Fall 2026), by **Yunyu Guo**.

---

## The problem
During an apartment tour, a leasing agent shares many details at once: rent, fees, lease terms, move-in dates and the deadline to sign. These are easy to forget or mix up between properties, and missing a signing deadline can cost you the apartment.

## Features
- **Record** a tour with the microphone (start / pause / resume / stop, with a timer), or **upload** an existing audio file (MP3, WAV, AAC, AIFF)
- **AI analysis with Gemini**: transcript, short summary, and structured fields extracted in a single request
- **Key dates** (application due, signing deadline, move-in) pulled from the conversation, resolved to real dates
- **Add to Calendar**: opens the calendar app with a pre-filled all-day event
- **History**: every tour from Firestore, newest first, updating live, with the next upcoming deadline on each card
- Delete with **Undo** (History) or a confirmation dialog (Summary)
- Error handling: automatic retry when Gemini is busy (HTTP 503/429), clear messages for network or API-key problems, a 30-minute recording limit

## Screens
| Screen | Purpose |
|---|---|
| **Record** (tab) | Name the property, record or upload audio, and analyze it |
| **Summary & Key Dates** | Key facts, summary, key dates with **Add to Calendar**, collapsible transcript, delete. Opens automatically after analysis, or by tapping a tour in History. |
| **History** (tab) | Live list of all saved tours from Firestore |

---

## Technologies
- **Kotlin**, **Jetpack Compose**, **Material 3**
- **MVVM**: ViewModels exposing `StateFlow`, one Repository
- **Navigation Compose**: bottom navigation bar + `summary/{tourId}` route with an argument
- **Kotlin Coroutines & Flow** (`callbackFlow`, `stateIn`)
- **Retrofit + Gson**: Gemini REST API
- **Firebase Cloud Firestore**
- Android platform: **MediaRecorder** (audio recording), **Activity Result APIs** (microphone permission, file picker), **CalendarContract** insert intent

### External API: Google Gemini
- Docs: https://ai.google.dev/gemini-api/docs (audio: https://aistudio.google.com/docs/audio)
- Endpoint: `POST https://generativelanguage.googleapis.com/v1beta/interactions` (Interactions API)
- The app sends the audio inline as Base64, plus a prompt that asks for a fixed set of JSON fields and dates in `YYYY-MM-DD` format (`response_format: application/json`). Today's date is included in the prompt, so phrases like "January 15th" resolve to the correct year.
- Model: `gemini-3.5-flash-lite`, set in `TourRepository.MODEL`

---

## Architecture

```
 Compose screens      RecordScreen   SummaryScreen   HistoryScreen
                           │               │               │   observe StateFlow,
                           ▼               ▼               ▼   send user actions
 ViewModels          RecordViewModel  TourViewModel  HistoryViewModel
                           └───────────────┼───────────────┘
                                           ▼
 Repository                         TourRepository        ← single source of truth
                              ┌────────────┴────────────┐
                              ▼                         ▼
 Data sources      Gemini API (Retrofit)        Cloud Firestore ("tours")
```

**Analyze flow:** RecordScreen → `RecordViewModel.analyze()` → `TourRepository.analyzeAudio()` (Gemini) → `saveTour()` (Firestore) → navigate to `summary/{tourId}` → `TourViewModel` loads the tour with `getTour()`.

**Live history:** Firestore `addSnapshotListener` → `callbackFlow` in `TourRepository.observeTours()` → `stateIn` in `HistoryViewModel` → `collectAsStateWithLifecycle()` in `HistoryScreen`.

## Project structure
```text
app/src/main/java/com/example/finalproject_fall26/
├── MainActivity.kt              # Scaffold + bottom navigation bar
├── audio/
│   └── AudioRecorder.kt         # MediaRecorder wrapper (AAC)
├── data/
│   ├── remote/
│   │   ├── api/                 # RetrofitInstance, GeminiApiService
│   │   └── model/               # Gemini request/response classes, TourAnalysis
│   ├── firebase/
│   │   └── Tour.kt              # Firestore document model (Tour, KeyDate)
│   └── repository/
│       └── TourRepository.kt    # Gemini + Firestore
├── viewmodel/                   # RecordViewModel, TourViewModel, HistoryViewModel
├── util/
│   └── CalendarHelper.kt        # CalendarContract insert intent
└── ui/
    ├── navigation/              # NavGraph (routes), BottomNavBar
    ├── screens/                 # RecordScreen, SummaryScreen, HistoryScreen
    ├── components/              # InfoRow, KeyDateRow, formatting helpers
    └── theme/
```

## Firestore data model
Collection `tours`, one document per tour:

| Field | Type | Notes |
|---|---|---|
| `propertyName` | string | From the name field, or detected by Gemini |
| `createdAt` | number | Milliseconds since epoch; History is ordered by it |
| `transcript`, `summary` | string | |
| `rentMonthly`, `deposit` | number / null | null = not mentioned |
| `fees`, `petPolicy`, `parking`, `agentContact` | string / null | |
| `leaseLengthMonths` | number / null | |
| `keyDates` | array of `{ date: "YYYY-MM-DD", description, type }` | `type`: `signing_deadline`, `application_due`, `move_in`, `other` |

---

## Setup

### Requirements
- Android Studio (recent version), JDK 11+
- An emulator or device running Android 7.0 (API 24) or newer. For **Add to Calendar**, use an emulator image **with Google Play**, signed in to a Google account.

### 1. Gemini API key
1. Create a key at https://aistudio.google.com/apikey.
2. Add it to `local.properties` in the project root (this file is not committed):
   ```properties
   GEMINI_API_KEY=your_key_here
   ```
3. Sync Gradle. The key is exposed to the app as `BuildConfig.GEMINI_API_KEY`.

### 2. Firebase
1. Create a project in the [Firebase Console](https://console.firebase.google.com/).
2. Add an **Android app** with the package name `com.example.finalproject_fall26`.
3. Download `google-services.json` and place it in `app/` (not committed).
4. Create a **Cloud Firestore** database. For development, start in **test mode**.

### 3. Run
1. Open the project in Android Studio and sync Gradle.
2. Run the `app` configuration on an emulator or device.
3. **Emulator microphone:** Extended controls (⋯) → **Microphone** → enable "Virtual microphone uses host audio input". It turns off when the emulator restarts. On macOS, also allow microphone access for Android Studio / the emulator in System Settings → Privacy & Security → Microphone.
4. No microphone? Tap **Use sample recording** (bundled `res/raw/test_tour.aiff`) or **Upload audio file**.

### Permissions
- `INTERNET`: Gemini and Firestore
- `RECORD_AUDIO`: requested at runtime when you tap **Record**
- No calendar permission is needed: the calendar app saves the event.

---

## Limitations & next steps
- The Gemini key is built into the app through `BuildConfig`, which is acceptable for a class project. A production app should call Gemini through a backend or Firebase AI Logic so the key isn't in the APK.
- Firestore currently uses test-mode rules. Next step: **Firebase Authentication**, with rules so each user sees only their own tours.
- Inline audio is limited to about 20 MB per request, so recordings stop automatically at 30 minutes.
- Planned: a **Compare** screen to view 2–3 tours side by side, and editing fields Gemini got wrong.
