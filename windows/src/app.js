(() => {
  const { CONSOLES, EMULATORS, THEMES, ICONS, MOTTO } = window.DATA;
  const api = window.api;
  const state = { settings: { theme: 'cyber', root: null, emulators: {} }, games: [], tab: 'library', filter: null, query: '' };
  const consoleById = (id) => CONSOLES.find((c) => c.id === id);

  // ---------- tiny DOM helper ----------
  function h(tag, attrs, ...kids) {
    const el = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs || {})) {
      if (k === 'class') el.className = v;
      else if (k === 'style') el.style.cssText = v;
      else if (k.startsWith('on')) el.addEventListener(k.slice(2), v);
      else if (v !== false && v != null) el.setAttribute(k, v === true ? '' : v);
    }
    for (const kid of kids.flat()) {
      if (kid == null || kid === false) continue;
      el.append(kid.nodeType ? kid : document.createTextNode(String(kid)));
    }
    return el;
  }
  const NS = 'http://www.w3.org/2000/svg';
  function svg(tag, attrs) {
    const el = document.createElementNS(NS, tag);
    for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v);
    return el;
  }
  function consoleIcon(id, color, size) {
    const s = svg('svg', { viewBox: '0 0 100 100', width: size, height: size });
    const stroke = { stroke: color, 'stroke-width': 7.5, 'stroke-linecap': 'round', 'stroke-linejoin': 'round', fill: 'none' };
    for (const op of ICONS[id] || []) {
      const [t, a, b, c, d, e] = op;
      if (t === 'box') s.append(svg('rect', { x: a * 100, y: b * 100, width: c * 100, height: d * 100, rx: e * 100, ...stroke }));
      else if (t === 'ring') s.append(svg('circle', { cx: a * 100, cy: b * 100, r: c * 100, ...stroke }));
      else if (t === 'dot') s.append(svg('circle', { cx: a * 100, cy: b * 100, r: c * 100, fill: color }));
      else if (t === 'ln') s.append(svg('line', { x1: a * 100, y1: b * 100, x2: c * 100, y2: d * 100, ...stroke }));
      else if (t === 'tri') s.append(svg('polygon', { points: `${a * 100},${(b - c) * 100} ${(a + c) * 100},${(b + c * 0.8) * 100} ${(a - c) * 100},${(b + c * 0.8) * 100}`, ...stroke }));
    }
    return s;
  }
  function navIcon(d) {
    const s = svg('svg', { viewBox: '0 0 24 24', fill: 'none', stroke: 'currentColor', 'stroke-width': 2, 'stroke-linecap': 'round', 'stroke-linejoin': 'round' });
    s.append(svg('path', { d }));
    return s;
  }
  const S_PTS = '33,29 68,29 75,36 75,39 43,39 43,49 75,49 75,79 40,79 33,72 33,69 65,69 65,59 33,59';
  function sMark(size) {
    const s = svg('svg', { viewBox: '24 20 60 68', width: size, height: size });
    const mk = (fill, tx, ty) => svg('polygon', { points: S_PTS, fill, transform: `translate(${tx} ${ty})` });
    s.append(mk('var(--accent2)', 3.5, -1.5), mk('var(--accent)', -3.5, 1.5), mk('#fff', 0, 0));
    return s;
  }

  // ---------- theme ----------
  function applyTheme(id) {
    const t = THEMES.find((x) => x.id === id) || THEMES[0];
    const r = document.documentElement.style;
    r.setProperty('--primary', t.primary); r.setProperty('--light', t.light); r.setProperty('--dark', t.dark);
    r.setProperty('--accent', t.accent); r.setProperty('--accent2', t.accent2); r.setProperty('--bg', t.bg);
    return t;
  }

  // ---------- toast + modal ----------
  let toastTimer = null;
  function toast(msg) {
    const el = document.getElementById('toast');
    el.textContent = msg;
    el.classList.add('show');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => el.classList.remove('show'), 3600);
  }
  let modalParts = null;
  function showProgress(title) {
    const modal = document.getElementById('modal');
    const text = h('p', { class: 'muted' }, 'Starting...');
    const fill = h('i');
    modal.replaceChildren(h('div', { class: 'box' }, h('h2', {}, title), text, h('div', { class: 'bar' }, fill)));
    modal.classList.remove('hidden');
    modalParts = { text, fill };
  }
  function hideProgress() { document.getElementById('modal').classList.add('hidden'); modalParts = null; }
  api.onImportProgress((p) => {
    if (!modalParts) return;
    modalParts.text.textContent = `${p.index + 1} of ${p.total}: ${p.name}`;
    modalParts.fill.style.width = `${Math.round(p.fraction * 100)}%`;
  });

  // ---------- data actions ----------
  async function save(patch) { state.settings = await api.setSettings(patch); }
  async function rescan() { state.games = state.settings.root ? await api.scan(state.settings.root) : []; render(); }

  async function pickRoot() {
    const folder = await api.pickFolder();
    if (!folder) return;
    await save({ root: folder });
    const ok = await api.ensureFolders(folder);
    toast(ok ? 'Console folders are ready. Use + Add games on a console.' : 'Could not create folders there. Pick a different folder.');
    state.games = await api.scan(folder);
    go('consoles');
  }

  async function addGames(consoleId) {
    if (!state.settings.root) { toast('First choose a folder for your games.'); return pickRoot(); }
    const files = await api.pickFiles();
    if (!files.length) return;
    showProgress('Adding games');
    const res = await api.importFiles({ root: state.settings.root, consoleId, files });
    hideProgress();
    let msg = `Added ${res.copied} to ${consoleById(consoleId).label}`;
    if (res.skipped) msg += `, ${res.skipped} already there`;
    if (res.failed) msg += `, ${res.failed} failed`;
    toast(msg);
    await rescan();
  }

  async function playGame(g) {
    if (state.playing) return toast('Close the current game first');
    const r = await api.launch({ consoleId: g.console, gamePath: g.path, title: g.title });
    if (r.ok && r.embed) return openPlayView(g.title);
    if (r.ok) return toast('Starting ' + g.title);
    if (r.error === 'needs-emulator') { toast(`Set up ${EMULATORS[r.emu].name} first (Emulators tab)`); return go('emulators'); }
    if (r.error === 'needs-core') return toast(`RetroArch is missing the ${r.core} core. Install it in RetroArch: Online Updater > Core Downloader.`);
    toast('Could not start the game');
  }


  // ---------- playing inside Synapse ----------
  function openPlayView(title) {
    const status = h('span', { class: 'muted' }, 'Starting Xenia...');
    const host = h('div', { class: 'embedhost' }, h('div', { class: 'muted' }, 'Loading the game...'));
    const bar = h('div', { class: 'playbar' }, h('b', {}, title), status, h('div', { class: 'grow' }),
      h('button', { class: 'btn small', onclick: async () => { await api.embedPopout(); closePlayView(); toast('Xenia moved to its own window'); } }, 'Pop out'),
      h('button', { class: 'btn small', onclick: () => api.embedStop() }, 'Stop game'));
    const view = h('div', { id: 'playview' }, bar, host);
    document.body.append(view);
    const send = () => { const r = host.getBoundingClientRect(); api.embedBounds({ x: r.left, y: r.top, w: r.width, h: r.height, dpr: window.devicePixelRatio || 1 }); };
    const ro = new ResizeObserver(send);
    ro.observe(host);
    window.addEventListener('resize', send);
    state.playing = { view, status, ro, send };
    send();
  }
  function closePlayView() {
    const p = state.playing;
    if (!p) return;
    p.ro.disconnect();
    window.removeEventListener('resize', p.send);
    p.view.remove();
    state.playing = null;
  }
  api.onEmbedState((s) => {
    if (!state.playing) return;
    if (s === 'ready') { state.playing.status.textContent = 'Click the game once to use your keyboard. Controllers work right away.'; state.playing.send(); }
    else if (s === 'failed') { closePlayView(); toast('Xenia opened in its own window'); }
    else if (s === 'closed') closePlayView();
  });

  let installingAll = false;
  async function installAll() {
    if (installingAll) return;
    installingAll = true;
    const ids = Object.entries(EMULATORS).filter(([, e]) => e.install).map(([id]) => id);
    let ok = 0;
    const failed = [];
    for (const id of ids) {
      toast(`Installing ${EMULATORS[id].name}...`);
      const r = await api.installEmulator(id);
      if (r.ok) ok++; else failed.push(EMULATORS[id].name);
    }
    installingAll = false;
    state.settings = await api.getSettings();
    render();
    toast(failed.length ? `Installed ${ok}. Could not install: ${failed.join(', ')}. Use Get for those.` : 'All emulators are ready');
  }

  async function installEmu(id) {
    const r = await api.installEmulator(id);
    state.settings = await api.getSettings();
    toast(r.ok ? `${EMULATORS[id].name} is ready` : r.error);
    render();
  }
  api.onInstallProgress((p) => {
    const el = document.querySelector(`[data-inst="${p.id}"]`);
    if (el) el.textContent = p.stage === 'download' ? `Downloading ${Math.round(p.fraction * 100)}%` : 'Unpacking...';
  });

  // ---------- cover art ----------
  const io = new IntersectionObserver((entries) => {
    for (const en of entries) {
      if (!en.isIntersecting) continue;
      io.unobserve(en.target);
      const el = en.target;
      api.cover({ consoleId: el.dataset.console, title: el.dataset.title, gamePath: el.dataset.path }).then((url) => {
        if (url) el.prepend(h('img', { src: url, alt: '' }));
      });
    }
  }, { rootMargin: '300px' });

  function gameCard(g) {
    const c = consoleById(g.console);
    const cover = h('div', { class: 'cover', style: `background:linear-gradient(135deg, ${c.color}d9, var(--bg))`, 'data-console': c.id, 'data-title': g.title, 'data-path': g.path }, consoleIcon(c.id, '#fff', 64));
    io.observe(cover);
    const play = h('div', { class: 'play' });
    const tri = svg('svg', { viewBox: '0 0 24 24' });
    tri.append(svg('path', { d: 'M7 4l13 8-13 8z' }));
    play.append(tri);
    return h('div', { class: 'game', title: g.path, onclick: () => playGame(g) },
      cover, h('div', { class: 'shade' }),
      h('div', { class: 'info' },
        h('div', { class: 'tag', style: `color:${c.color}` }, consoleIcon(c.id, c.color, 14), c.label),
        h('div', { class: 'name' }, g.title)),
      play);
  }

  // ---------- pages ----------
  function emptyState() {
    return h('div', { class: 'empty' },
      h('h2', {}, 'No games yet'),
      h('p', { class: 'muted' }, 'Choose or create a folder for Synapse. It sets up a folder for every console, then you add games with the + Add buttons.'),
      h('button', { class: 'btn primary', onclick: () => (state.settings.root ? go('consoles') : pickRoot()) }, 'Add games'));
  }

  function libraryPage() {
    const q = state.query.trim().toLowerCase();
    const shown = state.games.filter((g) => (!state.filter || g.console === state.filter) && g.title.toLowerCase().includes(q));
    const present = CONSOLES.filter((c) => state.games.some((g) => g.console === c.id));
    const search = h('input', {
      class: 'search', placeholder: 'Search games', value: state.query,
      oninput: (e) => { state.query = e.target.value; refreshGrid(); }
    });
    const chips = h('div', { class: 'chips' },
      h('button', { class: 'chip' + (state.filter ? '' : ' on'), onclick: () => { state.filter = null; render(); } }, 'All'),
      present.map((c) => h('button', { class: 'chip' + (state.filter === c.id ? ' on' : ''), onclick: () => { state.filter = c.id; render(); } },
        consoleIcon(c.id, c.color, 16), c.label)));
    const gridHost = h('div', { id: 'gridHost' });
    function fill() {
      const list = state.games.filter((g) => (!state.filter || g.console === state.filter) && g.title.toLowerCase().includes(state.query.trim().toLowerCase()));
      gridHost.replaceChildren(!state.games.length ? emptyState()
        : !list.length ? h('div', { class: 'empty' }, h('h2', {}, 'Nothing found'), h('p', { class: 'muted' }, 'Try a different search or filter.'))
        : h('div', { class: 'grid' }, list.map(gameCard)));
    }
    window.refreshGrid = fill;
    fill();
    return h('div', {},
      h('div', { class: 'head' }, h('div', {}, h('h1', {}, 'Library'), h('p', { class: 'muted' }, `${shown.length} games  ·  ${MOTTO}`)), search),
      chips, gridHost);
  }

  function consolesPage() {
    const root = state.settings.root;
    return h('div', {},
      h('div', { class: 'head' }, h('div', {}, h('h1', {}, 'Consoles'), h('p', { class: 'muted' }, 'Tap + Add games to put games in a console\'s folder.')),
        h('div', { class: 'row' },
          root && h('button', { class: 'btn', onclick: () => api.openPath(root) }, 'Open games folder'),
          h('button', { class: 'btn primary', onclick: pickRoot }, root ? 'Change folder' : 'Choose folder'))),
      CONSOLES.map((c) => {
        const count = state.games.filter((g) => g.console === c.id).length;
        let status = 'Opens the game directly';
        let ok = true;
        if (c.ejs && state.settings.builtin !== false) {
          status = 'Plays inside Synapse';
        } else if (c.emu) {
          const set = state.settings.emulators[c.emu];
          const name = EMULATORS[c.emu].name;
          ok = !!set;
          status = set ? `Ready: ${name}` : `Set up ${name} in the Emulators tab`;
        }
        return h('div', { class: 'card row' },
          h('div', { class: 'tile', style: `background:${c.color}2e` }, consoleIcon(c.id, c.color, 28)),
          h('div', { class: 'grow' }, h('h2', {}, c.label), h('div', { class: 'status ' + (ok ? 'muted' : 'ok') }, status)),
          h('div', { class: 'muted' }, `${count} ${count === 1 ? 'game' : 'games'}`),
          h('button', { class: 'btn small primary', onclick: () => addGames(c.id) }, '+ Add games'));
      }));
  }

  function cloudPage() {
    const steamHost = h('div', {});
    api.steamGames().then((list) => {
      steamHost.replaceChildren(list.length
        ? h('div', { class: 'grid steam' }, list.map((g) => {
          const img = h('img', { src: `https://cdn.cloudflare.steamstatic.com/steam/apps/${g.appid}/library_600x900.jpg`, alt: '' });
          img.addEventListener('error', () => img.remove());
          return h('div', { class: 'game', onclick: () => { api.steamLaunch(g.appid); toast('Starting ' + g.name); } },
            h('div', { class: 'cover', style: 'background:linear-gradient(135deg,#66C0F4d9,var(--bg))' }, img),
            h('div', { class: 'shade' }), h('div', { class: 'info' }, h('div', { class: 'name' }, g.name)));
        }))
        : h('p', { class: 'muted' }, 'No installed Steam games found. Install Steam and some games, then come back.'));
    });
    return h('div', {},
      h('div', { class: 'head' }, h('div', {}, h('h1', {}, 'Cloud & PC'), h('p', { class: 'muted' }, 'Stream games, or play your PC library. You need your own accounts.'))),
      h('div', { class: 'card' }, h('h2', {}, 'Xbox Cloud Gaming'),
        h('p', { class: 'muted' }, 'Opens in its own window with your Microsoft account. Needs a Game Pass plan for most games. My Xbox streams from your own console.'),
        h('div', { class: 'row' },
          h('button', { class: 'btn primary', onclick: () => api.openCloud('https://www.xbox.com/play') }, 'Play'),
          h('button', { class: 'btn', onclick: () => api.openCloud('https://www.xbox.com/remoteplay') }, 'My Xbox'))),
      h('div', { class: 'card' }, h('h2', {}, 'PlayStation Remote Play'),
        h('p', { class: 'muted' }, 'Stream games from your own PS5 or PS4. Turn on Remote Play in the console settings first. Opens the official PS Remote Play app.'),
        h('button', { class: 'btn primary', onclick: async () => {
          const r = await api.openApp('psremote');
          if (!r.ok) { toast('PS Remote Play is not installed. Opening the download page.'); api.openExternal(r.url); }
        } }, 'Open PS Remote Play')),
      h('div', { class: 'card' }, h('h2', {}, 'Windows games'),
        h('p', { class: 'muted' }, 'Add .exe games or shortcuts to Synapse and start them with one click.'),
        h('button', { class: 'btn primary', onclick: () => addGames('windows') }, '+ Add Windows games')),
      h('div', { class: 'card' }, h('h2', {}, 'Steam library'),
        h('p', { class: 'muted' }, 'Installed Steam games start through Steam.'),
        h('button', { class: 'btn', onclick: () => api.steamOpen() }, 'Open Steam')),
      steamHost);
  }

  // Xbox 360 graphics: FSR upscaling, resolution scale, anti-aliasing, frame rate unlock
  function xeniaCard() {
    const title = h('h2', {}, 'Xbox 360 graphics (Xenia Canary)');
    const host = h('div', { class: 'card' }, title, h('p', { class: 'muted' }, 'Loading...'));
    api.xeniaGet().then((r) => {
      if (!r.file) {
        host.replaceChildren(title, h('p', { class: 'muted' }, 'Start Xenia Canary once so it creates its settings file, then come back here. Use Install or Browse above first if you have not set it up.'));
        return;
      }
      const v = r.values;
      const cur = {
        sx: parseInt(v.draw_resolution_scale_x || '1', 10) || 1,
        sy: parseInt(v.draw_resolution_scale_y || '1', 10) || 1,
        up: v.postprocess_scaling_and_sharpening || '',
        aa: v.postprocess_antialiasing || '',
        vsync: v.vsync !== 'false'
      };
      const push = async (patch) => {
        Object.assign(cur, patch);
        const res = await api.xeniaSet({
          draw_resolution_scale_x: cur.sx, draw_resolution_scale_y: cur.sy,
          postprocess_scaling_and_sharpening: cur.up, postprocess_antialiasing: cur.aa, vsync: cur.vsync
        });
        toast(res.ok ? 'Saved. Applies the next time you start Xenia.' : 'Could not save the settings');
        draw();
      };
      const chips = (options, isOn, pick) => h('div', { class: 'chips' },
        options.map(([val, label]) => h('button', { class: 'chip' + (isOn(val) ? ' on' : ''), onclick: () => pick(val) }, label)));
      const preset = (label, patch) => h('button', { class: 'btn small', onclick: () => push(patch) }, label);
      function draw() {
        host.replaceChildren(
          title,
          h('p', { class: 'muted' }, 'Upscaling and frame rate. Applies the next time you start Xenia.'),
          h('div', { class: 'card', style: 'margin:0 0 14px' },
            h('h2', {}, 'Fix lag and low FPS'),
            h('p', { class: 'muted status', style: 'margin:0 0 10px' }, 'One click: native resolution, no upscaler or anti-aliasing, the faster graphics path, the dedicated GPU forced on for Xenia, and high priority. Your Xenia settings are backed up first, and Undo puts them back. Some games may show small glitches in exchange for speed.'),
            h('div', { class: 'row wrap' },
              h('button', { class: 'btn primary', onclick: async () => {
                const r = await api.xeniaOptimize();
                state.settings = await api.getSettings();
                toast(r.ok ? `Speed mode on.${r.gpu ? ' Dedicated GPU set.' : ''} Start your game again.` : 'Could not optimize');
                render();
              } }, state.settings.xeniaSpeed ? 'Optimize again' : 'Optimize for speed'),
              state.settings.xeniaSpeed && h('button', { class: 'btn', onclick: async () => { const r = await api.xeniaRestore(); state.settings = await api.getSettings(); toast(r.restored ? 'Xenia settings put back as they were.' : 'Speed mode off.'); render(); } }, 'Undo and restore Xenia settings'),
              h('span', { class: 'status ' + (state.settings.xeniaSpeed ? 'ok' : 'muted') }, state.settings.xeniaSpeed ? 'Speed mode is on' : 'Speed mode is off'))),
          h('div', { class: 'row wrap', style: 'margin-bottom:14px' },
            preset('Performance', { sx: 1, sy: 1, up: '', aa: '', vsync: true }),
            preset('Balanced (FSR)', { sx: 1, sy: 1, up: 'fsr', aa: 'fxaa', vsync: true }),
            preset('Maximum', { sx: 2, sy: 2, up: 'fsr', aa: 'fxaa_extreme', vsync: true }),
            preset('FPS boost', { sx: 1, sy: 1, up: 'fsr', aa: 'fxaa', vsync: false })),
          h('div', { class: 'status muted' }, 'Render resolution'),
          chips([['1x1', 'Native'], ['1x2', '1x2'], ['2x1', '2x1'], ['2x2', '2x2'], ['3x3', '3x3']],
            (val) => val === `${cur.sx}x${cur.sy}`, (val) => { const [x, y] = val.split('x').map(Number); push({ sx: x, sy: y }); }),
          h('div', { class: 'status muted' }, 'Upscaler'),
          chips([['', 'Off'], ['fsr', 'AMD FSR'], ['cas', 'Sharpen (CAS)']], (val) => val === cur.up, (val) => push({ up: val })),
          h('div', { class: 'status muted' }, 'Anti-aliasing'),
          chips([['', 'Off'], ['fxaa', 'FXAA'], ['fxaa_extreme', 'FXAA Extreme']], (val) => val === cur.aa, (val) => push({ aa: val })),
          h('div', { class: 'status muted' }, 'Frame rate'),
          chips([['on', 'Locked (vsync)'], ['off', 'Unlocked (FPS boost)']], (val) => (val === 'on') === cur.vsync, (val) => push({ vsync: val === 'on' })),
          h('p', { class: 'muted status', style: 'margin:0' }, 'Higher render resolutions can cause glitches in some games, and an unlocked frame rate can make some games run too fast. NVIDIA DLSS cannot be used with emulators.'));
      }
      draw();
    });
    return host;
  }

  // NVIDIA / AMD frame generation and upscaling that works on top of any emulator
  function boostCard() {
    const title = h('h2', {}, 'RTX and GPU boost');
    const host = h('div', { class: 'card' }, title, h('p', { class: 'muted' }, 'Checking your graphics card...'));
    const em = state.settings.emulators;
    const copyBtns = () => Object.entries(em).filter(([, p]) => p).map(([id, p]) =>
      h('button', { class: 'btn small', onclick: () => { navigator.clipboard.writeText(p); toast(`Copied the ${EMULATORS[id].name} path`); } }, `Copy ${EMULATORS[id].name} path`));
    api.gpuInfo().then((g) => {
      const steps = (list) => h('div', {}, list.map((t, i) => h('div', { class: 'status', style: 'margin:3px 0' }, `${i + 1}.  ${t}`)));
      const lossless = h('button', { class: 'btn', onclick: () => api.openExternal('https://store.steampowered.com/app/993090/Lossless_Scaling/') }, 'Lossless Scaling on Steam');
      let body;
      if (g.vendor === 'nvidia' && g.rtx && g.rtx >= 40) {
        body = [
          h('p', { class: 'muted' }, `${g.name || 'NVIDIA GeForce RTX'} detected. DLSS itself only works in games that add it, so emulators cannot use it. NVIDIA Smooth Motion is the driver-level AI frame generation that works with any DirectX 11, DirectX 12 or Vulkan program, including emulators.`),
          steps(['Install the NVIDIA app and the latest Game Ready driver.',
            'In the NVIDIA app go to Graphics > Program settings and add your emulator (copy its path below).',
            'Scroll to Driver Settings and turn on Smooth Motion.',
            'Start your game from Synapse. Frames are added in between, so it adds a little input delay.']),
          h('div', { class: 'row wrap', style: 'margin-top:12px' }, h('button', { class: 'btn primary', onclick: () => api.openExternal('https://www.nvidia.com/en-us/software/nvidia-app/') }, 'Get the NVIDIA app'), ...copyBtns())
        ];
      } else if (g.vendor === 'nvidia') {
        body = [
          h('p', { class: 'muted' }, `${g.name || 'NVIDIA graphics card'} detected. DLSS only works in games that include it, so emulators cannot use it. NVIDIA's Smooth Motion frame generation is for RTX 40 and 50 series cards. On yours, use AMD FSR in Xenia (above) or Lossless Scaling.`),
          h('div', { class: 'row wrap' }, lossless)
        ];
      } else if (g.vendor === 'amd') {
        body = [
          h('p', { class: 'muted' }, `${g.name || 'AMD Radeon'} detected. AMD Fluid Motion Frames (AFMF) in the Adrenalin software adds frames in any game, including Vulkan emulators. Turn it on in Adrenalin, then use AMD FSR in Xenia (above) for upscaling.`),
          h('div', { class: 'row wrap' }, lossless)
        ];
      } else {
        body = [
          h('p', { class: 'muted' }, 'NVIDIA RTX 40 and 50 cards can use Smooth Motion in the NVIDIA app, and AMD cards can use Fluid Motion Frames in Adrenalin. DLSS itself only works in games that include it. A paid Steam app called Lossless Scaling adds upscaling and frame generation to any windowed game.'),
          h('div', { class: 'row wrap' }, lossless)
        ];
      }
      host.replaceChildren(title, ...body);
    });
    return host;
  }

  function emulatorsPage() {
    const em = state.settings.emulators;
    return h('div', {},
      h('div', { class: 'head' }, h('div', {}, h('h1', {}, 'Emulators'), h('p', { class: 'muted' }, 'Synapse starts your games in these programs. Tap Install to download the official version, or Browse if you already have one.')),
        h('button', { class: 'btn primary', onclick: async () => {
          const folder = await api.pickFolder();
          if (!folder) return;
          const found = await api.detectEmulators(folder);
          const n = Object.keys(found).length;
          if (n) await save({ emulators: found });
          toast(n ? `Found ${n} emulator${n > 1 ? 's' : ''}` : 'No emulators found in that folder');
          render();
        } }, 'Find emulators in a folder')),
      h('div', { class: 'card row' },
        h('div', { class: 'grow' }, h('h2', {}, 'Install everything'),
          h('div', { class: 'muted status' }, 'Downloads Xenia Canary, PCSX2, Dolphin, PPSSPP, DuckStation, Azahar and DS4Windows from their official sites into Synapse\'s own folder. No separate installers, and each keeps its settings in its own folder.')),
        h('button', { class: 'btn primary', onclick: installAll }, 'Install all')),
      xeniaCard(),
      Object.entries(EMULATORS).map(([id, e]) =>
        h('div', { class: 'card row' },
          h('div', { class: 'grow' }, h('h2', {}, e.name), h('div', { class: 'muted status' }, e.note),
            h('div', { class: 'status ' + (em[id] ? 'ok' : 'muted'), 'data-inst': id, style: 'margin-top:6px;word-break:break-all' }, em[id] || 'Not set')),
          h('div', { class: 'row wrap' },
            e.app && em[id] && h('button', { class: 'btn small primary', onclick: async () => { const r = await api.openApp(id); toast(r && r.ok ? 'Opening ' + e.name : 'Could not open ' + e.name); } }, 'Open'),
            e.install && h('button', { class: 'btn small primary', onclick: () => installEmu(id) }, em[id] ? 'Reinstall' : 'Install'),
            h('button', { class: 'btn small' + (e.install ? '' : ' primary'), onclick: async () => { const p = await api.pickExe(); if (p) { await save({ emulators: { [id]: p } }); render(); } } }, 'Browse'),
            h('button', { class: 'btn small', onclick: () => api.openExternal(e.url) }, 'Get'),
            em[id] && h('button', { class: 'btn small', onclick: async () => { await save({ emulators: { [id]: null } }); render(); } }, 'Clear')))),
      boostCard());
  }


  // ---------- updates (from GitHub releases) ----------
  state.update = null;
  function updBar() {
    const bar = document.getElementById('updbar');
    const u = state.update;
    if (!u || !u.available || state.updHidden) return bar.classList.add('hidden');
    const later = h('button', { class: 'btn small', onclick: () => { state.updHidden = true; updBar(); } }, 'Later');
    if (state.updCount != null) bar.replaceChildren(h('span', {}, h('b', {}, `Update ${u.latest} installing in ${state.updCount}s.`)),
      h('button', { class: 'btn small', onclick: () => { state.updCount = null; updBar(); } }, 'Not now'));
    else if (state.updReady) bar.replaceChildren(h('span', {}, h('b', {}, `Update ${u.latest} is ready.`), ' Restart to finish.'),
      h('button', { class: 'btn small primary', onclick: restartForUpdate }, 'Restart'), later);
    else if (state.updBusy) bar.replaceChildren(h('span', {}, `Downloading update ${u.latest}...`));
    else bar.replaceChildren(h('span', {}, h('b', {}, `Update ${u.latest} available.`)),
      h('button', { class: 'btn small primary', onclick: () => downloadUpdate(true) }, 'Update now'), later);
    bar.classList.remove('hidden');
  }
  async function downloadUpdate(restart) {
    if (state.updBusy) return;
    state.updBusy = true; updBar();
    const r = await api.updateDownload();
    state.updBusy = false;
    if (!r.ok) { toast(r.error); return updBar(); }
    state.updReady = true; updBar();
    if (restart) restartForUpdate();
  }
  async function restartForUpdate() {
    const r = await api.updateApply();
    if (!r.ok) toast(r.error); else toast('Restarting...');
  }
  async function checkUpdate(manual, startup) {
    const r = await api.updateCheck();
    state.update = r;
    const auto = r.ok && r.available && r.canUpdate && !manual && state.settings.autoUpdate !== false && !state.updBusy && !state.updReady;
    updBar();
    if (auto) autoUpdate(!!startup);
    if (manual) {
      if (!r.ok) toast('Could not check for updates: ' + r.error);
      else if (!r.available) toast('You have the latest version (' + r.current + ')');
      else if (!r.canUpdate) toast('Update ' + r.latest + ' found. Updating only works in the built exe.');
    }
    if (state.tab === 'settings') render();
  }
  // Like Steam: download it, then restart into it. On launch that happens straight away; later it waits 10 seconds.
  async function autoUpdate(startup) {
    state.updHidden = false;
    await downloadUpdate(false);
    if (!state.updReady) return;
    // One automatic attempt per version, so a failed swap can never turn into a restart loop
    if (state.settings.updTry === state.update.latest) return updBar();
    if (startup) return applyNow();
    state.updCount = 10; updBar();
    const t = setInterval(() => {
      if (state.updCount == null) return clearInterval(t);
      if (state.playing) return; // never restart in the middle of a game
      state.updCount -= 1;
      if (state.updCount <= 0) { clearInterval(t); state.updCount = null; applyNow(); } else updBar();
    }, 1000);
  }
  async function applyNow() {
    await save({ updTry: state.update.latest });
    restartForUpdate();
  }
  api.onUpdateProgress((p) => {
    const bar = document.getElementById('updbar');
    if (state.updBusy && state.update) bar.firstChild.textContent = `Downloading update ${state.update.latest}... ${Math.round(p.fraction * 100)}%`;
  });
  function updateCard() {
    const u = state.update;
    let line = 'Checking...';
    if (u) line = !u.ok ? 'Could not check right now.' : u.available ? `Version ${u.latest} is available.` : 'You are up to date.';
    return h('div', { class: 'card' }, h('h2', {}, 'Updates'),
      h('p', { class: 'muted' }, `Version ${u ? u.current : ''}. ${line} Synapse checks GitHub when it opens and every 2 minutes on the Library page, and installs updates by itself. It replaces this exe in place.`),
      h('div', { class: 'row wrap' },
        h('button', { class: 'btn primary', onclick: () => (u && u.available && u.canUpdate ? (state.updHidden = false, downloadUpdate(true)) : checkUpdate(true)) },
          u && u.available && u.canUpdate ? 'Update now' : 'Check for updates'),
        h('button', { class: 'btn' + (state.settings.autoUpdate !== false ? ' primary' : ''), onclick: async () => { await save({ autoUpdate: state.settings.autoUpdate === false }); render(); } },
          'Download automatically: ' + (state.settings.autoUpdate !== false ? 'On' : 'Off'))));
  }

  function settingsPage() {
    const root = state.settings.root;
    return h('div', {},
      h('div', { class: 'head' }, h('div', {}, h('h1', {}, 'Settings'))),
      h('div', { class: 'card' }, h('h2', {}, 'Games folder'),
        h('p', { class: 'muted', style: 'word-break:break-all' }, root || 'Not chosen yet'),
        h('div', { class: 'row wrap' },
          h('button', { class: 'btn primary', onclick: pickRoot }, root ? 'Change folder' : 'Choose folder'),
          root && h('button', { class: 'btn', onclick: () => api.openPath(root) }, 'Open folder'),
          root && h('button', { class: 'btn', onclick: async () => { await api.ensureFolders(root); await rescan(); toast('Rescanned ' + state.games.length + ' games'); } }, 'Rescan'))),
      h('div', { class: 'card row' },
        h('div', { class: 'grow' }, h('h2', {}, 'Built-in retro player'),
          h('div', { class: 'muted status' }, 'Plays NES, SNES, Game Boy, GBA, Genesis, N64 and DS games inside Synapse. Needs internet the first time. Turn it off to use RetroArch instead.')),
        h('button', { class: 'btn' + (state.settings.builtin !== false ? ' primary' : ''), onclick: async () => { await save({ builtin: state.settings.builtin === false }); render(); } },
          state.settings.builtin !== false ? 'On' : 'Off')),
      updateCard(),
      h('div', { class: 'card row' },
        h('div', { class: 'grow' }, h('h2', {}, 'Play Xbox 360 games inside Synapse'),
          h('div', { class: 'muted status' }, 'Xenia opens inside the Synapse window instead of a separate one. Use Pop out in the game bar if it ever misbehaves.')),
        h('button', { class: 'btn' + (state.settings.embedGames !== false ? ' primary' : ''), onclick: async () => { await save({ embedGames: state.settings.embedGames === false }); render(); } },
          state.settings.embedGames !== false ? 'On' : 'Off')),
      h('div', { class: 'card row' },
        h('div', { class: 'grow' }, h('h2', {}, 'Start DS4Windows with games'),
          h('div', { class: 'muted status' }, 'If DS4Windows is installed (Emulators tab), Synapse starts it in the background before a game so your PS5 or PS4 controller works.')),
        h('button', { class: 'btn' + (state.settings.autoController !== false ? ' primary' : ''), onclick: async () => { await save({ autoController: state.settings.autoController === false }); render(); } },
          state.settings.autoController !== false ? 'On' : 'Off')),
      h('div', { class: 'card' }, h('h2', {}, 'Color theme'),
        h('p', { class: 'muted' }, 'Changes the colors across the whole app.'),
        h('div', { class: 'swatches' }, THEMES.map((t) =>
          h('button', { class: 'swatch' + (state.settings.theme === t.id ? ' on' : ''), onclick: async () => { await save({ theme: t.id }); applyTheme(t.id); render(); } },
            h('i', { style: `background:linear-gradient(135deg, ${t.primary}, ${t.accent}, ${t.accent2})` }), t.name)))),
      h('div', { class: 'card row' }, sMark(64),
        h('div', {}, h('h2', {}, 'Synapse Gaming for Windows'), h('div', { style: 'color:var(--primary);font-weight:700' }, MOTTO),
          h('div', { class: 'muted status', style: 'margin-top:6px' }, 'Not affiliated with Sony, Microsoft, Nintendo, Sega, Valve or any other company. Bring your own games.'))));
  }

  // ---------- shell ----------
  const TABS = [
    { id: 'library', label: 'Library', icon: 'M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2zM9 22V12h6v10', page: libraryPage },
    { id: 'consoles', label: 'Consoles', icon: 'M3 3h7v7H3zM14 3h7v7h-7zM14 14h7v7h-7zM3 14h7v7H3z', page: consolesPage },
    { id: 'cloud', label: 'Cloud & PC', icon: 'M18 10h-1.26A8 8 0 1 0 9 20h9a5 5 0 0 0 0-10z', page: cloudPage },
    { id: 'emulators', label: 'Emulators', icon: 'M6 6h12v12H6zM9 9h6v6H9zM9 2v4M15 2v4M9 18v4M15 18v4M2 9h4M2 15h4M18 9h4M18 15h4', page: emulatorsPage },
    { id: 'settings', label: 'Settings', icon: 'M12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6zM19 12a7 7 0 0 0-.1-1.2l2-1.6-2-3.4-2.4 1a7 7 0 0 0-2-1.2L14 3h-4l-.4 2.6a7 7 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.6a7 7 0 0 0 0 2.4l-2 1.6 2 3.4 2.4-1a7 7 0 0 0 2 1.2L10 21h4l.4-2.6a7 7 0 0 0 2-1.2l2.4 1 2-3.4-2-1.6c.1-.4.2-.8.2-1.2z', page: settingsPage }
  ];

  function renderSide() {
    const side = document.getElementById('side');
    side.replaceChildren(
      h('div', { class: 'brand', 'data-label': 'Synapse Gaming' }, sMark(34)),
      h('div', { class: 'sep' }),
      ...TABS.map((t) => h('button', {
        class: 'nav' + (state.tab === t.id ? ' on' : '') + (state.pop === t.id ? ' pop' : ''),
        'data-label': t.label, 'aria-label': t.label, onclick: () => go(t.id)
      }, navIcon(t.icon))));
    state.pop = null;
  }

  function render() {
    renderSide();
    const main = document.getElementById('main');
    main.replaceChildren(TABS.find((t) => t.id === state.tab).page());
  }
  function go(tab) { if (tab !== state.tab) state.pop = tab; state.tab = tab; render(); document.getElementById('main').scrollTop = 0; }
  window.__go = go;

  async function init() {
    state.settings = await api.getSettings();
    const theme = applyTheme(state.settings.theme);
    const splash = document.getElementById('splash');
    window.runSplash(splash, theme, MOTTO, () => {});
    if (state.settings.root) {
      await api.ensureFolders(state.settings.root);
      state.games = await api.scan(state.settings.root);
    }
    render();
    checkUpdate(false, true);
    setInterval(() => { if (state.tab === 'library' && !state.playing) checkUpdate(false, false); }, 120000);
  }
  init();
})();
