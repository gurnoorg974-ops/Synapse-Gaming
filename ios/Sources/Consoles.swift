import SwiftUI

struct GameConsole: Identifiable {
    let id: String
    let label: String
    let folder: String
    let hints: [String]
    let exts: [String]
    let color: Color
    let thumbs: [String]
    let symbol: String
    let tip: String
}

private let delta = "Open with an emulator app such as Delta or RetroArch."
private let fewApps = "Very few iPhone emulator apps support this console."

let consoles: [GameConsole] = [
    GameConsole(id: "xbox360", label: "Xbox 360", folder: "Xbox360", hints: ["xbox360", "x360"], exts: ["xex", "xbla"], color: Color(hex: 0x52B043), thumbs: ["Microsoft - Xbox 360"], symbol: "xmark.circle", tip: "Xbox 360 emulators are not available on iPhone. Try Xbox Cloud Gaming in the Cloud tab."),
    GameConsole(id: "ps2", label: "PS2", folder: "PS2", hints: ["ps2"], exts: ["chd", "cso", "bin"], color: Color(hex: 0x3B6FD4), thumbs: ["Sony - PlayStation 2"], symbol: "play.circle", tip: fewApps),
    GameConsole(id: "gamecube", label: "GameCube", folder: "GameCube", hints: ["gc", "gamecube"], exts: ["gcm", "rvz", "gcz"], color: Color(hex: 0x7B5CD6), thumbs: ["Nintendo - GameCube"], symbol: "cube", tip: fewApps),
    GameConsole(id: "wii", label: "Wii", folder: "Wii", hints: ["wii"], exts: ["wbfs", "wad"], color: Color(hex: 0x2EB5D6), thumbs: ["Nintendo - Wii"], symbol: "dot.radiowaves.left.and.right", tip: fewApps),
    GameConsole(id: "psp", label: "PSP", folder: "PSP", hints: ["psp"], exts: ["pbp", "cso"], color: Color(hex: 0x5A6572), thumbs: ["Sony - PlayStation Portable"], symbol: "rectangle.landscape.rotate", tip: "Open with PPSSPP or RetroArch."),
    GameConsole(id: "n3ds", label: "3DS", folder: "3DS", hints: ["3ds"], exts: ["3ds", "cia", "cxi"], color: Color(hex: 0xE0A030), thumbs: ["Nintendo - Nintendo 3DS"], symbol: "rectangle.split.1x2", tip: fewApps),
    GameConsole(id: "ps1", label: "PS1", folder: "PS1", hints: ["ps1", "psx"], exts: ["cue"], color: Color(hex: 0x3B6FD4), thumbs: ["Sony - PlayStation"], symbol: "play.circle", tip: "Open with an emulator app such as RetroArch."),
    GameConsole(id: "n64", label: "N64", folder: "N64", hints: ["n64"], exts: ["z64", "n64", "v64"], color: Color(hex: 0xD64545), thumbs: ["Nintendo - Nintendo 64"], symbol: "gamecontroller", tip: delta),
    GameConsole(id: "nes", label: "NES", folder: "NES", hints: ["nes"], exts: ["nes"], color: Color(hex: 0xC0392B), thumbs: ["Nintendo - Nintendo Entertainment System"], symbol: "gamecontroller", tip: delta),
    GameConsole(id: "snes", label: "SNES", folder: "SNES", hints: ["snes", "sfc"], exts: ["sfc", "smc"], color: Color(hex: 0x8E6BBF), thumbs: ["Nintendo - Super Nintendo Entertainment System"], symbol: "gamecontroller", tip: delta),
    GameConsole(id: "gb", label: "Game Boy", folder: "GameBoy", hints: ["gb", "gbc", "gameboy"], exts: ["gb", "gbc"], color: Color(hex: 0x7F9A3A), thumbs: ["Nintendo - Game Boy", "Nintendo - Game Boy Color"], symbol: "iphone", tip: delta),
    GameConsole(id: "gba", label: "GBA", folder: "GBA", hints: ["gba"], exts: ["gba"], color: Color(hex: 0x5B4BB5), thumbs: ["Nintendo - Game Boy Advance"], symbol: "rectangle.landscape.rotate", tip: delta),
    GameConsole(id: "genesis", label: "Genesis", folder: "Genesis", hints: ["genesis", "megadrive"], exts: ["md", "gen", "smd"], color: Color(hex: 0x3A6EA5), thumbs: ["Sega - Mega Drive - Genesis"], symbol: "gamecontroller", tip: delta),
    GameConsole(id: "nds", label: "DS", folder: "NDS", hints: ["nds", "nintendods"], exts: ["nds"], color: Color(hex: 0x9AA5B1), thumbs: ["Nintendo - Nintendo DS"], symbol: "rectangle.split.1x2", tip: delta)
]

func consoleFor(_ id: String) -> GameConsole {
    consoles.first(where: { $0.id == id }) ?? consoles[0]
}
