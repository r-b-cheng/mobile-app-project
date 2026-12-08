# Snake — Android game

A native Java Android implementation of classic Snake for a mobile application development project. The 20 × 20 grid contains a three-segment snake at the start. Tap the directional buttons or swipe the board to steer. Food increases the score and length. A wall or body collision ends the game. Pause, resume, restart, replay and a locally saved best score are supported. No levels are required.

## Build and verify

The GitHub Actions workflow builds an installable debug APK, runs Java rule tests, and plays the game on an Android API 34 emulator using ADB touch input. Its artifact includes the APK, actual screenshots, UI hierarchy dumps and test logs. Open the latest successful Actions run and download `snake-android-evidence`.

With Android SDK 35, JDK 17 and Gradle 8.9 available, run `gradle :app:assembleDebug`.
