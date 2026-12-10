import SwiftUI
import UniformTypeIdentifiers

struct ConsolesView: View {
    @EnvironmentObject var theme: ThemeStore
    @EnvironmentObject var library: LibraryStore
    @State private var target: GameConsole? = nil
    @State private var showImporter = false
    @State private var message: String? = nil

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    GlassCard {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Your games folder")
                                .font(.headline)
                            Text("Every console has its own folder, already created for you. Tap + Add games to copy files in, or drop them in with the Files app.")
                                .font(.footnote)
                                .foregroundColor(mutedColor)
                            GlassButton(title: "Open in Files", primary: false) {
                                openFilesApp(path: library.root.path)
                            }
                        }
                    }
                    ForEach(consoles) { c in
                        row(c)
                    }
                }
                .padding()
            }
            .background(Backdrop())
            .navigationTitle("Consoles")
            .fileImporter(isPresented: $showImporter, allowedContentTypes: [UTType.item], allowsMultipleSelection: true) { result in
                guard let t = target else { return }
                if case .success(let urls) = result, !urls.isEmpty {
                    Task {
                        let msg = await library.importFiles(urls, into: t)
                        await show(msg)
                    }
                }
            }
            .overlay(alignment: .bottom) {
                if let m = message {
                    Text(m)
                        .font(.footnote.weight(.semibold))
                        .padding(.horizontal, 18)
                        .padding(.vertical, 12)
                        .background(Capsule().fill(Color.black.opacity(0.85)))
                        .overlay(Capsule().stroke(Color.white.opacity(0.2), lineWidth: 1))
                        .padding(.bottom, 24)
                        .transition(.opacity)
                }
            }
        }
    }

    private func row(_ c: GameConsole) -> some View {
        let count = library.games.filter { $0.console == c.id }.count
        return GlassCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack(spacing: 12) {
                    Image(systemName: c.symbol)
                        .font(.title3)
                        .foregroundColor(c.color)
                        .frame(width: 46, height: 46)
                        .background(RoundedRectangle(cornerRadius: 14).fill(c.color.opacity(0.18)))
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.label).font(.headline)
                        Text(count == 1 ? "1 game" : "\(count) games")
                            .font(.footnote)
                            .foregroundColor(mutedColor)
                    }
                    Spacer()
                    GlassButton(title: "+ Add games") {
                        target = c
                        showImporter = true
                    }
                }
                Text(c.tip)
                    .font(.caption)
                    .foregroundColor(mutedColor)
            }
        }
    }

    @MainActor
    private func show(_ text: String) async {
        withAnimation { message = text }
        try? await Task.sleep(nanoseconds: 3_000_000_000)
        withAnimation { message = nil }
    }
}
