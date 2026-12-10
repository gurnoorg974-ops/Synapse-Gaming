import SwiftUI

private struct Neuron {
    let ang: Double
    let dist: Double
    let delay: Double
}

// Smooth 0..1 ramp between two points of the timeline
private func seg(_ p: Double, _ a: Double, _ b: Double) -> Double {
    let x = min(max((p - a) / (b - a), 0), 1)
    return x * x * (3 - 2 * x)
}

// "Synapse firing": neurons wake up, signals race to the centre, the S lights up,
// the name types in, and a soft ripple spreads out.
struct SplashView: View {
    let onDone: () -> Void
    @EnvironmentObject var theme: ThemeStore
    @State private var start = Date()
    private let total = 2.6

    init(onDone: @escaping () -> Void) {
        self.onDone = onDone
    }

    private let neurons: [Neuron] = {
        var seed: UInt64 = 5
        func rnd() -> Double {
            seed = (seed &* 16807) % 2147483647
            return Double(seed) / 2147483647.0
        }
        var list: [Neuron] = []
        for i in 0..<12 {
            let ang = Double(i) / 12.0 * 2.0 * Double.pi + rnd() * 0.35
            let dist = 0.7 + rnd() * 0.5
            let delay = rnd()
            list.append(Neuron(ang: ang, dist: dist, delay: delay))
        }
        return list
    }()

    private func logoSize(_ size: CGSize) -> Double {
        min(210.0, Double(min(size.width, size.height)) * 0.5)
    }

    var body: some View {
        GeometryReader { geo in
            TimelineView(.animation) { timeline in
                let p = min(max(timeline.date.timeIntervalSince(start) / total, 0), 1)
                ZStack {
                    theme.pack.bg
                    Canvas { ctx, size in
                        draw(&ctx, size: size, p: p)
                    }
                    textLayer(p: p, size: geo.size)
                }
            }
        }
        .ignoresSafeArea()
        .contentShape(Rectangle())
        .onTapGesture { onDone() }
        .onAppear {
            start = Date()
            DispatchQueue.main.asyncAfter(deadline: .now() + total + 0.45) { onDone() }
        }
    }

    private func textLayer(p: Double, size: CGSize) -> some View {
        let ls = logoSize(size)
        let cy = Double(size.height) / 2.0 - 70.0
        return VStack(spacing: 8) {
            HStack(spacing: 4) {
                ForEach(Array("SYNAPSE".enumerated()), id: \.offset) { item in
                    let a = seg(p, 0.74 + Double(item.offset) * 0.025, 0.82 + Double(item.offset) * 0.025)
                    Text(String(item.element))
                        .font(.system(size: 38, weight: .black))
                        .foregroundColor(Color.white)
                        .opacity(a)
                        .offset(y: CGFloat((1 - a) * 18))
                }
            }
            Text("G A M I N G")
                .font(.system(size: 15, weight: .medium))
                .foregroundColor(theme.pack.primary)
                .opacity(seg(p, 0.9, 1.0))
            Text(motto.uppercased())
                .font(.system(size: 10))
                .tracking(3)
                .foregroundColor(mutedColor)
                .opacity(seg(p, 0.93, 1.0))
        }
        .position(x: size.width / 2, y: CGFloat(cy + ls / 2.0 + 84.0))
    }

