# Synapse Gaming for Windows

**Every game. Connected.**

The Windows version of Synapse Gaming: one library for all your games, with the same look as the Android app.

## What it does
- Pick one folder and Synapse creates a folder for every console inside it
- **+ Add games** copies files into the right console folder for you
- Poster-style game cards with box art (downloaded automatically and cached)
- **Built-in retro player**: NES, SNES, Game Boy, GBA, Genesis, N64 and DS games play inside Synapse (powered by [EmulatorJS](https://emulatorjs.org)). Needs internet the first time. Controllers and the keyboard work.
- **Install all**: one button on **Emulators** downloads Xenia Canary (Xbox 360), PCSX2, Dolphin, PPSSPP, DuckStation and Azahar from their official sites into Synapse's own folder. No separate installers, and each keeps its settings in its own folder. You can also install them one at a time.
- **Updates like Steam**: Synapse checks GitHub when it starts, downloads a newer version in the background, and asks you to restart. It replaces the exe you ran, so there is nothing to delete. Settings > Updates has a manual check.
- **Xbox 360 games**: .iso discs, .xex, GOD (Games on Demand) and XBLA/Arcade packages, even ones with no file extension. GOD games show their real name, and adding one also copies its .data folder.
- **Xbox 360 graphics panel**: AMD FSR upscaling, sharpening, FXAA, render resolution (native up to 3x3) and a frame rate unlock for Xenia Canary, with Performance, Balanced, Maximum and FPS boost presets. It edits Xenia's own settings file, so start Xenia once first.
- **RTX and GPU boost**: detects your graphics card and walks you through NVIDIA Smooth Motion (RTX 40 and 50 series frame generation that works with emulators) or AMD Fluid Motion Frames. DLSS itself only works in games that include it.
- One click starts a game in your emulator: Xenia Canary (Xbox 360), PCSX2, Dolphin, PPSSPP, Azahar and DuckStation. These open in their own windows
- Windows games: add `.exe` files or shortcuts and start them from Synapse
- Xbox Cloud Gaming in its own window, PS Remote Play launcher, and your installed Steam games
- Floating vertical navigation, six color themes and the "synapse firing" splash screen

Synapse does not include games or emulators. Use **Install** where it's offered, or install an emulator yourself and use **Emulators > Find emulators in a folder** or **Browse**.

PS1 games open in DuckStation. Single-file `.chd` or `.pbp` games work best.

## Build the .exe
On GitHub: **Actions > Build Windows exe > Run workflow**, then download **SynapseGaming-Windows** from the finished run.

On a PC with Node.js 20: `npm install` then `npm run dist`. The file is in `dist/`.

## Notes
- The portable .exe needs no installer. Windows may show a SmartScreen warning because the file is not code-signed. Choose More info > Run anyway.
- Not affiliated with Sony, Microsoft, Nintendo, Sega, Valve, or any other company.
