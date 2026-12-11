# iLovePets

iLovePets is a native Kotlin and Jetpack Compose Android app for caretaker discovery, playdates, meetups, and a private pet journal. Its first two screens follow the supplied welcome and role-selection designs. Android draws the illustrations and controls at the device’s native size.

## Run the Android app

Open this directory in Android Studio Quail 4 or newer. Use JDK 17 or newer and install Android SDK Platform 37.2. The app runs on Android 8.0 and newer.

Run the `app` configuration or build it from the terminal.

```sh
./gradlew :app:assembleDebug
```

The default build opens in offline demo mode. Create an account, add your pet or caretaker profile, and swipe or use **Pass** and **Interested**. Pet owners can use the **Care** and **Playmates** tabs in Discover. Owners choose where their pet is visible by enabling either mode. Update these settings under **Profile → Edit Profile**. Existing matches and chats remain available when an owner pauses discovery.

The demo saves your profile, swipes, and messages locally. Select **Interested** on Maya in Care or Maple in Playmates to see the match reveal and open a sample conversation.

## Website download

The website's **Download APK** button links to
`https://github.com/amateuristrying/iLovePets/releases/latest/download/ilovepets-android.apk`.
To publish a new version, push a tag from the commit you want to ship:

```sh
git tag android-v0.3.1 && git push origin refs/tags/android-v0.3.1
```

GitHub Actions (`.github/workflows/android-release.yml`) runs the unit tests, builds the release APK signed with the iLovePets release key, checks the signature, and publishes it as the latest release. The website picks it up automatically. The key lives in `~/.ilovepets-signing` on the release Mac, and its passwords are stored as the `ILOVEPETS_*` repository secrets. Back that folder up: without it, people who installed from the website can't receive updates.

The website build runs in the offline demo mode. Add `-PpetsApiUrl=https://…` to the workflow's build step once a live API is deployed.

## Plans and pet journal

- **Plans** shows requests, upcoming meetups, and history. Open a match’s chat and tap **Plan meetup** to send a date, time, and place. The recipient can accept or decline. Once confirmed, either person can open a prefilled calendar event on Android.
- **Profile → Pet journal** is available to owners. Quick-log walks, meals, play, grooming, or notes. Entries can be backdated, edited, or deleted.
- In the demo, create a match and open **Plans** to see an incoming sample invitation. Demo accounts, meetups, and journal entries stay on the device.

## Connect two real accounts

The optional API uses Python and SQLite. Start it from the project root using Python 3.9 or newer.

```sh
python3 server/app.py
```

Build and install the connected app on an Android emulator.

```sh
./gradlew :app:installDebug -PpetsApiUrl=http://10.0.2.2:8080
```

Use two emulators or sign in and out on one emulator to try mutual matches. For **Care**, register a pet owner and a caretaker. For **Playmates**, register two owners and enable Playmates on both profiles. Complete the profiles, show interest from each account, then open **Matches** to chat. The open conversation refreshes every five seconds in the foreground. Connected meetup statuses refresh while the app is open. Discovery ranks profiles by city and shared pet types. The backend keeps each journal scoped to its owner account.

For a privately hosted pilot, serve `server.app:application` with a WSGI server behind HTTPS. Set `PETS_DB` to a persistent SQLite path and pass your HTTPS origin as `-PpetsApiUrl=https://...` when building the app. The development HTTP exception applies only to debug builds and the emulator’s host address.

## Project structure

| Path | Responsibility |
| --- | --- |
| `app/src/main/java/com/ilovepets/app/ui` | Compose screens, navigation, swipe gestures, ViewModel state |
| `app/src/main/java/com/ilovepets/app/data` | Profile models, local demo storage, HTTP client, photo processing |
| `app/src/main/res` | Android resources, onboarding illustrations, sample profile photos |
| `server/app.py` | Accounts, discovery, matches, messages, meetups, journal |
| `server/test_app.py` | Integration tests for the shared account flow |

Run the API tests with `python3 -m unittest discover -s server -v`. They exercise the WSGI request interface using a temporary database.

## Pilot scope

The API supports password-based accounts, in-app conversations, shared meetup invitations, and private journal entries. Email verification, password recovery, user blocking and reporting, payments, commercial bookings, and push notifications are outside this build. Profile photos are resized on Android before upload. Connected users can see profile details and photos in discovery, and the API keeps email addresses private from other accounts.
