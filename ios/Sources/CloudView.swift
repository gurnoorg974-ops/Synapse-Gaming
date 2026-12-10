import SwiftUI

struct CloudView: View {
    @State private var web: WebTarget? = nil

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    Text("Play without downloading games. You need your own accounts and a good internet connection.")
                        .font(.footnote)
                        .foregroundColor(mutedColor)
                        .frame(maxWidth: .infinity, alignment: .leading)
                    GlassCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Xbox Cloud Gaming").font(.headline)
                            Text("Opens inside Synapse. Sign in with your Microsoft account. Needs a Game Pass plan for most games.")
                                .font(.footnote)
                                .foregroundColor(mutedColor)
                            HStack {
                                GlassButton(title: "Play") { open("https://www.xbox.com/play") }
                                GlassButton(title: "My Xbox", primary: false) { open("https://www.xbox.com/remoteplay") }
                            }
                        }
                    }
                    GlassCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("PlayStation Remote Play").font(.headline)
                            Text("Stream games from your own PS5 or PS4 with Sony's PS Remote Play app. Turn on Remote Play in the console settings first.")
                                .font(.footnote)
                                .foregroundColor(mutedColor)
                            GlassButton(title: "Learn more") { openLink("https://www.playstation.com/remote-play/") }
                        }
                    }
                    GlassCard {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("Steam Link").font(.headline)
                            Text("Stream your PC games to your iPhone with Valve's Steam Link app.")
                                .font(.footnote)
                                .foregroundColor(mutedColor)
                            GlassButton(title: "Learn more") { openLink("https://store.steampowered.com/remoteplay") }
                        }
                    }
                }
                .padding()
            }
            .background(Backdrop())
            .navigationTitle("Cloud")
            .fullScreenCover(item: $web) { t in
                WebSheet(url: t.url)
            }
        }
    }

    private func open(_ s: String) {
        if let url = URL(string: s) { web = WebTarget(url: url) }
    }
}
