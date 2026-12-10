import SwiftUI

private func stableHash(_ s: String) -> String {
    var h: UInt64 = 5381
    for b in s.utf8 { h = (h &* 33) &+ UInt64(b) }
    return String(h, radix: 16)
}

private func cleanName(_ s: String) -> String {
    let bad: Set<Character> = ["&", "*", "/", ":", "<", ">", "?", "\\", "|", "\"", "`"]
    var out = ""
    for ch in s { out.append(bad.contains(ch) ? "_" : ch) }
    return out
}

// Box art from the public libretro thumbnail server, cached on the phone
actor CoverLoader {
    static let shared = CoverLoader()
    private var memory: [String: UIImage] = [:]

    func cover(consoleId: String, title: String) async -> UIImage? {
        let c = consoleFor(consoleId)
        if c.thumbs.isEmpty { return nil }
        let key = stableHash(consoleId + "|" + title)
        if let m = memory[key] { return m }
        let fm = FileManager.default
        let dir = fm.urls(for: .cachesDirectory, in: .userDomainMask)[0].appendingPathComponent("covers", isDirectory: true)
        try? fm.createDirectory(at: dir, withIntermediateDirectories: true)
        let hit = dir.appendingPathComponent(key + ".png")
        let miss = dir.appendingPathComponent(key + ".none")
        if let data = try? Data(contentsOf: hit), let img = UIImage(data: data) {
            memory[key] = img
            return img
        }
        if fm.fileExists(atPath: miss.path) { return nil }

        let base = cleanName(title.replacingOccurrences(of: "_", with: " ").trimmingCharacters(in: .whitespaces))
        var names = [base]
        if !base.contains("(") {
            names += ["\(base) (USA)", "\(base) (Europe)", "\(base) (USA, Europe)", "\(base) (World)", "\(base) (Japan)"]
        }
        var networkError = false
        for sys in c.thumbs {
            for name in names {
                guard let es = sys.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
                      let en = name.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed),
                      let url = URL(string: "https://thumbnails.libretro.com/\(es)/Named_Boxarts/\(en).png") else { continue }
                do {
                    let (data, resp) = try await URLSession.shared.data(from: url)
                    if let http = resp as? HTTPURLResponse, http.statusCode == 200, let img = UIImage(data: data) {
                        try? data.write(to: hit)
                        memory[key] = img
                        return img
                    }
                } catch {
                    networkError = true
                }
            }
        }
        if !networkError { try? Data().write(to: miss) }
        return nil
    }
}

struct CoverView: View {
    let game: Game
    @State private var image: UIImage? = nil

    init(game: Game) {
        self.game = game
    }

    var body: some View {
        let c = consoleFor(game.console)
        GeometryReader { geo in
            ZStack {
                LinearGradient(colors: [c.color.opacity(0.85), Color(hex: 0x0A0A0F)], startPoint: .topLeading, endPoint: .bottomTrailing)
                if let image = image {
                    Image(uiImage: image)
                        .resizable()
                        .scaledToFill()
                        .frame(width: geo.size.width, height: geo.size.height)
                        .clipped()
                } else {
                    Image(systemName: c.symbol)
                        .font(.system(size: 44))
                        .foregroundColor(Color.white.opacity(0.4))
                }
            }
        }
        .task {
            image = await CoverLoader.shared.cover(consoleId: game.console, title: game.title)
        }
    }
}
