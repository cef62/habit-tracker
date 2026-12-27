# Habit tracker

An Android app that counts how often you repeat a habit each day, such as cigarettes smoked or glasses of water, with
an optional daily limit or goal and a home screen widget. It is installed over adb or from a shared APK, not a store.

## Install on a phone

Turn on USB debugging, connect the phone, then on the Mac:

```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17 ANDROID_HOME=/opt/homebrew/share/android-commandlinetools
./gradlew installDebug
```

To share the app, build it with `./gradlew assembleDebug` and send `app/build/outputs/apk/debug/app-debug.apk`. Always
build on the same Mac: an APK signed with another key does not update an installed copy.

There is no cloud backup. Android 12 and later may still copy the data in a direct phone-to-phone transfer. Uninstalling
the app deletes it from the phone.

The website is at https://cef62.github.io/habit-tracker/. Its source is in `site/`.

## Development

Status: first version, redesigned. See `docs/` for decisions and project context, and `CONTRIBUTING.md` for how to work on it.

## License

MIT, see [LICENSE](LICENSE). The Rubik font has its own licence, the
[SIL Open Font License](app/src/main/assets/rubik-OFL.txt).
The agent rules in `AGENTS.md`, `.github/` and `.opencode/` include text from
[Caveman](https://github.com/JuliusBrussee/caveman) and [Ponytail](https://github.com/DietrichGebert/ponytail), under
their own licences.
