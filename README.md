<p align="center">
  <img src="docs/screenshots/hero.png" alt="Workout for Android. Beat your last set." width="100%">
</p>

<h3 align="center">A fast, quiet gym tracker that keeps your records in front of you.</h3>

<p align="center">
  <a href="https://github.com/code-Harsh247/workout/releases/latest"><b>Download the latest APK</b></a>
  &nbsp;·&nbsp; <a href="#install">How to install</a>
</p>

<p align="center">
  Android 8.0 or newer &nbsp;·&nbsp; under 4 MB &nbsp;·&nbsp; works offline &nbsp;·&nbsp; no ads, no subscription
</p>

<p align="center">
  <a href="https://github.com/code-Harsh247/workout/actions/workflows/ci.yml"><img src="https://github.com/code-Harsh247/workout/actions/workflows/ci.yml/badge.svg" alt="Build status"></a>
</p>

<br>

## Log the set. Get back to lifting.

Your record sits right above the sets you're about to do, and last session's numbers are beside each
one. Tick it off and move on. There are no rest timers, on purpose.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/workout.png" alt="Live workout with the current personal record" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/summary.png" alt="Workout summary showing two new records" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/routine.png" alt="Editing a routine" width="250"></td>
  </tr>
  <tr>
    <td align="center" valign="top"><b>Live workout</b><br>Current PR, previous sets and what's up next.</td>
    <td align="center" valign="top"><b>New records</b><br>Finish and see exactly what you beat.</td>
    <td align="center" valign="top"><b>Routines</b><br>Sets, rep ranges and drag to reorder.</td>
  </tr>
</table>

<br>

## See yourself getting stronger

Every exercise has its own story: best set, estimated one-rep max and each session behind them.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/exercise.png" alt="Bench Press history with an estimated 1RM chart" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/progress.png" alt="Weekly volume and sets by muscle" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/history.png" alt="Past workouts by month" width="250"></td>
  </tr>
  <tr>
    <td align="center" valign="top"><b>Exercise history</b><br>Strength trend over the last 8 weeks.</td>
    <td align="center" valign="top"><b>Progress</b><br>Volume, workouts and sets by muscle, by week, month or year.</td>
    <td align="center" valign="top"><b>History</b><br>Every workout, with the records it set.</td>
  </tr>
</table>

<br>

## Keep showing up

Open the app and today's plan is waiting. The calendar fills in as you train, and logging your body
weight takes seconds.

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/screenshots/today.png" alt="Today screen with plan, calendar and body weight" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/weight.png" alt="Logging body weight" width="250"></td>
    <td align="center" width="33%"><img src="docs/screenshots/picker.png" alt="Choosing an exercise" width="250"></td>
  </tr>
  <tr>
    <td align="center" valign="top"><b>Today</b><br>Your plan, your streak and your month.</td>
    <td align="center" valign="top"><b>Body weight</b><br>Log it and follow the 8-week trend.</td>
    <td align="center" valign="top"><b>Exercises</b><br>46 built in. Add your own.</td>
  </tr>
</table>

<br>

## Yours, on every phone

<table>
  <tr>
    <td align="center" width="40%"><img src="docs/screenshots/sync.png" alt="Settings showing a signed-in, synced account" width="250"></td>
    <td valign="middle">
      <p><b>Offline first.</b> Everything is saved on your phone, so a basement gym is no problem.</p>
      <p><b>Cloud sync, if you want it.</b> Sign in with Google and your data is backed up and shared
      between your phones. Sync is by invitation.</p>
      <p><b>Kept to you.</b> The app's users can't see each other's data. Signing out removes yours from the
      phone, and you can delete your account from the app.</p>
      <p><b>Not locked in.</b> Export your workouts and body weight to CSV, and bring your history over from
      Strong or Hevy.</p>
      <p><b>Set your way.</b> kg or lb, your own weight step and weekly schedule, four accent colours.</p>
    </td>
  </tr>
</table>

<br>

---

<a name="install"></a>

## Install

1. On your Android phone, open the [latest release](https://github.com/code-Harsh247/workout/releases/latest)
   and download the `.apk` file.
2. Open it. If Android asks, allow your browser to install apps.
3. That's it. No account is needed. To sync, go to **Settings > Sign in with Google** (invited emails only).

> [!WARNING]
> **Upgrading from 1.1.0 or earlier?** Newer versions are signed with a different key, so they can't
> install over the old one, and uninstalling deletes the app's data. First use **Settings > Export data**
> and **Export body weight**, then uninstall, install the new version and import both files. Routines and
> settings aren't in those files.

## For developers

Kotlin, Jetpack Compose and Room, with optional Firebase Auth and Firestore. The design and product
rules are in `design/`; the Today screen's calendar and body weight card are in
`design/today-calendar-weight/`.

- `core/` plain Kotlin: data model, PR rule, stats, CSV. No Android needed to test it.
- `app/` screens (`ui/`), Room storage (`data/`), accounts and sync (`cloud/`).

### Build and install

    .\build.ps1 assembleRelease
    C:\Android\platform-tools\adb.exe install -r app\build\outputs\apk\release\app-release.apk

The phone needs USB debugging on. You can also copy the APK to the phone and open it.

### Test

    .\build.ps1 :core:test :app:testDebugUnitTest

Screen renders are written to `app\build\screens`.

### Signing key

An APK signed with a different key can't update the installed app without uninstalling it, which
deletes the data on the phone. Create the release key once:

    .\new-signing-key.ps1

It asks for a password, puts `release.jks` and `password.txt` in `%USERPROFILE%\workout-signing`, gives
both to GitHub Actions as secrets and prints the key's SHA-1 for Firebase. **Back up that folder.**
Without the key file and password, later versions can't update the installed app. Running the script
again keeps the same key.

Without that folder, builds are signed with the PC's debug key.

### Accounts and sync (Firebase)

Without a Firebase project the app builds and works, just with no sign-in. Signed in, your own
exercises, routines, finished workouts, body weight and settings are kept in Firestore.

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

### CI/CD (GitHub Actions)

`.github/workflows/ci.yml` runs the tests and builds the APK on every push to `main` and every pull
request. The APK is attached to the run as `workout-apk`.

Pushing a version tag also publishes a GitHub release with the APK:

    git tag v1.3.0
    git push origin v1.3.0

CI signs with the same release key as your PC (`new-signing-key.ps1` sets the secrets). Without them,
pushes still build (signed with a throwaway key) and tag releases fail on purpose.

### How it behaves

- A personal record is the heaviest weight; at the same weight, more reps. Bodyweight exercises go by
  reps and timed ones by time.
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
