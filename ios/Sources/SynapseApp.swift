import SwiftUI

@main
struct SynapseGamingApp: App {
    @StateObject private var theme = ThemeStore()
    @StateObject private var library = LibraryStore()

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environmentObject(theme)
                .environmentObject(library)
        }
    }
}

struct ContentView: View {
    @EnvironmentObject var theme: ThemeStore
    @EnvironmentObject var library: LibraryStore
    @State private var showSplash = true

    var body: some View {
        ZStack {
            TabView {
                LibraryView()
                    .tabItem { Label("Library", systemImage: "house") }
                ConsolesView()
                    .tabItem { Label("Consoles", systemImage: "square.grid.2x2") }
                CloudView()
                    .tabItem { Label("Cloud", systemImage: "cloud") }
                SettingsView()
                    .tabItem { Label("Settings", systemImage: "gearshape") }
            }
            .tint(theme.pack.primary)

            if showSplash {
                SplashView {
                    withAnimation(.easeOut(duration: 0.6)) { showSplash = false }
                }
                .transition(.opacity)
                .zIndex(1)
            }
        }
        .preferredColorScheme(.dark)
        .task {
            library.ensureFolders()
            await library.rescan()
        }
    }
}
