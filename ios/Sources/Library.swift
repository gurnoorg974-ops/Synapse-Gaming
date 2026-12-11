import Foundation
import SwiftUI

struct Game: Identifiable {
    let id: String
    let title: String
    let url: URL
    let console: String
    let ext: String
}

private let junkExts: Set<String> = ["txt", "nfo", "png", "jpg", "jpeg", "sav", "srm", "state", "ini", "xml", "json", "db", "log", "m3u", "sfv", "dat", "cfg", "md5", "sha1", "plist"]

private func words(_ s: String) -> [String] {
    s.lowercased().components(separatedBy: CharacterSet.alphanumerics.inverted).filter { !$0.isEmpty }
}

private func consoleFromFolders(_ names: [String]) -> GameConsole? {
    for n in names {
        let w = words(n)
        let squashed = n.lowercased().filter { $0.isLetter || $0.isNumber }
        for c in consoles {
            for h in c.hints {
                if w.contains(h) || (h.count >= 6 && squashed.contains(h)) { return c }
            }
        }
    }
    return nil
}

// Walks the games folder. Anything inside a console folder counts as a game for that console.
func scanLibrary(root: URL) -> [Game] {
    var out: [Game] = []
    let fm = FileManager.default
    let rootResolved = root.resolvingSymlinksInPath()
    guard let en = fm.enumerator(at: rootResolved, includingPropertiesForKeys: [.isRegularFileKey], options: [.skipsHiddenFiles]) else { return out }
    let rootCount = rootResolved.pathComponents.count
    for case let url as URL in en {
        let values = try? url.resourceValues(forKeys: [.isRegularFileKey])
        if values?.isRegularFile != true { continue }
        let ext = url.pathExtension.lowercased()
        let comps = url.resolvingSymlinksInPath().pathComponents
        let ancestors = Array(Array(comps.dropFirst(rootCount).dropLast()).reversed())
        var found: GameConsole? = nil
        if let byFolder = consoleFromFolders(ancestors), !junkExts.contains(ext) {
            found = byFolder
        } else {
            found = consoles.first(where: { $0.exts.contains(ext) })
        }
        guard let c = found else { continue }
        out.append(Game(id: url.path, title: url.deletingPathExtension().lastPathComponent, url: url, console: c.id, ext: ext))
    }
    out.sort { $0.title.localizedCaseInsensitiveCompare($1.title) == .orderedAscending }
    return out
}

// Copies picked files into a console folder: (copied, skipped, failed)
func copyFiles(_ urls: [URL], to dest: URL) -> (Int, Int, Int) {
    let fm = FileManager.default
    try? fm.createDirectory(at: dest, withIntermediateDirectories: true)
    var copied = 0
    var skipped = 0
    var failed = 0
    for u in urls {
        let access = u.startAccessingSecurityScopedResource()
        defer { if access { u.stopAccessingSecurityScopedResource() } }
        let target = dest.appendingPathComponent(u.lastPathComponent)
        if fm.fileExists(atPath: target.path) {
            skipped += 1
            continue
        }
        do {
            try fm.copyItem(at: u, to: target)
            copied += 1
        } catch {
            failed += 1
        }
    }
    return (copied, skipped, failed)
}

final class LibraryStore: ObservableObject {
    @Published var games: [Game] = []
    let root: URL

    init() {
        root = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    }

    // One folder per console, visible in the Files app under Synapse Gaming
    func ensureFolders() {
        let fm = FileManager.default
        for c in consoles {
            try? fm.createDirectory(at: root.appendingPathComponent(c.folder, isDirectory: true), withIntermediateDirectories: true)
        }
    }

    func rescan() async {
        let r = root
        let found = await Task.detached(priority: .userInitiated) { scanLibrary(root: r) }.value
        await MainActor.run { self.games = found }
    }

    func importFiles(_ urls: [URL], into console: GameConsole) async -> String {
        let dest = root.appendingPathComponent(console.folder, isDirectory: true)
        let result = await Task.detached(priority: .userInitiated) { copyFiles(urls, to: dest) }.value
        await rescan()
        var msg = "Added \(result.0) to \(console.label)"
        if result.1 > 0 { msg += ", \(result.1) already there" }
        if result.2 > 0 { msg += ", \(result.2) failed" }
        return msg
    }
}
