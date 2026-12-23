(function () {
  const MOTTO = 'Every game. Connected.';

  // exts: used to recognise a game outside a console folder. Anything inside a console folder counts.
  const CONSOLES = [
    { id: 'xbox360', label: 'Xbox 360', folder: 'Xbox360', hints: ['xbox360', 'x360'], exts: ['xex', 'xbla', 'god', 'zar', 'stfs'], emu: 'xenia', color: '#52B043', thumbs: ['Microsoft - Xbox 360'] },
    { id: 'ps2', label: 'PS2', folder: 'PS2', hints: ['ps2'], exts: ['chd', 'cso', 'bin'], emu: 'pcsx2', color: '#3B6FD4', thumbs: ['Sony - PlayStation 2'] },
    { id: 'gamecube', label: 'GameCube', folder: 'GameCube', hints: ['gc', 'gamecube'], exts: ['gcm', 'rvz', 'gcz'], emu: 'dolphin', color: '#7B5CD6', thumbs: ['Nintendo - GameCube'] },
    { id: 'wii', label: 'Wii', folder: 'Wii', hints: ['wii'], exts: ['wbfs', 'wad'], emu: 'dolphin', color: '#2EB5D6', thumbs: ['Nintendo - Wii'] },
    { id: 'psp', label: 'PSP', folder: 'PSP', hints: ['psp'], exts: ['pbp', 'cso'], emu: 'ppsspp', color: '#5A6572', thumbs: ['Sony - PlayStation Portable'] },
    { id: 'n3ds', label: '3DS', folder: '3DS', hints: ['3ds'], exts: ['3ds', 'cia', 'cxi'], emu: 'azahar', color: '#E0A030', thumbs: ['Nintendo - Nintendo 3DS'] },
    { id: 'ps1', label: 'PS1', folder: 'PS1', hints: ['ps1', 'psx'], exts: ['cue'], emu: 'duckstation', color: '#3B6FD4', thumbs: ['Sony - PlayStation'] },
    { id: 'n64', ejs: 'n64', label: 'N64', folder: 'N64', hints: ['n64'], exts: ['z64', 'n64', 'v64'], emu: 'retroarch', core: 'mupen64plus_next', color: '#D64545', thumbs: ['Nintendo - Nintendo 64'] },
    { id: 'nes', ejs: 'nes', label: 'NES', folder: 'NES', hints: ['nes'], exts: ['nes'], emu: 'retroarch', core: 'fceumm', color: '#C0392B', thumbs: ['Nintendo - Nintendo Entertainment System'] },
    { id: 'snes', ejs: 'snes', label: 'SNES', folder: 'SNES', hints: ['snes', 'sfc'], exts: ['sfc', 'smc'], emu: 'retroarch', core: 'snes9x', color: '#8E6BBF', thumbs: ['Nintendo - Super Nintendo Entertainment System'] },
    { id: 'gb', ejs: 'gb', label: 'Game Boy', folder: 'GameBoy', hints: ['gb', 'gbc', 'gameboy'], exts: ['gb', 'gbc'], emu: 'retroarch', core: 'gambatte', color: '#7F9A3A', thumbs: ['Nintendo - Game Boy', 'Nintendo - Game Boy Color'] },
    { id: 'gba', ejs: 'gba', label: 'GBA', folder: 'GBA', hints: ['gba'], exts: ['gba'], emu: 'retroarch', core: 'mgba', color: '#5B4BB5', thumbs: ['Nintendo - Game Boy Advance'] },
    { id: 'genesis', ejs: 'segaMD', label: 'Genesis', folder: 'Genesis', hints: ['genesis', 'megadrive'], exts: ['md', 'gen', 'smd'], emu: 'retroarch', core: 'genesis_plus_gx', color: '#3A6EA5', thumbs: ['Sega - Mega Drive - Genesis'] },
    { id: 'nds', ejs: 'nds', label: 'DS', folder: 'NDS', hints: ['nds', 'nintendods'], exts: ['nds'], emu: 'retroarch', core: 'melonds', color: '#9AA5B1', thumbs: ['Nintendo - Nintendo DS'] },
    { id: 'windows', label: 'Windows', folder: 'Windows', hints: ['windows', 'pc'], exts: ['exe', 'lnk'], emu: null, color: '#66C0F4', thumbs: [] }
  ];

  // args: {game} is replaced with the game path. Apps with no args are only opened.
  const EMULATORS = {
    xenia: { install: true, name: 'Xenia Canary', exes: ['xenia_canary.exe', 'xenia.exe'], args: ['{game}'], url: 'https://github.com/xenia-canary/xenia-canary-releases', note: 'Xbox 360' },
    pcsx2: { install: true, name: 'PCSX2', exes: ['pcsx2-qt.exe'], args: ['-batch', '--', '{game}'], url: 'https://pcsx2.net', note: 'PS2' },
    dolphin: { install: true, name: 'Dolphin', exes: ['Dolphin.exe'], args: ['-b', '-e', '{game}'], url: 'https://dolphin-emu.org', note: 'GameCube and Wii' },
    ppsspp: { install: true, name: 'PPSSPP', exes: ['PPSSPPWindows64.exe', 'PPSSPPWindows.exe'], args: ['{game}'], url: 'https://www.ppsspp.org', note: 'PSP' },
    azahar: { install: true, name: 'Azahar', exes: ['azahar.exe', 'azahar-qt.exe', 'citra-qt.exe'], args: ['{game}'], url: 'https://azahar-emu.org', note: '3DS' },
    duckstation: { install: true, name: 'DuckStation', exes: ['duckstation-qt-x64-ReleaseLTCG.exe', 'duckstation-nogui-x64-ReleaseLTCG.exe'], args: ['-batch', '-fullscreen', '--', '{game}'], url: 'https://www.duckstation.org', note: 'PS1' },
    ds4windows: { install: true, name: 'DS4Windows', exes: ['DS4Windows.exe'], args: [], url: 'https://github.com/ds4windowsapp/DS4Windows/releases', note: 'PS5 and PS4 controller support. Makes your controller work like an Xbox controller in every emulator.', app: true },
    retroarch: { name: 'RetroArch', exes: ['retroarch.exe'], args: [], url: 'https://www.retroarch.com', note: 'Optional. Only used for N64, NES, SNES, Game Boy, GBA, Genesis and DS when the built-in player is turned off (needs the matching cores)' },
    psremote: { name: 'PS Remote Play', exes: ['RemotePlay.exe'], args: [], url: 'https://www.playstation.com/en-us/remote-play/', note: 'Stream from your PS5 or PS4', app: true }
  };

  const THEMES = [
    { id: 'cyber', name: 'Cyber', primary: '#FCEE0A', light: '#FFF66B', dark: '#D8CB00', accent: '#00F0FF', accent2: '#FF2A6D', bg: '#0A0A0F' },
    { id: 'violet', name: 'Violet', primary: '#B26BFF', light: '#D3A8FF', dark: '#8E45E8', accent: '#7DF9FF', accent2: '#FF5FD2', bg: '#0B0714' },
    { id: 'crimson', name: 'Crimson', primary: '#FF3B4E', light: '#FF7C89', dark: '#D61F33', accent: '#FFB347', accent2: '#FF6B9D', bg: '#100809' },
    { id: 'emerald', name: 'Emerald', primary: '#2EF2A0', light: '#8CFFCF', dark: '#12C77B', accent: '#00D4FF', accent2: '#C6FF3D', bg: '#06100C' },
    { id: 'ocean', name: 'Ocean', primary: '#3EA8FF', light: '#8CCBFF', dark: '#1E7FDB', accent: '#7CF4FF', accent2: '#8B7CFF', bg: '#060B14' },
    { id: 'sunset', name: 'Sunset', primary: '#FF8A3D', light: '#FFB27D', dark: '#E06A1B', accent: '#FFD166', accent2: '#FF4D8D', bg: '#120A08' }
  ];

  // Simple original line icons (generic symbols, not official logos)
  const pad = (cx, cy, r) => [['ln', cx - r, cy, cx + r, cy], ['ln', cx, cy - r, cx, cy + r]];
  const ICONS = {
    xbox360: [['ring', .5, .5, .42], ['ln', .34, .34, .66, .66], ['ln', .66, .34, .34, .66]],
    ps2: [['tri', .5, .2, .12], ['ring', .8, .5, .1], ['ln', .41, .71, .59, .89], ['ln', .59, .71, .41, .89], ['box', .1, .4, .2, .2, .02]],
    ps1: [['tri', .5, .2, .12], ['ring', .8, .5, .1], ['ln', .41, .71, .59, .89], ['ln', .59, .71, .41, .89], ['box', .1, .4, .2, .2, .02]],
    psp: [['box', .04, .28, .92, .44, .12], ['box', .3, .36, .4, .28, .03], ...pad(.17, .5, .06), ['dot', .83, .5, .05]],
    gamecube: [['box', .14, .2, .72, .66, .12], ['ring', .5, .53, .15], ['box', .38, .08, .24, .12, .03]],
    wii: [['box', .32, .04, .36, .92, .12], ['ring', .5, .26, .08], ['dot', .5, .52, .05]],
    n3ds: [['box', .16, .05, .68, .38, .06], ['box', .1, .52, .8, .4, .07], ['ring', .25, .72, .07], ['dot', .76, .72, .05]],
    nds: [['box', .2, .06, .6, .34, .05], ['box', .1, .5, .8, .42, .07], ...pad(.26, .71, .07), ['dot', .74, .71, .05]],
    gb: [['box', .22, .04, .56, .92, .08], ['box', .3, .12, .4, .3, .03], ...pad(.38, .68, .08), ['dot', .66, .74, .05], ['dot', .74, .64, .05]],
    gba: [['box', .04, .26, .92, .48, .12], ['box', .3, .34, .4, .3, .02], ...pad(.16, .5, .06), ['dot', .84, .46, .045], ['dot', .76, .56, .045]],
    n64: [['ln', .2, .3, .8, .3], ['ln', .2, .3, .2, .9], ['ln', .8, .3, .8, .9], ['ln', .5, .5, .5, .92], ['ring', .5, .42, .08]],
    nes: [['box', .04, .3, .92, .4, .05], ...pad(.22, .5, .09), ['dot', .7, .5, .06], ['dot', .84, .5, .06]],
    snes: [['box', .05, .3, .9, .4, .18], ...pad(.22, .5, .08), ['dot', .78, .42, .04], ['dot', .78, .58, .04], ['dot', .7, .5, .04], ['dot', .86, .5, .04]],
    genesis: [['box', .05, .32, .9, .38, .16], ...pad(.22, .51, .08), ['dot', .6, .54, .045], ['dot', .72, .54, .045], ['dot', .84, .54, .045]],
    windows: [['box', .08, .14, .84, .55, .05], ['ln', .5, .69, .5, .85], ['ln', .3, .86, .7, .86]]
  };

  const DATA = { MOTTO, CONSOLES, EMULATORS, THEMES, ICONS };
  if (typeof module !== 'undefined' && module.exports) module.exports = DATA;
  else window.DATA = DATA;
})();
