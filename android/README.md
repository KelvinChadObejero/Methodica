# Methodica Android

Flow Builder lists saved flows with Select and Delete controls. New and edited flows must total at least five minutes before Save Flow or Start Timer is enabled. Delete requires confirmation, allows an empty library, and preserves session history. Saved flow changes persist privately on the device, including deletion of the last flow. New Flow creates a separate flow instead of replacing the selected one.

Open this directory in Android Studio, or set `ANDROID_HOME` to your Android SDK and use the Gradle wrapper. The repository's daemon toolchain configuration provisions its required JDK.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug :app:lintDebug
# With an emulator or Android device connected:
.\gradlew.bat :app:connectedDebugAndroidTest
```

In Timer, optionally add a lesson title and notes. Upload a `.txt` or `.md` file (64 KB / 50,000 characters maximum) to enable a short recall quiz at the end. Material needs at least one sentence with six words. Complete the missing-word questions, or skip the quiz, to save. Quiz time and paused time do not count toward the five-minute running-time minimum. Skipping a timer block is available only when enough time remains to reach five minutes.

Saved sessions retain lesson notes, uploaded text, quiz answers and reflections in the app's private device storage and can be reopened in History. An unfinished run and its notes live in the ViewModel and survive configuration changes; recovery after the app process is closed is not implemented. Native account synchronization remains planned. The website and Android app currently use separate workspaces.

Unit tests cover minimum duration, skip boundaries, duplicate saves, optional material and quiz answers. Emulator tests check saved-data round trips, preservation of unreadable storage, and rendering the timer/quiz in both themes.
