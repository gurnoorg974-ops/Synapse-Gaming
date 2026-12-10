import SwiftUI

extension Color {
    init(hex: UInt32) {
        self.init(.sRGB,
                  red: Double((hex >> 16) & 0xFF) / 255.0,
                  green: Double((hex >> 8) & 0xFF) / 255.0,
                  blue: Double(hex & 0xFF) / 255.0,
                  opacity: 1.0)
    }
}

struct ThemePack: Identifiable {
    let id: String
    let name: String
    let primary: Color
    let light: Color
    let dark: Color
    let accent: Color
    let accent2: Color
    let bg: Color
}

let motto = "Every game. Connected."
let mutedColor = Color(hex: 0x9AA3B5)

let themePacks: [ThemePack] = [
    ThemePack(id: "cyber", name: "Cyber", primary: Color(hex: 0xFCEE0A), light: Color(hex: 0xFFF66B), dark: Color(hex: 0xD8CB00), accent: Color(hex: 0x00F0FF), accent2: Color(hex: 0xFF2A6D), bg: Color(hex: 0x0A0A0F)),
    ThemePack(id: "violet", name: "Violet", primary: Color(hex: 0xB26BFF), light: Color(hex: 0xD3A8FF), dark: Color(hex: 0x8E45E8), accent: Color(hex: 0x7DF9FF), accent2: Color(hex: 0xFF5FD2), bg: Color(hex: 0x0B0714)),
    ThemePack(id: "crimson", name: "Crimson", primary: Color(hex: 0xFF3B4E), light: Color(hex: 0xFF7C89), dark: Color(hex: 0xD61F33), accent: Color(hex: 0xFFB347), accent2: Color(hex: 0xFF6B9D), bg: Color(hex: 0x100809)),
    ThemePack(id: "emerald", name: "Emerald", primary: Color(hex: 0x2EF2A0), light: Color(hex: 0x8CFFCF), dark: Color(hex: 0x12C77B), accent: Color(hex: 0x00D4FF), accent2: Color(hex: 0xC6FF3D), bg: Color(hex: 0x06100C)),
    ThemePack(id: "ocean", name: "Ocean", primary: Color(hex: 0x3EA8FF), light: Color(hex: 0x8CCBFF), dark: Color(hex: 0x1E7FDB), accent: Color(hex: 0x7CF4FF), accent2: Color(hex: 0x8B7CFF), bg: Color(hex: 0x060B14)),
    ThemePack(id: "sunset", name: "Sunset", primary: Color(hex: 0xFF8A3D), light: Color(hex: 0xFFB27D), dark: Color(hex: 0xE06A1B), accent: Color(hex: 0xFFD166), accent2: Color(hex: 0xFF4D8D), bg: Color(hex: 0x120A08))
]

final class ThemeStore: ObservableObject {
    @Published var id: String

    init() {
        id = UserDefaults.standard.string(forKey: "theme") ?? "cyber"
    }

    var pack: ThemePack {
        themePacks.first(where: { $0.id == id }) ?? themePacks[0]
    }

    func select(_ newId: String) {
        id = newId
        UserDefaults.standard.set(newId, forKey: "theme")
    }
}
