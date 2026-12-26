# Dark Sound for Android

The Android app of [Dark Sound](../dark-sound-web/README.md): a small Java shell (Android 8 and later, with an up-to-date Android System WebView, and a phone with a
gyroscope) around the page in `assets/`. It tells the page which way you turn and keeps the screen on during a test. It has no internet permission.

`assets/` is a copy. Change `../dark-sound-web`, then run `python3 ../dark-sound-web/tools/sync_apps.py`.

Build: `./build_apk.sh` makes `dark-sound.apk`. Install: `adb install -r dark-sound.apk`.

Tested in the emulator with a simulated gyroscope (turning right and left, upright and flat, and tilting). Not tested on a real phone yet.
