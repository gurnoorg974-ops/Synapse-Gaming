// "Synapse firing" splash: neurons wake up, signals race to the centre, the S lights up,
// the name types in, and a soft ripple spreads out.
(function () {
  const S_POINTS = [[33, 29], [68, 29], [75, 36], [75, 39], [43, 39], [43, 49], [75, 49], [75, 79], [40, 79], [33, 72], [33, 69], [65, 69], [65, 59], [33, 59]];
  const TOTAL = 2600;
  const seg = (p, a, b) => { const x = Math.min(Math.max((p - a) / (b - a), 0), 1); return x * x * (3 - 2 * x); };
  const hexA = (hex, a) => {
    const n = parseInt(hex.slice(1), 16);
    return `rgba(${(n >> 16) & 255},${(n >> 8) & 255},${n & 255},${Math.max(0, Math.min(1, a))})`;
  };

  window.runSplash = function (overlay, theme, motto, onDone) {
    const cv = overlay.querySelector('canvas');
    const ctx = cv.getContext('2d');
    let seed = 5;
    const rnd = () => { seed = (seed * 16807) % 2147483647; return seed / 2147483647; };
    const neurons = Array.from({ length: 12 }, (_, i) => ({ ang: (i / 12) * Math.PI * 2 + rnd() * 0.35, dist: 0.7 + rnd() * 0.5, delay: rnd() }));
    let done = false;
    const finish = () => {
      if (done) return;
      done = true;
      overlay.classList.add('fade');
      setTimeout(() => { overlay.remove(); if (onDone) onDone(); }, 620);
    };
    overlay.addEventListener('click', finish);

    function sMark(c, size, glitchD, alpha) {
      const u = size / 64;
      const mk = () => {
        const p = new Path2D();
        S_POINTS.forEach(([x, y], i) => { const px = (x - 54) * u, py = (y - 54) * u; if (i === 0) p.moveTo(px, py); else p.lineTo(px, py); });
        p.closePath();
        return p;
      };
      const path = mk();
      c.save();
      c.globalAlpha = alpha;
      c.translate(0, 0);
      c.fillStyle = hexA(theme.accent2, 0.95); c.save(); c.translate(glitchD, -glitchD * 0.4); c.fill(path); c.restore();
      c.fillStyle = hexA(theme.accent, 0.95); c.save(); c.translate(-glitchD, glitchD * 0.4); c.fill(path); c.restore();
      c.fillStyle = '#fff'; c.fill(path);
      c.restore();
    }

    const start = performance.now();
    function frame(now) {
      if (done) return;
      const dpr = window.devicePixelRatio || 1;
      const w = overlay.clientWidth, h = overlay.clientHeight;
      if (cv.width !== Math.round(w * dpr)) { cv.width = Math.round(w * dpr); cv.height = Math.round(h * dpr); }
      ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
      const p = Math.min((now - start) / TOTAL, 1);

      const bg = ctx.createLinearGradient(0, 0, 0, h);
      bg.addColorStop(0, '#05050A'); bg.addColorStop(1, theme.bg);
      ctx.fillStyle = bg; ctx.fillRect(0, 0, w, h);
      const glow = (x, y, col, a) => {
        const g = ctx.createRadialGradient(x, y, 0, x, y, w * 0.6);
        g.addColorStop(0, hexA(col, a)); g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
      };
      glow(w * 0.95, 0, theme.accent, 0.16); glow(w * 0.05, h, theme.accent2, 0.15);

      const logoSize = Math.min(210, h * 0.3);
      const c = { x: w / 2, y: h / 2 - logoSize * 0.35 };
      const rad = Math.min(w, h) * 0.36;
      const pts = neurons.map((n) => ({ x: c.x + Math.cos(n.ang) * n.dist * rad * 1.25, y: c.y + Math.sin(n.ang) * n.dist * rad }));
      ctx.lineWidth = 1.5;

      pts.forEach((pt, i) => {
        const grow = seg(p, 0.05 + neurons[i].delay * 0.2, 0.35 + neurons[i].delay * 0.2);
        const nx = pts[(i + 1) % pts.length];
        ctx.strokeStyle = hexA(theme.accent, 0.22 * grow);
        ctx.beginPath(); ctx.moveTo(pt.x, pt.y); ctx.lineTo(nx.x, nx.y); ctx.stroke();
      });
      pts.forEach((pt, i) => {
        const n = neurons[i];
        const grow = seg(p, 0.05 + n.delay * 0.2, 0.35 + n.delay * 0.2);
        const ex = pt.x + (c.x - pt.x) * grow, ey = pt.y + (c.y - pt.y) * grow;
        ctx.strokeStyle = hexA(theme.accent, 0.3 * grow);
        ctx.beginPath(); ctx.moveTo(pt.x, pt.y); ctx.lineTo(ex, ey); ctx.stroke();
        ctx.fillStyle = hexA(theme.accent, 0.18 * grow); ctx.beginPath(); ctx.arc(pt.x, pt.y, 9 * grow, 0, 7); ctx.fill();
        ctx.fillStyle = hexA(theme.accent, grow); ctx.beginPath(); ctx.arc(pt.x, pt.y, 3.5 * grow, 0, 7); ctx.fill();
        const tp = seg(p, 0.30 + n.delay * 0.22, 0.66);
        if (tp > 0 && tp < 1) {
          for (let k = 0; k < 4; k++) {
            const t = Math.max(tp - k * 0.05, 0);
            const a = (1 - k * 0.28) * (1 - tp * 0.3);
            ctx.fillStyle = k === 0 ? `rgba(255,255,255,${a})` : hexA(theme.accent2, a);
            ctx.beginPath(); ctx.arc(pt.x + (c.x - pt.x) * t, pt.y + (c.y - pt.y) * t, 4 - k * 0.7, 0, 7); ctx.fill();
          }
        }
      });

      const rise = seg(p, 0.62, 0.7);
      const flash = 0.22 * rise * (1 - seg(p, 0.7, 0.92));
      if (flash > 0) {
        const g = ctx.createRadialGradient(c.x, c.y, 0, c.x, c.y, rad);
        g.addColorStop(0, hexA(theme.primary, flash)); g.addColorStop(1, 'rgba(0,0,0,0)');
        ctx.fillStyle = g; ctx.fillRect(0, 0, w, h);
      }
      const rp = seg(p, 0.66, 1);
      if (rp > 0 && rp < 1) {
        ctx.lineWidth = 2.5; ctx.strokeStyle = hexA(theme.accent2, 0.5 * (1 - rp));
        ctx.beginPath(); ctx.arc(c.x, c.y, rp * rad * 1.9, 0, 7); ctx.stroke();
        ctx.lineWidth = 1.5; ctx.strokeStyle = hexA(theme.accent, 0.35 * (1 - rp));
        ctx.beginPath(); ctx.arc(c.x, c.y, rp * rad * 1.4, 0, 7); ctx.stroke();
      }

      const logoIn = seg(p, 0.62, 0.78);
      ctx.save();
      ctx.translate(c.x, c.y);
      const sc = 0.6 + 0.4 * logoIn;
      ctx.scale(sc, sc);
      sMark(ctx, logoSize, logoSize * 0.03, logoIn);
      ctx.restore();

      // wordmark
      ctx.textBaseline = 'middle';
      const word = 'SYNAPSE';
      const fs = Math.max(28, Math.min(46, h * 0.06));
      ctx.font = `900 ${fs}px "Segoe UI", system-ui, sans-serif`;
      const gap = fs * 0.18;
      const widths = [...word].map((ch) => ctx.measureText(ch).width);
      const total = widths.reduce((a, b) => a + b, 0) + gap * (word.length - 1);
      let x = c.x - total / 2;
      const wy = c.y + logoSize * 0.5 + fs * 1.3;
      [...word].forEach((ch, i) => {
        const a = seg(p, 0.74 + i * 0.025, 0.82 + i * 0.025);
        ctx.fillStyle = `rgba(255,255,255,${a})`;
        ctx.fillText(ch, x, wy + (1 - a) * 18);
        x += widths[i] + gap;
      });
      ctx.textAlign = 'center';
      ctx.font = `500 ${fs * 0.4}px "Segoe UI", system-ui, sans-serif`;
      ctx.fillStyle = hexA(theme.primary, seg(p, 0.9, 1));
      ctx.fillText('G A M I N G', c.x, wy + fs * 0.95);
      ctx.font = `400 ${fs * 0.3}px "Segoe UI", system-ui, sans-serif`;
      ctx.fillStyle = `rgba(154,163,181,${seg(p, 0.93, 1)})`;
      ctx.fillText(motto.toUpperCase().split('').join(' '), c.x, wy + fs * 1.6);
      ctx.textAlign = 'start';

      if (p < 1) requestAnimationFrame(frame);
      else setTimeout(finish, 450);
    }
    requestAnimationFrame(frame);
  };
})();
