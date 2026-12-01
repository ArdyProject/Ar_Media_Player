# AR Media Player

Native Android music and video player built with Java, XML layouts, AndroidX Media3 (ExoPlayer) and Room.

- Application name: **AR Media Player**
- Developer: **ARDY LASRO GANDA SIHOMBING**
- Project label: **ArdyProject**
- Package: com.ardy.armediaplayer
- minSdk 24 (Android 7) - targetSdk 34 (Android 14)

## What is inside

- Automatic device media detection through MediaStore (audio + video, existing files included)
- Music library with search, sorting, favorites and a configurable minimum-duration filter (default 60s)
- Background audio playback with a Media3 MediaSessionService and system media notification
- Now Playing screen with artwork, seek, shuffle/repeat, queue, lyrics (LRC + plain text), audio spectrum visualizer and equalizer
- Video library (grid) and a full-screen video player with gestures, resume, auto next, subtitle picker, speed, aspect ratio, orientation lock and Picture-in-Picture
- Folder explorer with Storage Access Framework (persisted tree permissions)
- Playlists stored in Room
- Settings: theme (system/dark/light), accent color, filters, rescan, storage info, about

## Build the APK with GitHub Actions (easiest)

1. Create a new repository on GitHub.
2. Extract this ZIP and push the **contents** of the folder to the repository root.
3. Open the **Actions** tab. The workflow "Build APK" runs automatically on push.
4. When it finishes, open the run and download the artifact **ar-media-player-debug-apk**.
5. Install the APK on the phone (allow "install unknown apps" for the file manager/browser you use).

## Build the APK in a GitHub Codespace

~~~bash
# 1. Install a JDK 17 if the codespace does not have one
sudo apt-get update && sudo apt-get install -y openjdk-17-jdk

# 2. Install the Android command line tools and accept the licences
export ANDROID_HOME=$HOME/android-sdk
mkdir -p $ANDROID_HOME/cmdline-tools
curl -sL https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip -o /tmp/cmdline.zip
unzip -q /tmp/cmdline.zip -d $ANDROID_HOME/cmdline-tools
mv $ANDROID_HOME/cmdline-tools/cmdline-tools $ANDROID_HOME/cmdline-tools/latest
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools
yes | sdkmanager --licenses
sdkmanager "platform-tools" "platforms;android-34" "build-tools;34.0.0"

# 3. Generate the Gradle wrapper and build
gradle wrapper --gradle-version 8.2
./gradlew assembleDebug

# The APK is written to:
# app/build/outputs/apk/debug/app-debug.apk
~~~

## Build in Android Studio

1. File > Open and select the extracted project folder.
2. Wait for the Gradle sync to finish (Android Studio downloads the SDK and dependencies).
3. Run > Run 'app' on a device, or Build > Build Bundle(s) / APK(s) > Build APK(s).

## Permissions used

- READ_MEDIA_AUDIO and READ_MEDIA_VIDEO on Android 13+, READ_EXTERNAL_STORAGE up to Android 12L
- POST_NOTIFICATIONS for the media notification
- FOREGROUND_SERVICE and FOREGROUND_SERVICE_MEDIA_PLAYBACK for background audio
- RECORD_AUDIO only when the audio visualizer is enabled (the Visualizer API requires it on some devices)

No MANAGE_EXTERNAL_STORAGE is requested. Folders outside MediaStore are reached with the Storage Access Framework, which the user grants explicitly.

## Privacy

- No login, no account, no analytics, no network calls
- Media metadata stays in the local Room database
- Original media files are never modified or deleted

## Known limitations

- Codec support depends on the device decoder. WMA and some AVI/FLV files may not play on every phone; the player reports the error instead of crashing. Bundling FFmpeg or libVLC is a later, licence-sensitive step.
- ASS/SSA subtitles are rendered by Media3 with basic styling; SRT and VTT are fully supported.
- Playback survives the app being closed normally. Force stop, or aggressive manufacturer battery managers, still kill any Android service.
- This project was generated without an Android build environment available, so it has not been compiled here. Build it in the Codespace or Actions and send the first Gradle error if anything fails to resolve.

## Project structure

~~~text
app/src/main/java/com/ardy/armediaplayer/
  App.java
  MainActivity.java
  OnboardingActivity.java
  data/db/            Room entities, DAO, database
  data/scanner/       MediaStore scanner
  data/repository/    Repository helpers
  player/             Playback service, controller helper, visualizer, equalizer
  ui/home/            Home dashboard
  ui/music/           Music library
  ui/video/           Video library
  ui/folder/          Folder explorer (SAF)
  ui/player/          Now Playing + video player + lyrics
  ui/playlist/        Playlists
  ui/settings/        Settings
  ui/adapter/         RecyclerView adapters
  utils/              Formatting, settings, theme
~~~
