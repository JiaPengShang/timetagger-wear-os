<p align="center">
  <img src="docs/images/icon.png" alt="TimeTagger icon" width="96">
</p>

<h1 align="center">TimeTagger for Wear OS</h1>

<p align="center">
  Voice-first time tracking for the wrist: tap a ring, say what you are doing, and the watch keeps the log.
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Wear%20OS-3%2B-4285F4?logo=wearos&logoColor=white" alt="Wear OS 3+">
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin 2.0">
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Wear-4285F4?logo=jetpackcompose&logoColor=white" alt="Compose for Wear OS">
  <img src="https://img.shields.io/badge/License-Apache%202.0-blue" alt="Apache 2.0">
</p>

TimeTagger is a standalone Wear OS app for people who want to know where their day went, without typing on a tiny screen. Starting a task takes one tap and one spoken phrase. A priority model decides whether the new task interrupts the current one or waits in a queue. The current task is visible from the app, a Tile and a custom watch face.

<p align="center">
  <img src="docs/interaction-map.svg" alt="Main screen interactions" width="100%">
</p>

## Features

- **Voice capture.** Tap a coloured arc and speak the task name through the system speech recogniser. Long-press the task to rename it the same way.
- **Priority-aware switching.** There are two levels: *Core* (P1) and *Urgent* (P2). Core outranks Urgent.
  - A higher-priority task interrupts the current one.
  - A task of equal or lower priority joins the planning queue.
- **Planning queue.** Long-press the clock to see the queue, add to it by voice, or pick what to start next. When you finish a task, the first queued task is offered as "next".
- **Five-minute breaks.** Tap the grey arc to pause inside a task.
  - An exact alarm (`setExactAndAllowWhileIdle`) vibrates when the break is over, even if the app is closed.
  - Break time is recorded against the task, and a running break survives an app restart.
- **Today's timeline.** Tap the clock to see each task's start and end time, its duration, and the break time inside it.
- **Midnight handling.** When the tracker starts on a new day, a task still running from the day before is split across both days. The previous day is written to a plain-text log at `logs/yyyy-MM-dd.txt` in the app's external files directory.
- **Tile and watch face.**
  - The Tile shows the time and the current task, and opens the app when tapped.
  - The companion watch face shows the current task with its priority label, plus a short rotating motto.
- **Local only.** There is no account or cloud sync: everything is stored on the watch.

## Architecture

<p align="center">
  <img src="docs/architecture.svg" alt="How the app, tile and watch face share state" width="100%">
</p>

The project contains two Android applications:

| Module | What it contains |
| --- | --- |
| [`app`](app) | The main Wear OS app: Compose UI, foreground tracking service, Tile, and data layer |
| [`watchface`](watchface) | A separate, lightweight watch face APK that reads the current task from the app |

The app's source is organised in layers:

```
app/src/main/java/com/timetagger/wear/
├── presentation/   # Compose screens, ViewModel, Tile service, alarm receiver
├── service/        # TimeTrackerService: foreground service and break timer
├── domain/         # TaskManager (priorities, queue), DailyResetManager, LogManager
├── data/           # Models, repository, cross-process snapshot, ContentProvider
└── util/           # Priority colours and labels, date formatting
```

Notable design decisions:

- **One writer, many readers.** Only `TimeTrackerRepository` writes state. It stores task events as JSON in `SharedPreferences`, keyed by day. After every change it also writes a one-line snapshot (`priority|tag|rest`) that the other processes can read cheaply.
- **Cross-process access.**
  - The Tile runs in its own `:tile` process and reads the snapshot file directly.
  - The watch face is a different APK, so it queries an exported `ContentProvider` (`content://com.timetagger.wear.provider/current_task`).
- **Reliable tracking.** A foreground service keeps the timer alive. Breaks use an exact alarm rather than an in-process countdown.
- **Lean on a small device.** Parsed JSON is cached, so repeated reads skip re-parsing. Release builds use R8 code and resource shrinking, and the watch face module has only three dependencies.

## Getting Started

### Requirements

- A recent version of Android Studio with Android SDK 36 installed. The project uses AGP 8.11, Gradle 8.13 and Kotlin 2.0.
- A Wear OS device or emulator running Wear OS 3 or later (API 30+). A round display is recommended.

### Build and run

1. Clone the repository and open it in Android Studio.
2. Run the **app** configuration on a Wear OS emulator or watch.
3. Optional: run the **watchface** configuration. Then long-press the watch face on the device and select **TimeTagger**.
4. Optional: add the **TimeTagger** Tile from the Tiles carousel.

From the command line:

```bash
./gradlew :app:installDebug :watchface:installDebug
```

### Permissions

| Permission | Why |
| --- | --- |
| `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE` | Ongoing notification for the tracking service |
| `SCHEDULE_EXACT_ALARM` / `USE_EXACT_ALARM` | Ends a break on time, even in Doze |
| `VIBRATE` | Haptic alert when a break ends |

## Team

TimeTagger was designed and built by a team of three:

- **Zihang Huo** ([@hamhuo-hub](https://github.com/hamhuo-hub))
- **Jiapeng Shang**
- **Yuchen Dou**

## License

Released under the [Apache License 2.0](LICENSE).
