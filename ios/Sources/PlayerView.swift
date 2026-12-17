import SwiftUI
import WebKit

struct EmuTarget: Identifiable {
    let id = UUID()
    let game: Game
    let core: String
}

// Lets the web page read the game file from disk: synapse-rom://rom/<token>/<file name>
final class RomSchemeHandler: NSObject, WKURLSchemeHandler {
    var files: [String: URL] = [:]

    func webView(_ webView: WKWebView, start urlSchemeTask: WKURLSchemeTask) {
        guard let url = urlSchemeTask.request.url else {
            urlSchemeTask.didFailWithError(URLError(.badURL))
            return
        }
        let parts = url.path.split(separator: "/").map(String.init)
        guard let token = parts.first,
              let file = files[token],
              let data = try? Data(contentsOf: file, options: .alwaysMapped) else {
            urlSchemeTask.didFailWithError(URLError(.fileDoesNotExist))
            return
        }
        let headers = [
            "Content-Type": "application/octet-stream",
            "Content-Length": String(data.count),
            "Access-Control-Allow-Origin": "*"
        ]
        if let resp = HTTPURLResponse(url: url, statusCode: 200, httpVersion: "HTTP/1.1", headerFields: headers) {
            urlSchemeTask.didReceive(resp)
            urlSchemeTask.didReceive(data)
            urlSchemeTask.didFinish()
        } else {
            urlSchemeTask.didFailWithError(URLError(.cannotParseResponse))
        }
    }

    func webView(_ webView: WKWebView, stop urlSchemeTask: WKURLSchemeTask) {}
}

struct EmulatorWebView: UIViewRepresentable {
    let target: EmuTarget
    let colorHex: String

    func makeCoordinator() -> RomSchemeHandler {
        RomSchemeHandler()
    }

    func makeUIView(context: Context) -> WKWebView {
        let handler = context.coordinator
        handler.files["1"] = target.game.url
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        cfg.mediaTypesRequiringUserActionForPlayback = []
        cfg.setURLSchemeHandler(handler, forURLScheme: "synapse-rom")
        let web = WKWebView(frame: .zero, configuration: cfg)
        web.isOpaque = false
        web.backgroundColor = UIColor.black
        web.scrollView.isScrollEnabled = false
        web.scrollView.bounces = false
        web.loadHTMLString(pageHTML(), baseURL: URL(string: "https://synapse.app/"))
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}

    // Retro consoles run in EmulatorJS (https://emulatorjs.org)
    private func pageHTML() -> String {
        let name = target.game.url.lastPathComponent.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? "game"
        let cfg: [String: String] = [
            "core": target.core,
            "url": "synapse-rom://rom/1/" + name,
            "title": target.game.title,
            "color": colorHex
        ]
        var json = "{}"
        if let data = try? JSONSerialization.data(withJSONObject: cfg), let s = String(data: data, encoding: .utf8) {
            json = s
        }
        let safe = json.replacingOccurrences(of: "<", with: "\\u003c")
        return """
        <!doctype html>
        <html>
        <head>
        <meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1, user-scalable=no, viewport-fit=cover">
        <style>
        html, body { margin: 0; height: 100%; background: #000; overflow: hidden; }
        #game { width: 100%; height: 100%; }
        </style>
        </head>
        <body>
        <div id="game"></div>
        <script>
        const cfg = \(safe);
        window.EJS_player = '#game';
        window.EJS_core = cfg.core;
        window.EJS_gameUrl = cfg.url;
        window.EJS_gameName = cfg.title;
        window.EJS_color = cfg.color;
        window.EJS_pathtodata = 'https://cdn.emulatorjs.org/stable/data/';
        window.EJS_startOnLoaded = true;
        </script>
        <script src="https://cdn.emulatorjs.org/stable/data/loader.js"></script>
        </body>
        </html>
        """
    }
}

private func accentHex(_ themeId: String) -> String {
    switch themeId {
    case "violet": return "#7DF9FF"
    case "crimson": return "#FFB347"
    case "emerald": return "#00D4FF"
    case "ocean": return "#7CF4FF"
    case "sunset": return "#FFD166"
    default: return "#00F0FF"
    }
}

struct PlayerScreen: View {
    let target: EmuTarget
    @Environment(\.dismiss) private var dismiss
    @EnvironmentObject var theme: ThemeStore

    var body: some View {
        ZStack(alignment: .topTrailing) {
            Color.black.ignoresSafeArea()
            EmulatorWebView(target: target, colorHex: accentHex(theme.id))
                .ignoresSafeArea()
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.title)
                    .foregroundColor(Color.white.opacity(0.75))
                    .padding(14)
            }
        }
        .statusBarHidden(true)
        .onAppear { UIApplication.shared.isIdleTimerDisabled = true }
        .onDisappear { UIApplication.shared.isIdleTimerDisabled = false }
    }
}
