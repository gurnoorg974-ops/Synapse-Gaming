# Synapse Gaming for iPhone

**Every game. Connected.**

The iPhone and iPad version of Synapse Gaming, built with SwiftUI.

## What it does
- A game library with box art, search and console filters
- One folder per console, created for you and visible in the Files app (On My iPhone > Synapse Gaming)
- **+ Add games** copies files into the right console folder
- **Built-in player**: NES, SNES, Game Boy, GBA, Genesis, DS, N64 and PS1 games play inside the app (powered by [EmulatorJS](https://emulatorjs.org)). Needs internet the first time. DS, N64 and PS1 can run slowly.
- Press and hold a game to open it with another emulator app instead (Delta, RetroArch, PPSSPP and others)
- Xbox Cloud Gaming opens inside the app
- Six color themes and the "synapse firing" splash screen

Synapse does not include games or emulators. Only use games you own.

## Get the .ipa
1. In GitHub open **Actions > Build iOS ipa > Run workflow**
2. When it turns green, download **SynapseGaming-ipa** from the run and unzip it
3. Install `SynapseGaming.ipa` with **AltStore** or **Sideloadly**. They sign it with your own Apple ID

The ipa is unsigned on purpose. With a free Apple ID, sideloaded apps expire after 7 days and need re-signing.

## Notes
- Consoles that need a JIT compiler (PSP, GameCube, Wii, PS2, 3DS, Xbox 360) cannot run inside a normal sideloaded iPhone app.
- iPhone emulators are limited. Xbox 360, PS2, GameCube, Wii and 3DS games have very few options on iOS.
- Not affiliated with Sony, Microsoft, Nintendo, Sega, Valve or any other company.
