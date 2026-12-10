# Synapse Gaming

**Every game. Connected.**

A modern, cyberpunk-styled game hub for Android. Keep all your games in one place, play retro consoles right inside the app, and jump into cloud and PC streaming, without juggling a pile of separate apps.

> Early project. Built for Snapdragon phones (arm64), sideloaded as an APK. Also runs on computer Android emulators such as BlueStacks and LDPlayer (x86_64), with keyboard controls.

## Features

**Library**
- Pick one folder and Synapse creates a folder for every console inside it
- **+ Add** buttons open your file manager, copy games into the right console folder for you
- Poster-style game cards with box art (downloaded automatically and cached)
- Search, console filters, and a quick **Menu** tab for picking a game fast

**Play inside the app (built-in emulators)**

| Console | Support |
|---|---|
| PSP, PS1, N64 | Built in |
| NES, SNES, Game Boy / GBC, GBA, Genesis | Built in |
| Nintendo DS | Built in (touch screen not supported yet) |
| GameCube, Wii, PS2, 3DS | Built in (experimental, needs a fast phone) |
| Xbox 360 | Opens your installed aX360e app |

- On-screen controls (analog stick and PlayStation-style buttons for PSP and PS1), plus physical controller support
- **Autosave**: leave a game and it resumes right where you stopped
- **Graphics settings**: Performance, Balanced and Maximum presets, screen filters (Sharp, CRT, LCD), higher render resolution for PSP and N64, and texture upscaling for PSP
- **Emulator installer** (Settings): downloads the official Dolphin, PPSSPP and Azahar apps and opens Android's install screen for each
- **Touch controls** you can resize, fade, and turn off, with vibration on press and touch-screen input for DS and 3DS
- **Lab tab** for experimental built-in emulators (GameCube, Wii, PS2, 3DS) that you can switch on and test
- Emulator cores download once on first use, so the APK stays small

**Cloud and streaming**
- **Xbox Cloud Gaming** runs built in, in an embedded browser (needs a Microsoft account and Game Pass for most games)
- **PlayStation Remote Play**, **Steam Link**, **GameNative**, and **Winlator** are detected and opened from one screen

## iPhone version

The `ios/` folder has a SwiftUI iPhone app. Build the `.ipa` from **Actions > Build iOS ipa** and install it with AltStore or Sideloadly (see `ios/README.md`).

## Windows version

The `windows/` folder has a PC version of Synapse (Electron). It plays retro consoles inside the app, installs Xenia Canary, PCSX2, DuckStation and Azahar with one click, launches Dolphin and PPSSPP, runs Windows games, and shows your Steam library. Build it from **Actions > Build Windows exe** (see `windows/README.md`).

## Look and feel

Dark cyberpunk theme with neon yellow, cyan, and magenta, glass-style buttons that stretch when pressed, a floating pill navigation bar, and a glitch-in splash screen.

## Install

1. Download the newest `app-debug.apk` from the **Actions** tab (open the latest green **Build APK** run, then **Artifacts**)
2. Unzip it, open the APK on your phone, and allow "install unknown apps" if asked

## Build it yourself

**On GitHub (no computer needed)**
1. Open the **Actions** tab, choose **Build APK**, and tap **Run workflow**
2. When it turns green, download **SynapseGaming-apk** from the run

**With Android Studio**
1. Open this folder in Android Studio and let Gradle sync
2. Build > Build APK(s)

Requirements: JDK 17, Android SDK 34. Kotlin and Jetpack Compose; emulation uses [LibretroDroid](https://github.com/Swordfish90/LibretroDroid).

## Using your own games

Synapse does not include any games, BIOS files, or copyrighted content. Only use games you own.

1. Open the app and choose or create a folder (for example `Synapse Games`). Android does not allow the top-level storage or Downloads folder
2. Go to the **Consoles** tab and tap **+ Add** next to a console
3. Pick your game files. Synapse copies them into that console's folder
4. Tap a game to play

Tips:
- Files named like `Game Name (USA)` find box art most often
- For PS1, use `.chd` or `.pbp` files. `.cue` plus `.bin` pairs are not supported yet

## Known limits

- Xbox 360 needs its own emulator app (aX360e). GameCube, Wii, PS2 and 3DS play inside Synapse but are heavy and experimental
- Xbox 360 emulation is experimental on every Android emulator. Speed depends on the emulator, the graphics driver, and your phone (see the Xbox 360 speed tips in Settings)
- PlayStation Remote Play, Steam, and `.exe` games open in their own apps
- Nintendo DS touch input is not supported yet
- Heavy PSP games depend on your phone's performance

## Credits

- Emulator cores from the [libretro](https://www.libretro.com/) project
- Box art from the public libretro thumbnails server
- [LibretroDroid](https://github.com/Swordfish90/LibretroDroid) for running cores on Android

## Disclaimer

Not affiliated with or endorsed by Sony, Microsoft, Nintendo, Sega, Valve, or any other company. All trademarks belong to their owners.
