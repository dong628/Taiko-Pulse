<p align="center">
  <img src="app/src/main/res/drawable-nodpi/festival_logo.png" alt="Taiko Pulse" width="460">
</p>

# Taiko Pulse

[简体中文](README.md) · **English** · [Detailed notes in Chinese](docs/guide.zh-CN.md)

Taiko Pulse is an offline touchscreen rhythm game for Android phones and tablets. Play your own TJA charts in landscape mode, review difficult passages on the results timeline, and loop measures in Free Practice.

**Android 10+** · Kotlin / Canvas / C++ · [Download v1.2.0 APK](https://github.com/dong628/Taiko-Pulse/releases/download/v1.2.0/Taiko-Pulse-v1.2.0.apk) · [MITNC-1.1](LICENSE)

## Play your first song

Wait for the library scan to finish, then tap the title screen. To switch from Simplified Chinese to English, tap the gear on the song screen and select **语言 · English**. Your choice is saved. Choose **通常模式** and try the bundled original track **纸鸢 · Paper Kite** at ★2, ★4, ★5 or ★7. The menu and preview mixes follow the Oni chart. During play, the backing track leaves the drum hits to you.

| Mode | What you can do |
| --- | --- |
| 通常模式 · Normal | Filter by difficulty and stars, view personal bests, and earn Full Combo (FC) or All Perfect (AP) animations in manual play. |
| 自由练习 · Free practice | Select measures on a chart overview. Loop them with music or step through one hit at a time without music, using even spacing or the original spacing. |
| 段位道场 · Dan challenges | Play a local course defined by a valid `dan.json`. The lane shows cumulative and per-song targets. Your soul gauge carries over across five-second breaks. Bring your own course pack. |

- **Library** — Tap Sort/Filter or swipe left from the right edge to sort and filter the list. Changes take effect immediately. The selected song and all its charts remain available on the left.
- **Touch and calibration** — Edit pad size and position, switch between one drum, two drums and four zones, and tap the center on beat four for four bars to calibrate judgement. Adjust the display offset manually.
- **Scroll and playback** — Scroll speed changes how fast notes move. Playback rate changes the tempo of both music and chart. Tap the speed icons in MOD to cycle through presets or hold to step back. Constant scroll uses the TJA header BPM and your scroll multiplier. Other modifiers include random colours, colour swap, small notes, autoplay and automatic rolls.
- **Timing and life bars** — The default best judgement window is ±50 ms. Strict narrows it to ±25.025 ms and counts early misses. Set separate life bars for OK and Miss to 1, 5, 10, 50 or 100. When either runs out, retry automatically (default), end the run or keep playing.
- **Review mistakes** — Gold sections contain only perfect hits. Cyan indicates a partial hit and red indicates a miss. Drag in either direction to inspect the judgement counts for that passage. Practice leaves personal records intact.

## Practice count-in

Play Along starts each round with a three-second countdown. Music fades in over half a second with no notes or scoring during the countdown. Notes then enter from the right. Travel time is added separately so the first hit stays on beat. The countdown lasts three real seconds at every playback rate. If the song starts too close to the selection, silence fills the gap. Step drills start immediately.

## Local profile and pause

Tap the player name on the mode screen or open **Settings → Profile · Stats**. Choose a local name and equip an earned Dan badge. The profile counts unique charts in the current library by difficulty. Tap a difficulty for a breakdown by stars. AP counts toward FC, and FC counts toward clears.

Double-tap Pause within 450 ms for **Exit**, **Restart** or **Resume**. Switching apps pauses play automatically. Set rates before starting a song.

## Add charts

**Copy song folders from your computer over USB.** You can transfer one song, a pack or an entire library at once. USB debugging is unnecessary.

1. Launch Taiko Pulse once on your phone or tablet. Wait for the first scan to create the `Songs` folder, then exit the game.
2. Connect your device with a USB data cable, unlock it and select **File transfer** in the USB notification. In your computer’s file manager, open the device’s **Internal storage** and navigate to the following folder.

   ```text
   Android/data/dev.taiko.app/files/Songs/
   ```

3. Extract the pack on your computer. Copy the song or category folders into the folder above. If your pack already has a top-level `Songs` folder, copy **its contents**. The scanner skips ZIP archives.
4. Fully close and reopen the game after the transfer. Wait for the title screen scan to finish, then search for the song in **Normal** mode.

### Supported folder layouts

You can mix all three layouts. Loose files work for a few songs. One folder per song keeps larger libraries organized. Existing packs can keep their nested categories.

```text
Songs/
├── Blue.tja
├── Blue.ogg
├── Sunrise/
│   ├── Sunrise.tja
│   └── music.ogg
└── MyPack/
    └── Pop/
        ├── box.def
        ├── Rain/
        │   ├── Rain.tja
        │   └── audio/
        │       └── rain.ogg
        └── Sky/
            ├── Sky.tja
            └── Sky.mp3
```

| Layout | Chart file | Audio path in the chart |
| --- | --- | --- |
| Loose files in `Songs` | `Blue.tja` | `WAVE:Blue.ogg` |
| One folder per song | `Sunrise/Sunrise.tja` | `WAVE:music.ogg` |
| Nested pack and category | `MyPack/Pop/Rain/Rain.tja` | `WAVE:audio/rain.ogg` |

- **Missing a song?** Check `WAVE` first. Paths are relative to the folder containing the `.tja`. Audio can live in that folder or a subfolder. Paths such as `../` cannot reach a parent folder. Chart and audio names can differ. Match the audio filename and extension in `WAVE`.
- **Category and Dan files** are optional. Keep any existing `box.def`, `order.def`, `dan.def` and `dan.json` files in their original folders. For custom charts, use `GENRE` to specify a category.
- **If your computer hides `Android/data`**, use **Settings → Import songs** for one song at a time. Select one `.tja` and its audio together from the same folder, or pick a ZIP containing that single pair. For this method, use only the audio filename in `WAVE`.

Only import charts and audio you have permission to use.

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
