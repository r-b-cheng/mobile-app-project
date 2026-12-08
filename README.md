# Mobile App Project

Cloud-only Android development capability probe. The initial app is a minimal counter used to verify APK compilation, emulator installation, touch input and screenshot/log artifacts on GitHub-hosted runners. No personal device or self-hosted runner is required.

The CI workflow builds `app-debug.apk`, launches an Android emulator, and runs `ci/smoke.sh`. A passing smoke test requires the counter to change after a real ADB touch event. Download APK, screenshots, UI dumps and logs from the Actions run artifacts.
