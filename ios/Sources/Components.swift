import SwiftUI
import WebKit

// Theme-colored background with two soft glows
struct Backdrop: View {
    @EnvironmentObject var theme: ThemeStore

    var body: some View {
        ZStack {
            theme.pack.bg
            RadialGradient(colors: [theme.pack.accent.opacity(0.18), Color.clear], center: .topTrailing, startRadius: 0, endRadius: 420)
            RadialGradient(colors: [theme.pack.accent2.opacity(0.16), Color.clear], center: .bottomLeading, startRadius: 0, endRadius: 420)
        }
        .ignoresSafeArea()
    }
}

// The S mark (same shape as the app icon)
struct SShape: Shape {
    func path(in rect: CGRect) -> Path {
        let pts: [(CGFloat, CGFloat)] = [(33, 29), (68, 29), (75, 36), (75, 39), (43, 39), (43, 49), (75, 49), (75, 79), (40, 79), (33, 72), (33, 69), (65, 69), (65, 59), (33, 59)]
        let u = min(rect.width, rect.height) / 64
        var p = Path()
        for (i, pt) in pts.enumerated() {
            let point = CGPoint(x: rect.midX + (pt.0 - 54) * u, y: rect.midY + (pt.1 - 54) * u)
            if i == 0 { p.move(to: point) } else { p.addLine(to: point) }
        }
        p.closeSubpath()
        return p
    }
}

struct SMark: View {
    var size: CGFloat
    @EnvironmentObject var theme: ThemeStore

    var body: some View {
        ZStack {
            SShape().fill(theme.pack.accent2).offset(x: size * 0.05, y: -size * 0.02)
            SShape().fill(theme.pack.accent).offset(x: -size * 0.05, y: size * 0.02)
            SShape().fill(Color.white)
        }
        .frame(width: size, height: size)
    }
}

// Squash and stretch when pressed
struct StretchStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .scaleEffect(x: configuration.isPressed ? 1.08 : 1.0, y: configuration.isPressed ? 0.9 : 1.0)
            .animation(.spring(response: 0.3, dampingFraction: 0.45), value: configuration.isPressed)
    }
}

struct GlassButton: View {
    let title: String
    var primary: Bool = true
    let action: () -> Void
    @EnvironmentObject var theme: ThemeStore

    var body: some View {
        Button(action: action) {
            Text(title)
                .font(.subheadline.weight(.bold))
                .padding(.horizontal, 20)
                .padding(.vertical, 11)
                .foregroundColor(primary ? Color.black : Color.white)
                .background(
                    Capsule().fill(primary
                                   ? AnyShapeStyle(LinearGradient(colors: [theme.pack.light, theme.pack.primary, theme.pack.dark], startPoint: .top, endPoint: .bottom))
                                   : AnyShapeStyle(Color.white.opacity(0.12)))
                )
                .overlay(Capsule().stroke(Color.white.opacity(0.25), lineWidth: 1))
        }
        .buttonStyle(StretchStyle())
    }
}

struct GlassCard<Content: View>: View {
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        content
            .padding(16)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 22).fill(Color.white.opacity(0.08)))
            .overlay(RoundedRectangle(cornerRadius: 22).stroke(Color.white.opacity(0.14), lineWidth: 1))
    }
}

struct ShareSheet: UIViewControllerRepresentable {
    let items: [Any]

    func makeUIViewController(context: Context) -> UIActivityViewController {
        UIActivityViewController(activityItems: items, applicationActivities: nil)
    }

    func updateUIViewController(_ uiViewController: UIActivityViewController, context: Context) {}
}

struct WebTarget: Identifiable {
    let id = UUID()
    let url: URL
}

struct WebView: UIViewRepresentable {
    let url: URL

    func makeUIView(context: Context) -> WKWebView {
        let cfg = WKWebViewConfiguration()
        cfg.allowsInlineMediaPlayback = true
        cfg.mediaTypesRequiringUserActionForPlayback = []
        let web = WKWebView(frame: .zero, configuration: cfg)
        web.customUserAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
        web.load(URLRequest(url: url))
        return web
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {}
}

struct WebSheet: View {
    let url: URL
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        ZStack(alignment: .topTrailing) {
            WebView(url: url).ignoresSafeArea()
            Button {
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.title)
                    .foregroundColor(Color.white.opacity(0.9))
                    .padding()
            }
        }
    }
}

func openFilesApp(path: String) {
    let enc = path.addingPercentEncoding(withAllowedCharacters: .urlPathAllowed) ?? path
    if let url = URL(string: "shareddocuments://" + enc) {
        UIApplication.shared.open(url)
    }
}

func openLink(_ s: String) {
    if let url = URL(string: s) { UIApplication.shared.open(url) }
}
