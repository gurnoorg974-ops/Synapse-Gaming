const { app, BrowserWindow, ipcMain, dialog, shell, Menu, protocol, net } = require('electron');
const path = require('path');
const os = require('os');
const fs = require('fs');
const crypto = require('crypto');
const { spawn } = require('child_process');
const { Readable, Transform } = require('stream');
const { pipeline } = require('stream/promises');
const { pathToFileURL } = require('url');
const DATA = require('./src/data.js');

if (process.env.SYNAPSE_DATA_DIR) app.setPath('userData', process.env.SYNAPSE_DATA_DIR);

// Lets the built-in player read game files from disk (synapse-rom://rom/<token>/<file name>)
protocol.registerSchemesAsPrivileged([
  { scheme: 'synapse-rom', privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, stream: true } }
]);
const romTokens = new Map();
let romCounter = 0;

let win = null;

// ---------- settings ----------
const settingsFile = () => path.join(app.getPath('userData'), 'settings.json');
function loadSettings() {
  let s = {};
  try { s = JSON.parse(fs.readFileSync(settingsFile(), 'utf8')); } catch (e) { /* first run */ }
  return { theme: 'cyber', root: null, steamPath: null, emulators: {}, ...s, emulators: { ...(s.emulators || {}) } };
}
function saveSettings(s) {
  fs.mkdirSync(path.dirname(settingsFile()), { recursive: true });
  fs.writeFileSync(settingsFile(), JSON.stringify(s, null, 2));
}

// ---------- library ----------
const JUNK = new Set(['txt', 'nfo', 'png', 'jpg', 'jpeg', 'sav', 'srm', 'state', 'ini', 'xml', 'json', 'db', 'log', 'm3u', 'sfv', 'dat', 'cfg', 'md5', 'sha1']);
const words = (s) => s.toLowerCase().split(/[^a-z0-9]+/).filter(Boolean);
const extOf = (name) => path.extname(name).slice(1).toLowerCase();


// ---------- Xbox 360 file types ----------
// .xex and .zar are recognised by name. A .iso is only called Xbox 360 when it carries the Xbox disc signature
// (so PS2 and GameCube discs are left alone). GOD and XBLA packages often have no extension at all, so those
// are recognised by their header ("LIVE", "PIRS" or "CON ").
const XDVDFS_MAGIC = 'MICROSOFT*XBOX*MEDIA';
const XDVDFS_OFFSETS = [0x0, 0x02080000, 0x0FD90000, 0x18300000]; // plain, XGD3, XGD2, XGD1
function readBytes(file, pos, len) {
  let fd;
  try {
    fd = fs.openSync(file, 'r');
    const buf = Buffer.alloc(len);
    const n = fs.readSync(fd, buf, 0, len, pos);
    return buf.subarray(0, n);
  } catch (e) {
    return Buffer.alloc(0);
  } finally {
    if (fd !== undefined) { try { fs.closeSync(fd); } catch (e) { /* ignore */ } }
  }
}
function isXboxIso(file) {
  for (const off of XDVDFS_OFFSETS) {
    if (readBytes(file, off + 0x10000, 20).toString('latin1') === XDVDFS_MAGIC) return true;
  }
  return false;
}
function isStfsPackage(file) {
  const m = readBytes(file, 0, 4).toString('latin1');
  return m === 'LIVE' || m === 'PIRS' || m === 'CON ';
}
function utf16be(buf) {
  const b = Buffer.from(buf);
  for (let i = 0; i + 1 < b.length; i += 2) { const t = b[i]; b[i] = b[i + 1]; b[i + 1] = t; }
  return b.toString('utf16le').replace(/\0.*$/s, '').trim();
}
// Real game name from a GOD/XBLA package header (the file itself is often named like 584111F7)
function stfsTitle(file) {
  return utf16be(readBytes(file, 0x1691, 0x80)) || utf16be(readBytes(file, 0x411, 0x80));
}

function consoleFromFolders(names) {
  // nearest folder first
  for (const n of names) {
    const w = words(n);
    const squashed = n.toLowerCase().replace(/[^a-z0-9]/g, '');
    const c = DATA.CONSOLES.find((x) => x.hints.some((h) => w.includes(h) || (h.length >= 6 && squashed.includes(h))));
    if (c) return c;
  }
  return null;
}

function scanLibrary(root) {
  const games = [];
  let visited = 0;
  function walk(dir, ancestors, depth) {
    if (depth > 8 || visited > 50000) return;
    let entries = [];
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
    for (const e of entries) {
      visited++;
      if (e.name.startsWith('.')) continue;
      const full = path.join(dir, e.name);
      if (e.isDirectory()) {
        // GOD games keep their data in a "<name>.data" folder next to the header file. Not games themselves.
        if (/\.data$/i.test(e.name) && (consoleFromFolders(ancestors) || {}).id === 'xbox360') continue;
        walk(full, [e.name, ...ancestors], depth + 1);
        continue;
      }
      const ext = extOf(e.name);
      const byFolder = consoleFromFolders(ancestors);
      let c = null;
      let title = path.basename(e.name, path.extname(e.name));
      if (byFolder && byFolder.id === 'xbox360') {
        if (ext === 'iso') c = byFolder;
        else if (byFolder.exts.includes(ext)) c = byFolder;
        else if (!JUNK.has(ext) && ext.length < 8 && isStfsPackage(full)) c = byFolder;
        if (c && ext !== 'iso' && ext !== 'xex' && ext !== 'zar') title = stfsTitle(full) || title;
      } else if (byFolder && !JUNK.has(ext)) {
        c = byFolder;
      } else if (ext === 'iso') {
        c = isXboxIso(full) ? DATA.CONSOLES.find((x) => x.id === 'xbox360') : null;
      } else {
        c = DATA.CONSOLES.find((x) => x.exts.includes(ext)) || null;
      }
      if (!c) continue;
      let size = 0;
      try { size = fs.statSync(full).size; } catch (err) { /* ignore */ }
      games.push({ title, path: full, console: c.id, ext, size });
    }
  }
  walk(root, [], 0);
  games.sort((a, b) => a.title.toLowerCase().localeCompare(b.title.toLowerCase()));
  return games;
}

