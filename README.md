# Notis

Sheet music for choir singers on an Android tablet (built for the Lenovo Idea Tab 11).

- Each concert is a folder of songs (PDFs), kept in program order.
- Add music with **Add files** (Google Drive, Downloads, any file app), **Scan** (camera, saved as PDF), or **Share → Notis** from WhatsApp, Gmail, or Drive. Photos become PDF pages.
- Sheets open full page in portrait. Swipe or tap the left or right edge to turn pages. Song tabs across the top switch songs.
- The piano button opens a one-octave keyboard (C4 to C5) to take a starting tone.
- The pen button turns on notes: the stylus draws, fingers still turn pages. Pen colors, highlighter, eraser (or the pen's eraser end), undo, and clear page. Notes are saved next to the PDF and never change the original file.

## Build

Needs JDK 17+ and the Android SDK (platform 36).

```sh
./gradlew assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest
```

Install on the tablet with `adb install -r app/build/outputs/apk/debug/app-debug.apk`, or copy the APK to it and open it (allow installing from unknown sources).
