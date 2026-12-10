# Workout

Personal gym tracker for Android (Kotlin, Jetpack Compose, Room). The design and product rules are in
`design/`; the Today screen's calendar and body weight card are in `design/today-calendar-weight/`.

## Build and install

    .\build.ps1 assembleRelease
    C:\Android\platform-tools\adb.exe install -r app\build\outputs\apk\release\app-release.apk

The phone needs USB debugging on. You can also copy the APK to the phone and open it.

The APK is signed with this PC's debug key (`%USERPROFILE%\.android\debug.keystore`). Keep that file:
an APK signed with a different key can't update the installed app without uninstalling it, which
deletes its data.

## Test

    .\build.ps1 :core:test :app:testDebugUnitTest

Screen renders are written to `app\build\screens`.

## CI/CD (GitHub Actions)

`.github/workflows/ci.yml` runs the tests and builds the APK on every push to `main` and every pull
request. The APK is attached to the run as `workout-apk`.

Pushing a tag such as `v1.0.0` also publishes a GitHub release with the APK:

    git tag v1.0.0
    git push origin v1.0.0

For a CI-built APK to update the app on your phone, it must be signed with the same key as your local
builds. Add that key once as a repository secret (PowerShell):

    [Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | gh secret set SIGNING_KEYSTORE_BASE64

Without the secret, pushes still build (signed with a throwaway key) and tag releases fail on purpose.

## Layout

- `core/` plain Kotlin: data model, PR rule, stats, CSV. No Android needed to test it.
- `app/` screens (`ui/`), Room storage (`data/`).

## Behaviour the design didn't specify

- Week streak counts consecutive weeks with at least one workout; an empty current week doesn't break it.
- The first time you do an exercise is not counted as a new PR.
- Weights are stored in kg and converted for display.
- Export covers finished workouts and, as a second file, body weight. Not routines or settings.
- Import reads this app's two CSV files, and Strong and Hevy exports. Days and workouts already
  here are left as they are.
- The calendar's week starts on the day chosen in Settings.
- To fix or remove an earlier weigh-in, open the weight sheet and tap the date.
- Hold a routine on "Start a workout" to edit it. Hold a set number to remove that set.

## License

MIT, see [LICENSE](LICENSE). The bundled fonts in `app/src/main/res/font` (Inter and Space Grotesk) are
not covered by it: they are under the SIL Open Font License 1.1.