function ensureFolders(root) {
  try {
    fs.mkdirSync(root, { recursive: true });
    const existing = new Set(fs.readdirSync(root).map((n) => n.toLowerCase()));
    for (const c of DATA.CONSOLES) {
      if (!existing.has(c.folder.toLowerCase())) fs.mkdirSync(path.join(root, c.folder), { recursive: true });
    }
    return true;
  } catch (e) {
    return false;
  }
}

function copyWithProgress(src, dest, onBytes) {
  return new Promise((resolve, reject) => {
    const rs = fs.createReadStream(src);
    const ws = fs.createWriteStream(dest);
    rs.on('data', (chunk) => onBytes(chunk.length));
    rs.on('error', reject);
    ws.on('error', reject);
    ws.on('finish', resolve);
    rs.pipe(ws);
  });
}

// ---------- Xbox 360 title info (for real game icons) ----------
function hex8(n) { return n.toString(16).toUpperCase().padStart(8, '0'); }
function xexTitleId(buf) {
  if (buf.length < 0x20 || buf.toString('latin1', 0, 4) !== 'XEX2') return null;
  const count = buf.readUInt32BE(0x14);
  for (let i = 0; i < count && 0x1C + i * 8 + 4 <= buf.length; i++) {
    const key = buf.readUInt32BE(0x18 + i * 8);
    const val = buf.readUInt32BE(0x1C + i * 8);
    if (key === 0x00040006 && val + 0x10 <= buf.length) return hex8(buf.readUInt32BE(val + 0xC)); // execution info: title id
  }
  return null;
}
// Finds default.xex inside an Xbox disc image and returns its first bytes
function isoDefaultXex(file) {
  for (const off of XDVDFS_OFFSETS) {
    const vd = readBytes(file, off + 0x10000, 0x20);
    if (vd.length < 0x20 || vd.toString('latin1', 0, 20) !== XDVDFS_MAGIC) continue;
    const rootSector = vd.readUInt32LE(0x14);
    const rootSize = vd.readUInt32LE(0x18);
    const dir = readBytes(file, off + rootSector * 2048, Math.min(rootSize, 1 << 20));
    const seen = new Set();
    const stack = [0];
    while (stack.length) {
      const p = stack.pop();
      if (seen.has(p)) continue;
      seen.add(p);
      const o = p * 4;
      if (o + 14 > dir.length) continue;
      const left = dir.readUInt16LE(o), right = dir.readUInt16LE(o + 2);
      if (left === 0xFFFF && right === 0xFFFF) continue;
      const sector = dir.readUInt32LE(o + 4);
      const nameLen = dir[o + 13];
      const name = dir.toString('latin1', o + 14, o + 14 + nameLen);
      if (name.toLowerCase() === 'default.xex') return readBytes(file, off + sector * 2048, 0x2000);
      if (left) stack.push(left);
      if (right) stack.push(right);
    }
  }
  return null;
}
const PNG_MAGIC = Buffer.from([0x89, 0x50, 0x4E, 0x47]);
function xboxTitleInfo(file) {
  const head = readBytes(file, 0, 0x9800);
  const magic = head.toString('latin1', 0, 4);
  let info = null;
  if (magic === 'LIVE' || magic === 'PIRS' || magic === 'CON ') {
    if (head.length < 0x364) return null;
    info = { titleId: hex8(head.readUInt32BE(0x360)), png: null };
    // The package carries its own icon: the game's title icon first, then the package thumbnail
    const sizes = head.length > 0x171A ? [[0x571A, head.readUInt32BE(0x1716)], [0x171A, head.readUInt32BE(0x1712)]] : [];
    for (const [pos, len] of sizes) {
      if (len > 8 && len <= 0x4000 && head.length >= pos + len && head.subarray(pos, pos + 4).equals(PNG_MAGIC)) { info.png = head.subarray(pos, pos + len); break; }
    }
  } else if (magic === 'XEX2') {
    info = { titleId: xexTitleId(head), png: null };
  } else {
    const x = isoDefaultXex(file);
    if (x) info = { titleId: xexTitleId(x), png: null };
  }
  return info && info.titleId && info.titleId !== '00000000' ? info : null;
}
async function getXboxCover(file) {
  const info = xboxTitleInfo(file);
  if (!info) return null;
  const dir = path.join(app.getPath('userData'), 'covers');
  fs.mkdirSync(dir, { recursive: true });
  const base = path.join(dir, 'x360-' + info.titleId);
  for (const ext of ['.png', '.jpg']) if (fs.existsSync(base + ext)) return pathToFileURL(base + ext).href;
  if (fs.existsSync(base + '.none')) return null;
  if (info.png) { fs.writeFileSync(base + '.png', info.png); return pathToFileURL(base + '.png').href; }
  // Xbox's own picture store, keyed by title id
  const id = '66acd000-77fe-1000-9115-d802' + info.titleId.toLowerCase();
  let networkError = false;
  for (const host of ['https://download-ssl.xbox.com', 'http://download.xbox.com']) {
    for (const [ext, name] of [['.jpg', 'boxartlg.jpg'], ['.png', 'tile.png'], ['.jpg', 'boxartsm.jpg']]) {
      try {
        const res = await fetch(`${host}/content/images/${id}/1033/${name}`);
        if (!res.ok) continue;
        const buf = Buffer.from(await res.arrayBuffer());
        if (buf.length < 500) continue;
        fs.writeFileSync(base + ext, buf);
        return pathToFileURL(base + ext).href;
      } catch (e) { networkError = true; }
    }
  }
  if (!networkError) fs.writeFileSync(base + '.none', '');
  return null;
}