    private func draw(_ ctx: inout GraphicsContext, size: CGSize, p: Double) {
        let w = Double(size.width)
        let h = Double(size.height)
        let cx = w / 2.0
        let cy = h / 2.0 - 70.0
        let rad = min(w, h) * 0.36
        let accent = theme.pack.accent
        let accent2 = theme.pack.accent2
        let primary = theme.pack.primary

        var pts: [(Double, Double)] = []
        for n in neurons {
            pts.append((cx + cos(n.ang) * n.dist * rad, cy + sin(n.ang) * n.dist * rad))
        }

        for i in 0..<pts.count {
            let n = neurons[i]
            let grow = seg(p, 0.05 + n.delay * 0.2, 0.35 + n.delay * 0.2)
            let a = pts[i]
            let b = pts[(i + 1) % pts.count]

            var edge = Path()
            edge.move(to: CGPoint(x: a.0, y: a.1))
            edge.addLine(to: CGPoint(x: b.0, y: b.1))
            ctx.stroke(edge, with: .color(accent.opacity(0.22 * grow)), lineWidth: 1.5)

            var spoke = Path()
            spoke.move(to: CGPoint(x: a.0, y: a.1))
            spoke.addLine(to: CGPoint(x: a.0 + (cx - a.0) * grow, y: a.1 + (cy - a.1) * grow))
            ctx.stroke(spoke, with: .color(accent.opacity(0.3 * grow)), lineWidth: 1.5)

            let glow = 9.0 * grow
            ctx.fill(Path(ellipseIn: CGRect(x: a.0 - glow, y: a.1 - glow, width: glow * 2, height: glow * 2)), with: .color(accent.opacity(0.18 * grow)))
            let dot = 3.5 * grow
            ctx.fill(Path(ellipseIn: CGRect(x: a.0 - dot, y: a.1 - dot, width: dot * 2, height: dot * 2)), with: .color(accent.opacity(grow)))

            let tp = seg(p, 0.30 + n.delay * 0.22, 0.66)
            if tp > 0 && tp < 1 {
                for k in 0..<4 {
                    let t = max(tp - Double(k) * 0.05, 0)
                    let alpha = (1 - Double(k) * 0.28) * (1 - tp * 0.3)
                    let px = a.0 + (cx - a.0) * t
                    let py = a.1 + (cy - a.1) * t
                    let r = 4.0 - Double(k) * 0.7
                    let color = (k == 0 ? Color.white : accent2).opacity(alpha)
                    ctx.fill(Path(ellipseIn: CGRect(x: px - r, y: py - r, width: r * 2, height: r * 2)), with: .color(color))
                }
            }
        }

        let flash = 0.22 * seg(p, 0.62, 0.7) * (1 - seg(p, 0.7, 0.92))
        if flash > 0 {
            let rect = CGRect(x: cx - rad, y: cy - rad, width: rad * 2, height: rad * 2)
            ctx.fill(Path(ellipseIn: rect), with: .radialGradient(Gradient(colors: [primary.opacity(flash), Color.clear]), center: CGPoint(x: cx, y: cy), startRadius: 0, endRadius: rad))
        }

        let rp = seg(p, 0.66, 1.0)
        if rp > 0 && rp < 1 {
            let r1 = rp * rad * 1.9
            ctx.stroke(Path(ellipseIn: CGRect(x: cx - r1, y: cy - r1, width: r1 * 2, height: r1 * 2)), with: .color(accent2.opacity(0.5 * (1 - rp))), lineWidth: 2.5)
            let r2 = rp * rad * 1.4
            ctx.stroke(Path(ellipseIn: CGRect(x: cx - r2, y: cy - r2, width: r2 * 2, height: r2 * 2)), with: .color(accent.opacity(0.35 * (1 - rp))), lineWidth: 1.5)
        }

        let logoIn = seg(p, 0.62, 0.78)
        if logoIn > 0 {
            let ls = logoSize(size) * (0.6 + 0.4 * logoIn)
            let rect = CGRect(x: cx - ls / 2, y: cy - ls / 2, width: ls, height: ls)
            let path = SShape().path(in: rect)
            let d = ls * 0.03
            ctx.fill(path.offsetBy(dx: CGFloat(d), dy: CGFloat(-d * 0.4)), with: .color(accent2.opacity(0.95 * logoIn)))
            ctx.fill(path.offsetBy(dx: CGFloat(-d), dy: CGFloat(d * 0.4)), with: .color(accent.opacity(0.95 * logoIn)))
            ctx.fill(path, with: .color(Color.white.opacity(logoIn)))
        }
    }
}
