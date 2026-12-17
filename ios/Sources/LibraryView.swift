import SwiftUI

struct GameCard: View {
    let game: Game

    var body: some View {
        let c = consoleFor(game.console)
        Color.clear
            .aspectRatio(0.8, contentMode: .fit)
            .overlay(
                ZStack(alignment: .bottomLeading) {
                    CoverView(game: game)
                    LinearGradient(colors: [Color.clear, Color.black.opacity(0.85)], startPoint: .center, endPoint: .bottom)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.label.uppercased())
                            .font(.caption2.weight(.bold))
                            .foregroundColor(c.color)
                        Text(game.title)
                            .font(.subheadline.weight(.bold))
                            .foregroundColor(Color.white)
                            .lineLimit(2)
                    }
                    .padding(12)
                }
            )
            .clipShape(RoundedRectangle(cornerRadius: 22))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color.white.opacity(0.15), lineWidth: 1))
    }
}

struct LibraryView: View {
    @EnvironmentObject var theme: ThemeStore
    @EnvironmentObject var library: LibraryStore
    @State private var query = ""
    @State private var filter: String? = nil
    @State private var openGame: Game? = nil
    @State private var play: EmuTarget? = nil
    @AppStorage("builtin") private var builtin = true

    private var shown: [Game] {
        library.games.filter { g in
            (filter == nil || g.console == filter) && (query.isEmpty || g.title.localizedCaseInsensitiveContains(query))
        }
    }

    private var present: [GameConsole] {
        consoles.filter { c in library.games.contains(where: { $0.console == c.id }) }
    }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    Text(motto)
                        .font(.footnote)
                        .foregroundColor(mutedColor)
                    chips
                    if library.games.isEmpty {
                        emptyState
                    } else {
                        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 14)], spacing: 14) {
                            ForEach(shown) { g in
                                GameCard(game: g)
                                    .onTapGesture { tap(g) }
                                    .contextMenu {
                                        Button("Open with another app") { openGame = g }
                                    }
                            }
                        }
                    }
                }
                .padding()
            }
            .background(Backdrop())
            .navigationTitle("Library")
            .searchable(text: $query, prompt: "Search games")
            .sheet(item: $openGame) { g in
                ShareSheet(items: [g.url])
            }
            .fullScreenCover(item: $play) { t in
                PlayerScreen(target: t)
            }
        }
    }

    private func tap(_ g: Game) {
        let c = consoleFor(g.console)
        if builtin, let core = c.ejs {
            play = EmuTarget(game: g, core: core)
        } else {
            openGame = g
        }
    }

    private var chips: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                chip("All", icon: nil, on: filter == nil) { filter = nil }
                ForEach(present) { c in
                    chip(c.label, icon: c.symbol, on: filter == c.id) { filter = c.id }
                }
            }
        }
    }

    private func chip(_ title: String, icon: String?, on: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let icon = icon { Image(systemName: icon) }
                Text(title)
            }
            .font(.footnote.weight(.semibold))
            .padding(.horizontal, 14)
            .padding(.vertical, 8)
            .foregroundColor(on ? theme.pack.primary : Color.white)
            .background(Capsule().fill(on ? theme.pack.primary.opacity(0.2) : Color.white.opacity(0.08)))
            .overlay(Capsule().stroke(on ? theme.pack.primary.opacity(0.6) : Color.white.opacity(0.14), lineWidth: 1))
        }
        .buttonStyle(StretchStyle())
    }

    private var emptyState: some View {
        VStack(spacing: 12) {
            Text("No games yet")
                .font(.title2.weight(.bold))
            Text("Go to the Consoles tab and tap + Add games. You can also drop files into the Synapse Gaming folder in the Files app.")
                .font(.subheadline)
                .foregroundColor(mutedColor)
                .multilineTextAlignment(.center)
            GlassButton(title: "Open the Files app") {
                openFilesApp(path: library.root.path)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 50)
    }
}
