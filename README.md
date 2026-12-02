# Pomodoro

**Minimal focus timer with synced daily calendar & cycle stats**

A clean, distraction-free Android Pomodoro timer app built to help you stay focused, track your daily sessions, and visualize your productivity over time.

---

## Features

- **Focus / Short / Long Break Modes:** Switch seamlessly between focused work sessions, short breaks, and long breaks.
- **+1 Min Quick Extension:** Need a little extra time to wrap up a task? Add a minute on the fly with a single tap.
- **Google Sign-In & Synced Daily Calendar:** Sign in with your Google account to sync your completed Pomodoro sessions with your daily calendar.
- **Activity Heatmap & Weekly Cycle Stats:** Track your consistency with a visual activity heatmap and weekly cycle statistics.

---

## Screenshots

| Sign In | Focus Timer | Activity & Stats |
| :---: | :---: | :---: |
| <img width="260" alt="Login Screen" src="https://github.com/user-attachments/assets/5a77ee28-0ab7-46c7-ac50-3c91c0be938a" /> | <img width="260" alt="Timer Screen" src="https://github.com/user-attachments/assets/df0f248f-68aa-4d73-9051-bb38a80ab2c6" /> | <img width="260" alt="Stats Screen" src="https://github.com/user-attachments/assets/a311c35b-2ec9-4a7d-a5dc-4ff7bf017370" /> |


---

## Download APK

### Option 1: GitHub Releases
1. Go to the [Releases](https://github.com/manven-4321/pomodora-app-apk/releases) page.
2. Download the latest `.apk` file under **Assets**.
3. Open the downloaded file on your Android device (Android 7.0 / API 24 or higher) and allow installation from unknown sources if prompted.

### Option 2: GitHub Actions Artifacts
1. Open the [Actions](https://github.com/manven-4321/pomodora-app-apk/actions) tab in this repository.
2. Select the latest successful **Build Android APK** workflow run.
3. Scroll down to the **Artifacts** section and download the debug APK archive, then extract and install the `.apk` on your device.

---

## Build from Source

### Prerequisites
- **Android Studio** (latest stable version recommended) or **JDK 17+**
- **Android SDK** (`compileSdk 36`, `targetSdk 36`, `minSdk 24`)

### Using Android Studio
1. Clone the repository:
   ```bash
   git clone https://github.com/manven-4321/pomodora-app-apk.git
   cd pomodora-app-apk
   ```
2. Open the project folder in **Android Studio**.
3. Let Gradle sync and download dependencies.
4. Connect an Android device or start an emulator, then click **Run** (`Shift + F10`).

### Using Gradle (CLI)
1. Clone the repository:
   ```bash
   git clone https://github.com/manven-4321/pomodora-app-apk.git
   cd pomodora-app-apk
   ```
2. Build the debug APK:
   ```bash
   ./gradlew assembleDebug
   ```
   *(On Windows, use `gradlew.bat assembleDebug`.)*
3. Find the generated APK at:
   ```
   app/build/outputs/apk/debug/app-debug.apk
   ```
