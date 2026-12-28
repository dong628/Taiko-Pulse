<p align="center">
  <img src="app/src/main/res/drawable-nodpi/festival_logo.png" alt="Taiko Pulse" width="460">
</p>

# Taiko Pulse

[简体中文](README.md) · **English** · [Detailed notes in Chinese](docs/guide.zh-CN.md)

Taiko Pulse is an offline touchscreen rhythm game for Android phones and tablets. Play your own TJA charts in landscape mode, drag across a difficult passage on the results timeline, and jump straight into a practice loop.

**Android 10+** · Kotlin / Canvas / C++ · Development version `1.1.0-dev` · [MITNC-1.1](LICENSE)

## Play your first song

Wait for the library scan to finish, then tap the title screen. To switch from Simplified Chinese to English, tap the gear on the song screen and select **语言 · English**. Your choice is saved. Choose **通常模式** and try the bundled original track **纸鸢 · Paper Kite** at ★2, ★4, ★5 or ★7. The menu and preview mixes follow the Oni chart. During play, the backing track leaves the drum hits to you.

| Mode | What you can do |
| --- | --- |
| 通常模式 · Normal | Filter by difficulty and stars, view personal bests, and earn Full Combo (FC) or All Perfect (AP) animations in manual play. |
| 自由练习 · Free practice | Select measures on a chart overview. Loop them with music or step through one hit at a time without music, using even spacing or the original spacing. |
| 段位道场 · Dan challenges | Play a local course defined by a valid `dan.json`. The lane shows cumulative and per-song targets. Your soul gauge carries over across five-second breaks. Bring your own course pack. |

- **Touch and calibration** — Edit pad size and position, switch between one drum, two drums and four zones, and calibrate the judgement and display offsets independently.
- **Scroll and playback** — Scroll speed changes how fast notes move. Playback rate changes the tempo of both music and chart. Other modifiers include constant scroll, random colours, colour swap, small notes, autoplay and automatic rolls.
- **Review mistakes** — Gold sections contain only perfect hits. Cyan indicates a partial hit and red indicates a miss. Drag in either direction, then tap **练习选段** to replay that passage with the same note arrangement and branch choices. Practice leaves personal records intact.

## Practice count-in

Play Along, results timeline selections, library loops and pause-screen A–B loops all start each round with a three-second countdown. Music fades in over half a second with no notes or scoring during the countdown. Notes then enter from the right. Travel time is added separately so the first hit stays on beat. The countdown lasts three real seconds at every playback rate. If the song starts too close to the selection, silence fills the gap. Step drills start immediately.

## Add charts

Use **导入** on the song screen to select a `.tja` file and its audio together, or choose a ZIP containing a single chart and its audio. Check that the relative path in `WAVE` matches the audio filename. For larger libraries, launch the app once, then copy an extracted folder over ADB.

```bash
adb shell mkdir -p /sdcard/Android/data/dev.taiko.app/files/Songs
adb push "/path/to/MyPack" /sdcard/Android/data/dev.taiko.app/files/Songs/
```

Refresh the library or restart the app. Taiko Pulse reads `box.def`, `dan.def`, `order.def` and the TJA `GENRE` field. Preserve folder structure so course references still resolve. Only the original level ships with the repository. Use charts and audio you have permission to use.

**Keep a backup.** Uninstalling can remove your songs, records and calibration. An APK signed with a different key cannot update an existing installation in place.

## Build from source

Install JDK 17, Android SDK Platform 36, Build Tools 35.0.0, Platform Tools, NDK 27.0.12077973 and CMake 3.22.1. Set `JAVA_HOME` and `ANDROID_HOME`, then add `platform-tools` to PATH. The repository includes the Gradle 8.13 Wrapper.

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.taiko.app/.MainActivity
```

Use `gradlew.bat` on Windows. For the optional Bash utilities, copy `env.sh.example` to `env.sh` and set your local paths. The build requires no external song library, studio masters or developer signing keys.

## Implementation and limits

Canvas renders the playfield. AAudio plays hit sounds with a SoundPool fallback. Refresh rate and latency depend on the device and audio route. Scoring and soul gauge calculations are approximations. Some TJA extensions and forced branches in Dan courses remain unsupported.

Design references include [OpenTaiko](https://github.com/0auBSQ/OpenTaiko), the timing calculations in [OpenTaiko-Utils](https://github.com/OpenTaiko/OpenTaiko-Utils), and the mobile song selection flow in [AstroDX](https://github.com/2394425147/maipaddx). Taiko Pulse is an independent project with no affiliation to those projects or commercial game publishers.

## License

Original project material is available under the [MIT + No Capture License 1.1](LICENSE) (`LicenseRef-MITNC-1.1`). Eligible recipients may use it commercially, subject to the exclusions and redistribution terms in the license. This is a source-available license outside the OSI Open Source Definition. Read the full license before redistributing.

The Gradle Wrapper (`gradlew`, `gradlew.bat` and `gradle/wrapper/`) retains its [Apache License 2.0](gradle/wrapper/LICENSE). Rights to imported songs, charts and artwork remain with their respective owners.
