# Workout

Personal gym tracker for Android (Kotlin, Jetpack Compose, Room). The design and product rules are in
`design/`; the Today screen's calendar and body weight card are in `design/today-calendar-weight/`.

## Build and install

    .\build.ps1 assembleRelease
    C:\Android\platform-tools\adb.exe install -r app\build\outputs\apk\release\app-release.apk

The phone needs USB debugging on. You can also copy the APK to the phone and open it.

## Signing key

An APK signed with a different key can't update the installed app without uninstalling it, which
deletes the data on the phone. Create the release key once:

    .\new-signing-key.ps1

It asks for a password, puts `release.jks` and `password.txt` in `%USERPROFILE%\workout-signing`, gives
both to GitHub Actions as secrets and prints the key's SHA-1 for Firebase. **Back up that folder.**
Without the key file and password, later versions can't update the installed app. Running the script
again keeps the same key.

Without that folder, builds are signed with the PC's debug key.

## Test

    .\build.ps1 :core:test :app:testDebugUnitTest

Screen renders are written to `app\build\screens`.

## CI/CD (GitHub Actions)

`.github/workflows/ci.yml` runs the tests and builds the APK on every push to `main` and every pull
request. The APK is attached to the run as `workout-apk`.

Pushing a tag such as `v1.0.0` also publishes a GitHub release with the APK:

    git tag v1.0.0
    git push origin v1.0.0

CI signs with the same release key as your PC (`new-signing-key.ps1` sets the secrets). Without them,
pushes still build (signed with a throwaway key) and tag releases fail on purpose.

## Accounts and sync (Firebase)

Signing in is optional and by invitation. Signed in, your own exercises, routines, finished workouts,
body weight and settings are kept in Firestore and shared between your phones. Everything still works
offline and syncs when there's a connection. Signing out removes your data from that phone.

One-time setup, in the [Firebase console](https://console.firebase.google.com):

1. Create a project. Google Analytics isn't needed.
2. Authentication > Sign-in method: enable **Google**.
3. Firestore Database: create it in **production mode**. The location can't be changed later.
4. Project settings > Your apps: add an Android app with package `com.harsh.workout` and the SHA-1
   fingerprint of the signing key (`.\build.ps1 signingReport` prints it).
5. Download `google-services.json` into `app/`. It stays out of Git.
6. Firestore Database > Rules: paste in `firestore.rules` and publish.
7. Firestore Database > Data: create a collection `invites`. Each document's ID is an invited person's
   email in lower case; give it any field, for example `added: true`.

So that GitHub releases include sync too:

    Get-Content app\google-services.json -Raw | gh secret set GOOGLE_SERVICES_JSON

The free plan has no automatic database backups.

## Layout

- `core/` plain Kotlin: data model, PR rule, stats, CSV. No Android needed to test it.
- `app/` screens (`ui/`), Room storage (`data/`), accounts and sync (`cloud/`).

## Behaviour the design didn't specify

- Week streak counts consecutive weeks with at least one workout; an empty current week doesn't break it.
- The first time you do an exercise is not counted as a new PR.
- Weights are stored in kg and converted for display.
- Export covers finished workouts and, as a second file, body weight. Not routines or settings.
- Import reads this app's two CSV files, and Strong and Hevy exports. Days and workouts already
  here are left as they are.
- The calendar's week starts on the day chosen in Settings.
- If the same thing is edited on two phones before they sync, the one that syncs last wins.
- A workout in progress stays on its phone until you finish it.
- To fix or remove an earlier weigh-in, open the weight sheet and tap the date.
- Hold a routine on "Start a workout" to edit it. Hold a set number to remove that set.

## License

MIT, see [LICENSE](LICENSE). The bundled fonts in `app/src/main/res/font` (Inter and Space Grotesk) are
not covered by it: they are under the SIL Open Font License 1.1.
