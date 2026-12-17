import SwiftUI

struct SettingsView: View {
    @EnvironmentObject var theme: ThemeStore
    @EnvironmentObject var library: LibraryStore
    @AppStorage("builtin") private var builtin = true

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    GlassCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Color theme").font(.headline)
                            LazyVGrid(columns: [GridItem(.adaptive(minimum: 80), spacing: 10)], spacing: 14) {
                                ForEach(themePacks) { t in
                                    swatch(t)
                                }
                            }
                        }
                    }
                    GlassCard {
                        Toggle(isOn: $builtin) {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Built-in player").font(.headline)
                                Text("Plays NES, SNES, Game Boy, GBA, Genesis, DS, N64 and PS1 games inside Synapse. Needs internet the first time. Turn it off to open games with another app.")
                                    .font(.footnote)
                                    .foregroundColor(mutedColor)
                            }
                        }
                        .tint(theme.pack.primary)
                    }
                    GlassCard {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Adding games").font(.headline)
                            Text("1. Open the Consoles tab and tap + Add games next to a console.")
                            Text("2. Or open the Files app, go to On My iPhone, Synapse Gaming, and drop files into a console folder.")
                            Text("3. In Library, tap a game and choose an emulator app to open it with.")
                            GlassButton(title: "Rescan games", primary: false) {
                                Task { await library.rescan() }
                            }
                        }
                        .font(.footnote)
                        .foregroundColor(mutedColor)
                    }
                    GlassCard {
                        HStack(spacing: 14) {
                            SMark(size: 64)
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Synapse Gaming").font(.headline)
                                Text(motto)
                                    .font(.subheadline.weight(.semibold))
                                    .foregroundColor(theme.pack.primary)
                                Text("Not affiliated with Sony, Microsoft, Nintendo, Sega, Valve or any other company. Bring your own games.")
                                    .font(.caption)
                                    .foregroundColor(mutedColor)
                            }
                        }
                    }
                }
                .padding()
            }
            .background(Backdrop())
            .navigationTitle("Settings")
        }
    }

    private func swatch(_ t: ThemePack) -> some View {
        let selected = theme.id == t.id
        return Button {
            theme.select(t.id)
        } label: {
            VStack(spacing: 6) {
                Circle()
                    .fill(LinearGradient(colors: [t.primary, t.accent, t.accent2], startPoint: .topLeading, endPoint: .bottomTrailing))
                    .frame(width: 54, height: 54)
                    .overlay(Circle().stroke(selected ? Color.white : Color.white.opacity(0.2), lineWidth: selected ? 3 : 1))
                Text(t.name)
                    .font(.caption)
                    .foregroundColor(Color.white)
            }
        }
        .buttonStyle(StretchStyle())
    }
}
