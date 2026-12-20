# Settings for AI agents

Every TVFreedom setting lives in one JSON file. The format is
[settings.schema.json](settings.schema.json); [settings.example.json](settings.example.json) is an
example. TVFreedom has no account, so this file is the whole phone app configuration.

The schema describes every setting: what it does, its allowed values and its default.
[settings.defaults.json](settings.defaults.json) has the settings at their fresh-install values, a
starting point to fill in. Importing a file overwrites every setting it lists, so use the defaults
file whole only on a fresh install; on an install already in use, ask the app for
`settings.current.json` (below) or send only the settings to change. On a fresh install, open the
app once first so its settings folder exists.

The file covers the phone app: AI choice, the Claude API key (exported in plain text), debloat
options, Remote shortcuts, apps to keep, and a custom debloat list. Saved TVs, run history and home
screen designs are not settings and are not in it.

The TVFreedom home screen on the TV has its own settings. TVFreedom sets them when it installs the
home screen; an agent can also read or set them with the `ConfigReceiver` broadcast described in
`launcher/app/src/main/java/io/github/raghavsatyadev/tvfreedom/home/ConfigReceiver.kt` (run it
with `adb -s <tv> shell am broadcast ...`; with no extras it only reports the current values).

## Android over adb

The app reads and writes the file in its own external files folder. Only the app and adb can write
there, so no permission or exported component is involved.

```sh
PKG=io.github.raghavsatyadev.tvfreedom   # debug builds: io.github.raghavsatyadev.tvfreedom.debug
DIR=/sdcard/Android/data/$PKG/files

# Read every current setting: ask for the file, open the app, pull it while the app is on screen
adb shell touch $DIR/settings-export.request
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1
sleep 3; adb pull $DIR/settings.current.json

# Change settings: send only the fields to change, or a whole exported file
adb push my-settings.json $DIR/settings-import.json
adb shell monkey -p $PKG -c android.intent.category.LAUNCHER 1   # applied when the app resumes

# Check what happened
adb pull $DIR/settings-import.result.json
```

`settings-import.result.json` looks like
`{"ok": true, "applied": ["..."], "ignored": [], "errors": []}`. A field that fails a check is
listed in `errors` and skipped; the other fields still apply. Unknown keys are listed in `ignored`.
The dropped file is deleted after the import.

`settings.current.json` is plain text, so the app writes it only when `settings-export.request` is
there, and deletes it when the app leaves the screen.

The folder is created the first time the app starts, so open the app once before the first push. If
the app is already on screen, send it to the background and back to apply a new file.
