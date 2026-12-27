# Synapse Craft

One app: the Synapse game library with Minecraft: Java Edition built in. The Minecraft part is an unofficial,
re-skinned build of [Zalith Launcher 2](https://github.com/ZalithLauncher/ZalithLauncher2).

This folder does not contain Zalith's code. The **aether** job of the **Build APK** workflow downloads Zalith Launcher 2 at one
pinned commit, applies `apply_synapse_skin.py` to it, builds the APK and publishes it under Releases as `aether-N`.

## What the skin changes
- One window: the app is Synapse (library, consoles, cloud, lab) and its **Aether** tab shows the Minecraft
  launcher screens inside it. There is no second app and no second screen to open.
- Name: Synapse Craft. Package id: `com.synapse.gaming.craft`. Nothing uses "Zalith", "ZalithLauncher" or "ZL".
- Synapse colours (dark, yellow + cyan + magenta) as the default theme, and the Synapse logo and icons.
- An "Unofficial modified version" card, always shown on the home screen.
- Update and notice links point at this project instead of Zalith's servers.

## What it never changes
Zalith's copyright notices, licence headers and credits stay in place. The About screen still credits MovTery and
the other authors.

## Licence
Zalith Launcher 2 is GPL-3.0 with extra terms (modified versions must be renamed, labelled as unofficial and keep
their copyright notices). The built app is therefore GPL-3.0. The corresponding source is: the upstream commit
named in the workflow plus the patch in this folder. `LICENSE` here is the GPL-3.0 text.

Not affiliated with Mojang, Microsoft or the Zalith team. Minecraft is a trademark of Mojang Synergies AB.

## Secrets (optional, in the repo's Settings > Secrets and variables > Actions)
- `OAUTH_CLIENT_ID`: your own Microsoft (Azure) app id. Without it Microsoft sign-in will not work, offline
  accounts still do. Do not reuse Zalith's id.
- `CURSEFORGE_API_KEY`: your own CurseForge key. Without it only Modrinth is used.
