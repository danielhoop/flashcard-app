# Card Learning

A Kotlin/Jetpack Compose Android app for practising foreign-language words and sentences.

## Build

Open the project in Android Studio, or run:

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Practice flow

Each session contains two rounds. The first presents every card once in random order. The
second has the same length and, where the set size permits it, presents cards missed in the
first round three times while randomly displacing cards that were answered correctly.

The timer counts active answering time only. Typing or submitting an answer opens a
30-second activity window; it pauses when that window expires, the app goes to the
background, the user leaves a session, or the session finishes.