// ---------- covers ----------
const clean = (s) => s.replace(/[&*/:<>?\\|"`]/g, '_');
async function getCover(consoleId, title, gamePath) {
  if (consoleId === 'xbox360' && gamePath) {
    try { const u = await getXboxCover(gamePath); if (u) return u; } catch (e) { /* fall back to name lookup */ }
  }
  const c = DATA.CONSOLES.find((x) => x.id === consoleId);
  if (!c || !c.thumbs.length) return null;
  const dir = path.join(app.getPath('userData'), 'covers');
  fs.mkdirSync(dir, { recursive: true });
  const key = crypto.createHash('sha1').update(consoleId + '|' + title).digest('hex').slice(0, 16);
  const hit = path.join(dir, key + '.png');
  const miss = path.join(dir, key + '.none');
  if (fs.existsSync(hit)) return pathToFileURL(hit).href;
  if (fs.existsSync(miss)) return null;
  const t = clean(title.replace(/_/g, ' ').trim());
  const names = [t];
  if (!t.includes('(')) names.push(`${t} (USA)`, `${t} (Europe)`, `${t} (USA, Europe)`, `${t} (World)`, `${t} (Japan)`);
  let networkError = false;
  for (const sys of c.thumbs) {
    for (const name of names) {
      try {
        const url = `https://thumbnails.libretro.com/${encodeURIComponent(sys)}/Named_Boxarts/${encodeURIComponent(name)}.png`;
        const res = await fetch(url);
        if (res.ok) {
          fs.writeFileSync(hit, Buffer.from(await res.arrayBuffer()));
          return pathToFileURL(hit).href;
        }
      } catch (e) {
        networkError = true;
      }
    }
  }
  if (!networkError) fs.writeFileSync(miss, '');
  return null;
}

// ---------- emulators and apps ----------
function detectEmulators(folder) {
  const found = {};
  let visited = 0;
  const want = new Map();
  for (const [id, emu] of Object.entries(DATA.EMULATORS)) for (const exe of emu.exes) want.set(exe.toLowerCase(), id);
  function walk(dir, depth) {
    if (depth > 5 || visited > 30000) return;
    let entries = [];
    try { entries = fs.readdirSync(dir, { withFileTypes: true }); } catch (e) { return; }
    for (const e of entries) {
      visited++;
      const full = path.join(dir, e.name);
      if (e.isDirectory()) { walk(full, depth + 1); continue; }
      const id = want.get(e.name.toLowerCase());
      if (id && !found[id]) found[id] = full;
    }
  }
  walk(folder, 0);
  return found;
}

// ---------- one-click installs (official downloads) ----------
// repo: newest matching file from the project's GitHub releases. page: link found on the official download page.
const INSTALLERS = {
  xenia: { repo: 'xenia-canary/xenia-canary-releases', match: /windows.*\.zip$/i, exclude: /linux|debug/i, portable: true },
  duckstation: { repo: 'stenzek/duckstation', match: /windows.*x64.*\.zip$/i, exclude: /arm|symbols|debug/i, portable: true },
  azahar: { repo: 'azahar-emu/azahar', match: /windows.*\.zip$/i, exclude: /arm|msys|debug|installer/i, userDir: true },
  ds4windows: { repo: 'ds4windowsapp/DS4Windows', tag: 'Official', match: /\.zip$/i, exclude: /x86|arm|win32|source|symbols|debug/i },
  pcsx2: { repo: 'PCSX2/pcsx2', match: /windows-x64-Qt.*\.7z$/i, exclude: /arm|symbols|debug/i, portable: true },
  dolphin: { pages: ['https://dolphin-emu.org/update/latest/beta', 'https://dolphin-emu.org/download/?nocr=true'], link: /https?:\/\/dl\.dolphin-emu\.org\/[^"'\s<>]+x64\.7z/gi, prefer: '/releases/', portable: true },
  ppsspp: { page: 'https://www.ppsspp.org/download', link: /(?:https?:\/\/www\.ppsspp\.org)?\/files\/[^"'\s<>]+ppsspp_win\.zip/gi, base: 'https://www.ppsspp.org' }
};

function sevenZipPath() {
  try {
    let p = require('7zip-bin').path7za;
    if (p.includes('app.asar')) p = p.replace('app.asar', 'app.asar.unpacked');
    return fs.existsSync(p) ? p : null;
  } catch (e) {
    return null;
  }
}

function extractArchive(archive, dest) {
  return new Promise((resolve, reject) => {
    const sz = sevenZipPath();
    let cmd, args;
    if (sz) {
      cmd = sz;
      args = ['x', archive, `-o${dest}`, '-y'];
    } else if (archive.toLowerCase().endsWith('.zip') && process.platform === 'win32') {
      const q = (s) => s.replace(/'/g, "''");
      cmd = 'powershell.exe';
      args = ['-NoProfile', '-Command', `Expand-Archive -LiteralPath '${q(archive)}' -DestinationPath '${q(dest)}' -Force`];
    } else {
      cmd = 'tar';
      args = ['-xf', archive, '-C', dest];
    }
    const p = spawn(cmd, args, { windowsHide: true });
    p.on('error', reject);
    p.on('close', (code) => (code === 0 ? resolve() : reject(new Error('could not unpack the download'))));
  });
}

// Finds the file to download: from GitHub releases, or from the official download page
async function resolveDownload(spec) {
  if (spec.repo) {
    const rels = await (await fetch(`https://api.github.com/repos/${spec.repo}/releases?per_page=6`, {
      headers: { 'User-Agent': 'SynapseGaming', Accept: 'application/vnd.github+json' }
    })).json();
    for (const r of (Array.isArray(rels) ? rels : []).filter((x) => !spec.tag || x.tag_name === spec.tag)) {
      const a = (r.assets || []).find((x) => spec.match.test(x.name) && !(spec.exclude && spec.exclude.test(x.name)));
      if (a) return { url: a.browser_download_url, name: a.name, size: a.size };
    }
    return null;
  }
  // Try each official source in turn, using Chromium's network stack (what a browser would send)
  const problems = [];
  for (const page of spec.pages || [spec.page]) {
    try {
      const res = await net.fetch(page);
      if (!res.ok) { problems.push(new URL(page).host + ' answered ' + res.status); continue; }
      const text = (await res.text()).replace(/\\\//g, '/');
      const links = [...text.matchAll(spec.link)].map((m) => m[0]);
      if (!links.length) { problems.push('no Windows download on ' + new URL(page).host); continue; }
      let url = (spec.prefer && links.find((l) => l.includes(spec.prefer))) || links[0];
      if (url.startsWith('/')) url = (spec.base || '') + url;
      return { url, name: decodeURIComponent(url.split('/').pop()), size: 0 };
    } catch (e) {
      problems.push(e && e.message ? e.message : String(e));
    }
  }
  throw new Error(problems.join('; ') + '. Use Get instead');
}

async function installEmulator(sender, id) {
  const spec = INSTALLERS[id];
  if (!spec) return { ok: false, error: 'No automatic download for this one. Use Get, then Browse.' };
  try {
    const asset = await resolveDownload(spec);
    if (!asset) return { ok: false, error: 'Could not find the download. Use Get instead.' };

    const dir = path.join(app.getPath('userData'), 'emulators', id);
    fs.rmSync(dir, { recursive: true, force: true });
    fs.mkdirSync(dir, { recursive: true });
    const archive = path.join(dir, asset.name);
    const res = await net.fetch(asset.url);
    if (!res.ok) throw new Error('download failed (' + res.status + ')');
    const total = Number(res.headers.get('content-length')) || asset.size || 1;
    let done = 0;
    const counter = new Transform({
      transform(chunk, enc, cb) {
        done += chunk.length;
        sender.send('install:progress', { id, stage: 'download', fraction: Math.min(done / total, 1) });
        cb(null, chunk);
      }
    });
    await pipeline(Readable.fromWeb(res.body), counter, fs.createWriteStream(archive));

    sender.send('install:progress', { id, stage: 'unpack', fraction: 1 });
    await extractArchive(archive, dir);
    try { fs.unlinkSync(archive); } catch (e) { /* ignore */ }
    const found = detectEmulators(dir);
    if (!found[id]) return { ok: false, error: 'Unpacked, but could not find the program. Use Browse.' };
    const exeDir = path.dirname(found[id]);
    // Keep each emulator's settings and saves inside its own folder
    try {
      if (spec.portable) fs.writeFileSync(path.join(exeDir, 'portable.txt'), '');
      if (spec.userDir) fs.mkdirSync(path.join(exeDir, 'user'), { recursive: true });
    } catch (e) { /* ignore */ }
    const s = loadSettings();
    saveSettings({ ...s, emulators: { ...s.emulators, [id]: found[id] } });
    return { ok: true, path: found[id] };
  } catch (e) {
    return { ok: false, error: 'Install failed: ' + (e && e.message ? e.message : e) };
  }
}

// ---------- Xenia Canary graphics settings (FSR, resolution scale, vsync) ----------
const XENIA_KEYS = ['draw_resolution_scale_x', 'draw_resolution_scale_y', 'postprocess_scaling_and_sharpening', 'postprocess_antialiasing', 'vsync'];

function xeniaConfigFile(s) {
  const cands = [];
  const exe = s.emulators.xenia;
  if (exe) {
    const d = path.dirname(exe);
    cands.push(path.join(d, 'xenia-canary.config.toml'), path.join(d, 'xenia.config.toml'));
  }
  try {
    const docs = app.getPath('documents');
    cands.push(path.join(docs, 'Xenia', 'xenia-canary.config.toml'), path.join(docs, 'Xenia', 'xenia.config.toml'));
  } catch (e) { /* no documents folder */ }
  return cands.find((f) => fs.existsSync(f)) || null;
}

function readToml(file, keys) {
  const txt = fs.readFileSync(file, 'utf8');
  const out = {};
  for (const k of keys) {
    const m = txt.match(new RegExp('^\\s*' + k + '\\s*=\\s*([^#\\r\\n]*)', 'm'));
    if (m) out[k] = m[1].trim().replace(/^"|"$/g, '');
  }
  return out;
}

// Changes existing "key = value" lines only, so comments and everything else stay as they are
function writeToml(file, values) {
  let txt = fs.readFileSync(file, 'utf8');
  const missing = [];
  for (const [k, v] of Object.entries(values)) {
    const re = new RegExp('^(\\s*' + k + '\\s*=\\s*)[^#\\r\\n]*', 'm');
    const val = typeof v === 'string' ? `"${v}"` : String(v);
    if (re.test(txt)) txt = txt.replace(re, (m, pre) => pre + val + ' ');
    else missing.push(k);
  }
  fs.writeFileSync(file, txt);
  return missing;
}

function psRemoteCandidates() {
  const pf86 = process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)';
  const pf = process.env.ProgramFiles || 'C:\\Program Files';
  return [
    path.join(pf86, 'Sony', 'PS Remote Play', 'RemotePlay.exe'),
    path.join(pf86, 'PS Remote Play', 'RemotePlay.exe'),
    path.join(pf, 'PS Remote Play', 'RemotePlay.exe')
  ];
}

function steamRoots(s) {
  const pf86 = process.env['ProgramFiles(x86)'] || 'C:\\Program Files (x86)';
  const pf = process.env.ProgramFiles || 'C:\\Program Files';
  return [s.steamPath, path.join(pf86, 'Steam'), path.join(pf, 'Steam')].filter((p) => p && fs.existsSync(p));
}

function steamGames(s) {
  const libs = new Set();
  for (const root of steamRoots(s)) {
    libs.add(root);
    try {
      const vdf = fs.readFileSync(path.join(root, 'steamapps', 'libraryfolders.vdf'), 'utf8');
      for (const m of vdf.matchAll(/"path"\s+"([^"]+)"/g)) libs.add(m[1].replace(/\\\\/g, '\\'));
    } catch (e) { /* no extra libraries */ }
  }
  const games = [];
  const seen = new Set();
  for (const lib of libs) {
    const dir = path.join(lib, 'steamapps');
    let files = [];
    try { files = fs.readdirSync(dir); } catch (e) { continue; }
    for (const f of files) {
      if (!/^appmanifest_\d+\.acf$/.test(f)) continue;
      try {
        const txt = fs.readFileSync(path.join(dir, f), 'utf8');
        const id = (txt.match(/"appid"\s+"(\d+)"/) || [])[1];
        const name = (txt.match(/"name"\s+"([^"]+)"/) || [])[1];
        if (!id || !name || seen.has(id) || id === '228980' || /Steamworks Common|Proton|Steam Linux Runtime/i.test(name)) continue;
        seen.add(id);
        games.push({ appid: id, name });
      } catch (e) { /* skip */ }
    }
  }
  games.sort((a, b) => a.name.toLowerCase().localeCompare(b.name.toLowerCase()));
  return games;
}

// ---------- windows ----------
const EDGE_UA = 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/130.0.0.0 Safari/537.36 Edg/130.0.0.0';

function openCloud(url) {
  const w = new BrowserWindow({
    width: 1280, height: 800, backgroundColor: '#000000', autoHideMenuBar: true,
    title: 'Synapse Gaming Cloud', webPreferences: { partition: 'persist:synapse-cloud' }
  });
  w.webContents.setUserAgent(EDGE_UA);
  w.webContents.session.setPermissionRequestHandler((wc, permission, cb) =>
    cb(['media', 'fullscreen', 'pointerLock', 'clipboard-sanitized-write'].includes(permission)));
  w.loadURL(url);
}

// Opens the built-in retro player (EmulatorJS) in its own window
function openPlayer(c, gamePath, title) {
  const token = String(++romCounter);
  romTokens.set(token, gamePath);
  const theme = DATA.THEMES.find((t) => t.id === loadSettings().theme) || DATA.THEMES[0];
  const w = new BrowserWindow({
    width: 1100, height: 760, backgroundColor: '#000000', autoHideMenuBar: true, title,
    icon: path.join(__dirname, 'src', 'icon.png'),
    webPreferences: { contextIsolation: true, nodeIntegration: false, sandbox: true }
  });
  w.loadFile(path.join(__dirname, 'src', 'player.html'), {
    query: {
      core: c.ejs,
      url: `synapse-rom://rom/${token}/${encodeURIComponent(path.basename(gamePath))}`,
      title,
      color: theme.accent
    }
  });
  w.on('closed', () => romTokens.delete(token));
}

function createWindow() {
  win = new BrowserWindow({
    width: 1240, height: 780, minWidth: 900, minHeight: 600, backgroundColor: '#0A0A0F',
    title: 'Synapse Gaming', autoHideMenuBar: true,
    icon: path.join(__dirname, 'src', 'icon.png'),
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false }
  });
  win.loadFile(path.join(__dirname, 'src', 'index.html'));
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https:/.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });
}

// ---------- IPC ----------
ipcMain.handle('settings:get', () => loadSettings());
ipcMain.handle('settings:set', (_e, patch) => {
  const s = loadSettings();
  const next = { ...s, ...patch, emulators: { ...s.emulators, ...(patch.emulators || {}) } };
  for (const k of Object.keys(next.emulators)) if (!next.emulators[k]) delete next.emulators[k];
  saveSettings(next);
  return next;
});
ipcMain.handle('dialog:folder', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openDirectory', 'createDirectory'] });
  return r.canceled ? null : r.filePaths[0];
});
ipcMain.handle('dialog:files', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile', 'multiSelections'] });
  return r.canceled ? [] : r.filePaths;
});
ipcMain.handle('dialog:exe', async () => {
  const r = await dialog.showOpenDialog(win, { properties: ['openFile'], filters: [{ name: 'Programs', extensions: ['exe'] }] });
  return r.canceled ? null : r.filePaths[0];
});
ipcMain.handle('lib:ensure', (_e, root) => ensureFolders(root));
ipcMain.handle('lib:scan', (_e, root) => (root ? scanLibrary(root) : []));
ipcMain.handle('lib:import', async (e, { root, consoleId, files }) => {
  const c = DATA.CONSOLES.find((x) => x.id === consoleId);
  const dir = path.join(root, c.folder);
  fs.mkdirSync(dir, { recursive: true });
  let copied = 0, skipped = 0, failed = 0;
  for (let i = 0; i < files.length; i++) {
    const src = files[i];
    const name = path.basename(src);
    const dest = path.join(dir, name);
    if (fs.existsSync(dest)) { skipped++; continue; }
    let total = 1;
    try { total = Math.max(fs.statSync(src).size, 1); } catch (err) { /* ignore */ }
    let done = 0, last = -1;
    try {
      await copyWithProgress(src, dest, (n) => {
        done += n;
        const pct = Math.floor((done * 100) / total);
        if (pct !== last) {
          last = pct;
          e.sender.send('import:progress', { name, index: i, total: files.length, fraction: done / total });
        }
      });
      // A GOD game is a header file plus a "<name>.data" folder. Bring the folder along.
      const dataDir = src + '.data';
      if (fs.existsSync(dataDir) && fs.statSync(dataDir).isDirectory()) fs.cpSync(dataDir, dest + '.data', { recursive: true });
      copied++;
    } catch (err) {
      failed++;
      try { fs.unlinkSync(dest); } catch (e2) { /* ignore */ }
    }
  }
  return { copied, skipped, failed };
});
// Starts DS4Windows (minimised) before a game if it is installed and not already running
function ensureControllerTool() {
  const s = loadSettings();
  const exe = s.emulators.ds4windows;
  if (s.autoController === false || !exe || !fs.existsSync(exe)) return;
  const t = spawn('tasklist', ['/FI', 'IMAGENAME eq DS4Windows.exe', '/NH'], { windowsHide: true });
  let out = '';
  t.stdout.on('data', (d) => { out += d; });
  t.on('error', () => {});
  t.on('close', () => {
    if (/DS4Windows\.exe/i.test(out)) return;
    try {
      const c = spawn(exe, ['-m'], { detached: true, stdio: 'ignore', cwd: path.dirname(exe) });
      c.on('error', () => {});
      c.unref();
    } catch (e) { /* ignore */ }
  });
}
// Speed mode edits Xenia's own config file (only keys that already exist in it), after backing the file up.
// Nothing is passed on the command line, so Xenia always starts the same way.
const XENIA_SPEED_VALUES = { d3d12_readback_resolve: false, render_target_path_d3d12: 'rtv', clear_memory_page_state: false };
ipcMain.handle('xenia:optimize', async () => {
  const s = loadSettings();
  const exe = s.emulators.xenia;
  const out = { ok: true, config: false, gpu: false };
  const file = xeniaConfigFile(s);
  if (file) {
    try {
      if (!fs.existsSync(file + '.synapse-backup')) fs.copyFileSync(file, file + '.synapse-backup');
      writeToml(file, { draw_resolution_scale_x: 1, draw_resolution_scale_y: 1, postprocess_scaling_and_sharpening: '', postprocess_antialiasing: '', vsync: true, ...XENIA_SPEED_VALUES });
      out.config = true;
    } catch (e) { /* ignore */ }
  }
  // Windows "Graphics settings > High performance" for Xenia, so a laptop never runs it on the weak integrated GPU
  if (exe) {
    out.gpu = await new Promise((resolve) => {
      try {
        const p = spawn('reg', ['add', 'HKCU\\Software\\Microsoft\\DirectX\\UserGpuPreferences', '/v', exe, '/t', 'REG_SZ', '/d', 'GpuPreference=2;', '/f'], { windowsHide: true, stdio: 'ignore' });
        p.on('error', () => resolve(false));
        p.on('close', (code) => resolve(code === 0));
      } catch (e) { resolve(false); }
    });
  }
  saveSettings({ ...s, xeniaSpeed: true });
  return out;
});

// ---------- Xenia inside the Synapse window (Windows only) ----------
// Xenia still runs as its own program. Its window is re-parented into the Synapse window and sized to fit
// the play area. If anything here fails, Xenia simply stays in its own window.
let W32;
function win32() {
  if (W32 !== undefined) return W32 || null;
  try {
    if (process.platform !== 'win32') throw new Error('not windows');
    const koffi = require('koffi');
    const u = koffi.load('user32.dll');
    koffi.struct('RECT', { left: 'int32', top: 'int32', right: 'int32', bottom: 'int32' });
    koffi.proto('bool __stdcall EnumWindowsProc(intptr hwnd, intptr lp)');
    W32 = {
      EnumWindows: u.func('bool __stdcall EnumWindows(EnumWindowsProc *cb, intptr lp)'),
      GetWindowThreadProcessId: u.func('uint32 __stdcall GetWindowThreadProcessId(intptr hwnd, _Out_ uint32 *pid)'),
      IsWindowVisible: u.func('bool __stdcall IsWindowVisible(intptr hwnd)'),
      GetWindowRect: u.func('bool __stdcall GetWindowRect(intptr hwnd, _Out_ RECT *rect)'),
      GetWindowLongPtrW: u.func('intptr __stdcall GetWindowLongPtrW(intptr hwnd, int idx)'),
      SetWindowLongPtrW: u.func('intptr __stdcall SetWindowLongPtrW(intptr hwnd, int idx, intptr val)'),
      SetParent: u.func('intptr __stdcall SetParent(intptr child, intptr parent)'),
      SetWindowPos: u.func('bool __stdcall SetWindowPos(intptr hwnd, intptr after, int x, int y, int cx, int cy, uint32 flags)')
    };
  } catch (e) {
    W32 = false;
  }
  return W32 || null;
}
const embed = { active: false, child: null, hwnd: 0, saved: 0, rect: null, timer: null };
function sendEmbed(state) { if (win && !win.isDestroyed()) win.webContents.send('embed:state', state); }
function embedApply() {
  const w = win32();
  if (!w || !embed.hwnd || !embed.rect) return;
  const r = embed.rect;
  w.SetWindowPos(embed.hwnd, 0, r.x, r.y, r.w, r.h, 0x10 | 0x20 | 0x40); // keep inactive, redraw frame, show
}
function embedFindWindow(pid) {
  const w = win32();
  let best = 0, bestArea = 0;
  w.EnumWindows((hwnd) => {
    const p = [0];
    w.GetWindowThreadProcessId(hwnd, p);
    if (p[0] === pid && w.IsWindowVisible(hwnd)) {
      const r = {};
      if (w.GetWindowRect(hwnd, r)) {
        const cw = r.right - r.left, ch = r.bottom - r.top, area = cw * ch;
        if (cw >= 200 && ch >= 120 && area > bestArea) { best = Number(hwnd); bestArea = area; }
      }
    }
    return true;
  }, 0);
  return best;
}
function embedCleanup() {
  if (embed.timer) clearInterval(embed.timer);
  embed.timer = null; embed.active = false; embed.child = null; embed.hwnd = 0;
}
function embedStart(child) {
  const w = win32();
  if (!w || !child.pid || !win || win.isDestroyed()) return false;
  embed.active = true; embed.child = child; embed.hwnd = 0; embed.rect = null;
  const t0 = Date.now();
  child.on('exit', () => { const was = embed.active; embedCleanup(); if (was) sendEmbed('closed'); });
  embed.timer = setInterval(() => {
    try {
      if (!embed.active) return;
      if (!embed.hwnd) {
        const h = embedFindWindow(child.pid);
        if (h) {
          const style = Number(w.GetWindowLongPtrW(h, -16)) >>> 0;
          embed.saved = style;
          // no title bar or border, and make it a child window
          const next = (((style & ~(0x00C00000 | 0x00040000 | 0x00080000 | 0x00020000 | 0x00010000 | 0x80000000)) | 0x40000000 | 0x10000000 | 0x04000000 | 0x02000000) >>> 0);
          w.SetWindowLongPtrW(h, -16, next);
          w.SetParent(h, Number(win.getNativeWindowHandle().readBigUInt64LE(0)));
          embed.hwnd = h;
          embedApply();
          sendEmbed('ready');
        } else if (Date.now() - t0 > 60000) {
          embedCleanup();
          sendEmbed('failed');
        }
      } else {
        embedApply(); // keep it fitted even if Xenia resizes itself
      }
    } catch (e) {
      embedCleanup();
      sendEmbed('failed');
    }
  }, 400);
  return true;
}
ipcMain.handle('embed:bounds', (_e, b) => {
  const d = b.dpr || 1;
  embed.rect = { x: Math.round(b.x * d), y: Math.round(b.y * d), w: Math.max(Math.round(b.w * d), 1), h: Math.max(Math.round(b.h * d), 1) };
  try { embedApply(); } catch (e) { /* ignore */ }
  return true;
});
ipcMain.handle('embed:stop', () => { try { if (embed.child) embed.child.kill(); } catch (e) { /* ignore */ } return true; });
ipcMain.handle('embed:popout', () => {
  const w = win32();
  try {
    if (w && embed.hwnd) {
      const h = embed.hwnd;
      w.SetParent(h, 0);
      w.SetWindowLongPtrW(h, -16, (embed.saved | 0x10000000) >>> 0);
      w.SetWindowPos(h, 0, 120, 120, 1280, 720, 0x20 | 0x40);
    }
  } catch (e) { /* ignore */ }
  embedCleanup();
  return true;
});

// Puts Xenia's config back exactly as it was before Optimize
ipcMain.handle('xenia:restore', () => {
  const s = loadSettings();
  const file = xeniaConfigFile(s);
  let restored = false;
  try {
    if (file && fs.existsSync(file + '.synapse-backup')) {
      fs.copyFileSync(file + '.synapse-backup', file);
      fs.unlinkSync(file + '.synapse-backup');
      restored = true;
    }
  } catch (e) { /* ignore */ }
  saveSettings({ ...s, xeniaSpeed: false });
  return { ok: true, restored };
});
ipcMain.handle('game:launch', (_e, { consoleId, gamePath, title }) => {
  ensureControllerTool();
  const c = DATA.CONSOLES.find((x) => x.id === consoleId);
  if (!c) return { ok: false, error: 'unknown' };
  if (c.ejs && loadSettings().builtin !== false) {
    openPlayer(c, gamePath, title || path.basename(gamePath));
    return { ok: true, builtin: true };
  }
  if (!c.emu) {
    return shell.openPath(gamePath).then((err) => (err ? { ok: false, error: err } : { ok: true }));
  }
  const s = loadSettings();
  const emu = DATA.EMULATORS[c.emu];
  const exe = s.emulators[c.emu];
  if (!exe || !fs.existsSync(exe)) return { ok: false, error: 'needs-emulator', emu: c.emu };
  let args = emu.args.map((a) => a.replace('{game}', gamePath));
  if (c.emu === 'retroarch') {
    const core = path.join(path.dirname(exe), 'cores', `${c.core}_libretro.dll`);
    if (!fs.existsSync(core)) return { ok: false, error: 'needs-core', core: c.core };
    args = ['-L', core, gamePath, '-f'];
  }
  const fast = c.emu === 'xenia' && s.xeniaSpeed === true;
  try {
    const child = spawn(exe, args, { detached: true, stdio: 'ignore', cwd: path.dirname(exe) });
    child.on('error', () => {});
    child.unref();
    const inside = c.emu === 'xenia' && s.embedGames !== false && !embed.active && embedStart(child);
    if (fast && child.pid) { try { os.setPriority(child.pid, os.constants.priority.PRIORITY_HIGH); } catch (e) { /* ignore */ } }
    return { ok: true, embed: !!inside };
  } catch (err) {
    return { ok: false, error: String(err) };
  }
});
ipcMain.handle('app:open', (_e, id) => {
  const s = loadSettings();
  let exe = s.emulators[id];
  if (!exe && id === 'psremote') exe = psRemoteCandidates().find((p) => fs.existsSync(p));
  if (exe && fs.existsSync(exe)) {
    const child = spawn(exe, [], { detached: true, stdio: 'ignore', cwd: path.dirname(exe) });
    child.on('error', () => {});
    child.unref();
    return { ok: true };
  }
  return { ok: false, url: DATA.EMULATORS[id] && DATA.EMULATORS[id].url };
});
ipcMain.handle('steam:games', () => steamGames(loadSettings()));
ipcMain.handle('steam:launch', (_e, appid) => shell.openExternal('steam://rungameid/' + String(appid).replace(/\D/g, '')));
ipcMain.handle('steam:open', () => shell.openExternal('steam://open/main'));
ipcMain.handle('gpu:info', async () => {
  try {
    const info = await app.getGPUInfo('complete');
    const devs = info.gpuDevice || [];
    const dev = devs.find((d) => d.active) || devs[0] || {};
    const vendor = dev.vendorId === 0x10de ? 'nvidia' : dev.vendorId === 0x1002 ? 'amd' : dev.vendorId === 0x8086 ? 'intel' : 'unknown';
    const aux = info.auxAttributes || {};
    let name = String(aux.glRenderer || aux.gl_renderer || '');
    const m = name.match(/NVIDIA GeForce [^,)]+|AMD Radeon[^,)]+|Intel[^,)]+/i);
    if (m) name = m[0].trim();
    const rtx = (name.match(/RTX\s*(\d{2})\d{2}/i) || [])[1];
    return { vendor, name, rtx: rtx ? Number(rtx) : null };
  } catch (e) {
    return { vendor: 'unknown', name: '', rtx: null };
  }
});
ipcMain.handle('xenia:get', () => {
  const file = xeniaConfigFile(loadSettings());
  return file ? { file, values: readToml(file, XENIA_KEYS) } : { file: null, values: {} };
});
ipcMain.handle('xenia:set', (_e, values) => {
  const file = xeniaConfigFile(loadSettings());
  if (!file) return { ok: false };
  try {
    const clean = {};
    for (const k of XENIA_KEYS) if (k in values) clean[k] = values[k];
    return { ok: true, file, missing: writeToml(file, clean) };
  } catch (e) {
    return { ok: false };
  }
});
ipcMain.handle('emu:install', (e, id) => installEmulator(e.sender, id));
ipcMain.handle('emu:detect', (_e, folder) => detectEmulators(folder));
ipcMain.handle('cover:get', (_e, { consoleId, title, gamePath }) => getCover(consoleId, title, gamePath));
ipcMain.handle('web:external', (_e, url) => (/^https:\/\//.test(url) ? shell.openExternal(url) : null));
ipcMain.handle('web:cloud', (_e, url) => { if (/^https:\/\/www\.xbox\.com\//.test(url)) openCloud(url); });
ipcMain.handle('shell:path', (_e, p) => shell.openPath(p));

// ---------- start ----------

// ---------- self-update from GitHub releases ----------
// The Windows workflow publishes each build as a release tagged win-v<version> with SynapseGaming-Windows.exe attached.
// The app checks that list, downloads the newer exe, then a tiny script swaps it in over the running one and restarts it.
const UPDATE_REPO = 'gurnoorg974-ops/Synapse-Gaming';
const UPDATE_TAG = /^win-v(\d+\.\d+\.\d+)$/;
const portableExe = () => process.env.PORTABLE_EXECUTABLE_FILE || null;
let latestRelease = null;
let downloadedUpdate = null;

function cmpVer(a, b) {
  const x = String(a).split('.').map(Number), y = String(b).split('.').map(Number);
  for (let i = 0; i < 3; i++) if ((x[i] || 0) !== (y[i] || 0)) return (x[i] || 0) > (y[i] || 0) ? 1 : -1;
  return 0;
}
function pickRelease(list) {
  let best = null;
  for (const r of Array.isArray(list) ? list : []) {
    const m = UPDATE_TAG.exec(r.tag_name || '');
    if (!m || r.draft || r.prerelease) continue;
    const a = (r.assets || []).find((x) => /\.exe$/i.test(x.name));
    if (!a) continue;
    if (!best || cmpVer(m[1], best.version) > 0) best = { version: m[1], url: a.browser_download_url, size: a.size, digest: a.digest || '', notes: r.body || '' };
  }
  return best;
}
async function checkForUpdate() {
  const current = app.getVersion();
  const canUpdate = !!portableExe();
  try {
    const res = await net.fetch(`https://api.github.com/repos/${UPDATE_REPO}/releases?per_page=30`, {
      headers: { 'User-Agent': 'SynapseGaming', Accept: 'application/vnd.github+json' }
    });
    if (!res.ok) return { ok: false, current, canUpdate, error: 'GitHub answered ' + res.status };
    latestRelease = pickRelease(await res.json());
    if (!latestRelease) return { ok: true, current, canUpdate, available: false };
    const available = cmpVer(latestRelease.version, current) > 0;
    return { ok: true, current, canUpdate, available, latest: latestRelease.version, notes: latestRelease.notes };
  } catch (e) {
    return { ok: false, current, canUpdate, error: e && e.message ? e.message : String(e) };
  }
}
async function downloadUpdate(sender) {
  const exe = portableExe();
  if (!exe) return { ok: false, error: 'Updates only work in the built exe.' };
  if (!latestRelease) return { ok: false, error: 'Check for updates first.' };
  if (downloadedUpdate && fs.existsSync(downloadedUpdate)) return { ok: true };
  const rel = latestRelease;
  // Next to the exe is best (same drive, instant swap). Fall back to the temp folder if that folder is read-only.
  let target = path.join(path.dirname(exe), 'SynapseGaming-Windows.update.exe');
  try { fs.writeFileSync(target, ''); } catch (e) { target = path.join(app.getPath('temp'), 'SynapseGaming-Windows.update.exe'); }
  try {
    const res = await net.fetch(rel.url);
    if (!res.ok) throw new Error('download failed (' + res.status + ')');
    const total = Number(res.headers.get('content-length')) || rel.size || 1;
    let done = 0;
    const hash = crypto.createHash('sha256');
    const counter = new Transform({
      transform(chunk, enc, cb) {
        done += chunk.length;
        hash.update(chunk);
        sender.send('update:progress', { fraction: Math.min(done / total, 1) });
        cb(null, chunk);
      }
    });
    await pipeline(Readable.fromWeb(res.body), counter, fs.createWriteStream(target));
    const head = Buffer.alloc(2);
    const fd = fs.openSync(target, 'r'); fs.readSync(fd, head, 0, 2, 0); fs.closeSync(fd);
    if (head.toString('latin1') !== 'MZ') throw new Error('the download is not a program');
    if (rel.size && fs.statSync(target).size !== rel.size) throw new Error('the download is incomplete');
    const want = /^sha256:([0-9a-f]{64})$/i.exec(rel.digest);
    if (want && hash.digest('hex') !== want[1].toLowerCase()) throw new Error('the download failed its safety check');
    downloadedUpdate = target;
    return { ok: true };
  } catch (e) {
    try { fs.unlinkSync(target); } catch (e2) { /* ignore */ }
    return { ok: false, error: 'Update failed: ' + (e && e.message ? e.message : e) };
  }
}
function applyUpdate() {
  const exe = portableExe();
  if (!exe || !downloadedUpdate || !fs.existsSync(downloadedUpdate)) return { ok: false, error: 'No update is ready.' };
  const esc = (p) => p.replace(/%/g, '%%');
  // Waits for this app to close (the exe is locked while it runs), swaps the new exe in, starts it, then deletes itself.
  // "ping" is the sleep because "timeout" refuses to run without a console.
  const script = [
    '@echo off',
    'set "PORTABLE_EXECUTABLE_FILE="',
    'set "PORTABLE_EXECUTABLE_DIR="',
    'set "PORTABLE_EXECUTABLE_APP_FILENAME="',
    `set "OLD=${esc(exe)}"`,
    `set "NEW=${esc(downloadedUpdate)}"`,
    'set /a tries=0',
    ':retry',
    'move /y "%NEW%" "%OLD%" >nul 2>&1',
    'if not errorlevel 1 goto done',
    'set /a tries+=1',
    'if %tries% geq 120 goto fail',
    'ping -n 2 127.0.0.1 >nul',
    'goto retry',
    ':done',
    'start "" "%OLD%"',
    '(goto) 2>nul & del "%~f0"',
    ':fail',
    'start "" "%OLD%"',
    ''
  ].join('\r\n');
  try {
    const bat = path.join(app.getPath('temp'), 'synapse-update.bat');
    fs.writeFileSync(bat, script);
    const child = spawn('cmd.exe', ['/c', bat], { detached: true, stdio: 'ignore', windowsHide: true });
    child.on('error', () => {});
    child.unref();
    setTimeout(() => app.quit(), 300);
    return { ok: true };
  } catch (e) {
    return { ok: false, error: 'Could not restart: ' + (e && e.message ? e.message : e) };
  }
}
ipcMain.handle('update:check', () => checkForUpdate());
ipcMain.handle('update:download', (e) => downloadUpdate(e.sender));
ipcMain.handle('update:apply', () => applyUpdate());

app.whenReady().then(() => {
  protocol.handle('synapse-rom', async (req) => {
    const token = new URL(req.url).pathname.split('/')[1];
    const file = romTokens.get(token);
    if (!file) return new Response('Not found', { status: 404 });
    const r = await net.fetch(pathToFileURL(file).href);
    const headers = new Headers(r.headers);
    headers.set('Access-Control-Allow-Origin', '*');
    return new Response(r.body, { status: r.status, headers });
  });
  Menu.setApplicationMenu(null);
  createWindow();

  // Test hook: SYNAPSE_SHOT=<folder> saves screenshots of the splash and each tab, then quits.
  if (process.env.SYNAPSE_SHOT) {
    const out = process.env.SYNAPSE_SHOT;
    fs.mkdirSync(out, { recursive: true });
    const shot = async (name) => {
      const img = await win.webContents.capturePage();
      fs.writeFileSync(path.join(out, name + '.png'), img.toPNG());
    };
    win.webContents.once('did-finish-load', async () => {
      const wait = (ms) => new Promise((r) => setTimeout(r, ms));
      await wait(1000); await shot('splash-1');
      await wait(1100); await shot('splash-2');
      await wait(1000); await shot('splash-3');
      await wait(2200);
      for (const tab of ['library', 'consoles', 'cloud', 'emulators', 'settings']) {
        await win.webContents.executeJavaScript(`window.__go && window.__go('${tab}')`);
        await wait(900);
        await shot(tab);
      }
      app.quit();
    });
  }
});
app.on('window-all-closed', () => app.quit());
