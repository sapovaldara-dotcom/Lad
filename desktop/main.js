// Лад для Windows: the same web app in its own window, data kept on this computer, code updated from GitHub.
const { app, BrowserWindow, protocol, net, shell, Menu, Tray, ipcMain, globalShortcut, nativeImage } = require('electron');
const path = require('path');
const fs = require('fs');

const RAW = 'https://raw.githubusercontent.com/sapovaldara-dotcom/Lad/main/web/index.html';
const START = 'lad://app/index.html?local#today';
const MIME = { '.html': 'text/html; charset=utf-8', '.png': 'image/png', '.json': 'application/json', '.webmanifest': 'application/manifest+json', '.js': 'text/javascript', '.css': 'text/css', '.svg': 'image/svg+xml' };

protocol.registerSchemesAsPrivileged([{ scheme: 'lad', privileges: { standard: true, secure: true, supportFetchAPI: true, corsEnabled: true, stream: true } }]);
app.setAppUserModelId('ua.lad.desktop');

const userWeb = () => path.join(app.getPath('userData'), 'web');
const bundled = path.join(__dirname, 'web');
let win = null, pending = false, lastCheck = 0, mini = null, tray = null, widgetJson = '{}', miniPin = true;

function servedIndex() {
  const u = path.join(userWeb(), 'index.html');
  try { if (fs.statSync(u).size > 100000) return u; } catch (e) {}
  return path.join(bundled, 'index.html');
}
function looksWhole(s) { return /window\.__lad = \{/.test(s) && /<\/html>\s*$/.test(s) && s.length > 100000; }

async function checkUpdate() {
  lastCheck = Date.now();
  try {
    const r = await net.fetch(RAW + '?t=' + Date.now(), { cache: 'no-store' });
    if (!r.ok) return false;
    const s = await r.text();
    if (!looksWhole(s)) return false;
    let cur = ''; try { cur = fs.readFileSync(servedIndex(), 'utf8'); } catch (e) {}
    if (s === cur) return false;
    fs.mkdirSync(userWeb(), { recursive: true });
    const tmp = path.join(userWeb(), 'index.html.part');
    fs.writeFileSync(tmp, s, 'utf8');
    fs.renameSync(tmp, path.join(userWeb(), 'index.html'));
    return true;
  } catch (e) { return false; }
}
function applyWhenFree() {
  if (!win) return;
  if (!win.isFocused() || win.isMinimized()) { pending = false; win.reload(); return; }
  pending = true;
}
async function laterCheck() { if (await checkUpdate()) applyWhenFree(); }

function boundsFile() { return path.join(app.getPath('userData'), 'window.json'); }
function loadBounds() { try { return JSON.parse(fs.readFileSync(boundsFile(), 'utf8')); } catch (e) { return null; } }
function saveBounds() { try { if (win && !win.isMinimized()) fs.writeFileSync(boundsFile(), JSON.stringify(Object.assign(win.getNormalBounds(), { max: win.isMaximized() }))); } catch (e) {} }

function createWindow() {
  const b = loadBounds() || {};
  win = new BrowserWindow({
    width: b.width || 1400, height: b.height || 900, x: b.x, y: b.y, minWidth: 360, minHeight: 520,
    title: 'Лад', backgroundColor: '#F1EADF', autoHideMenuBar: true, show: false,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: { contextIsolation: true, sandbox: true, spellcheck: true, preload: path.join(__dirname, 'preload.js') }
  });
  if (b.max) win.maximize();
  win.once('ready-to-show', () => win.show());
  win.on('close', saveBounds);
  win.on('closed', () => { win = null; if (mini && !mini.isDestroyed()) mini.destroy(); });
  win.on('blur', () => { if (pending) { pending = false; win.reload(); } });
  win.on('focus', () => { if (Date.now() - lastCheck > 10 * 60000) laterCheck(); });
  win.webContents.setWindowOpenHandler(({ url }) => { if (/^https?:|^mailto:|^tel:/.test(url)) shell.openExternal(url); return { action: 'deny' }; });
  win.webContents.on('will-navigate', (e, url) => { if (!url.startsWith('lad://')) { e.preventDefault(); if (/^https?:|^mailto:|^tel:/.test(url)) shell.openExternal(url); } });
  win.webContents.on('before-input-event', (e, i) => {
    if (i.type !== 'keyDown') return;
    if (i.key === 'F5' || (i.control && i.key.toLowerCase() === 'r')) { e.preventDefault(); win.reload(); }
    if (i.control && i.shift && i.key.toLowerCase() === 'i') { e.preventDefault(); win.webContents.toggleDevTools(); }
    if (i.key === 'F11') { e.preventDefault(); win.setFullScreen(!win.isFullScreen()); }
  });
  win.loadURL(START);
  if (process.env.LAD_SMOKE) smoke();
}

/* mini window «Сьогодні»: a small always-on-top card fed by the main window */
function miniSettings() { try { return JSON.parse(fs.readFileSync(path.join(app.getPath('userData'), 'mini.json'), 'utf8')); } catch (e) { return {}; } }
function miniSave(extra) { try { const b = mini ? mini.getBounds() : {}; fs.writeFileSync(path.join(app.getPath('userData'), 'mini.json'), JSON.stringify(Object.assign(miniSettings(), b, { pin: miniPin }, extra || {}))); } catch (e) {} }
function miniSend() { if (!mini) return; mini.webContents.executeJavaScript(`window.postMessage({ lad: 'data', json: ${JSON.stringify(widgetJson)} }, '*'); window.postMessage({ lad: 'pin', on: ${miniPin} }, '*');`).catch(() => {}); }
function miniToggle(force) {
  if (mini && !mini.isDestroyed()) { if (force === true || !mini.isVisible()) { mini.show(); mini.focus(); } else mini.hide(); miniSave({ open: mini.isVisible() }); return; }
  if (force === false) return;
  const st = miniSettings(); miniPin = st.pin !== false;
  const { screen } = require('electron'); const wa = screen.getPrimaryDisplay().workArea;
  mini = new BrowserWindow({ width: st.width || 320, height: st.height || 440, x: st.x != null ? st.x : wa.x + wa.width - 340, y: st.y != null ? st.y : wa.y + 20, minWidth: 240, minHeight: 260,
    frame: false, resizable: true, skipTaskbar: true, alwaysOnTop: miniPin, title: 'Лад · Сьогодні', backgroundColor: '#F7F1EA', show: false,
    icon: path.join(__dirname, 'icon.png'), webPreferences: { contextIsolation: true, sandbox: true } });
  mini.loadFile(path.join(__dirname, 'mini.html'));
  mini.once('ready-to-show', () => { mini.show(); miniSend(); });
  mini.webContents.on('did-finish-load', miniSend);
  mini.on('page-title-updated', (e, t) => {
    e.preventDefault();
    if (t.startsWith('lad-go:')) { const url = t.slice(7).replace(/#\d+$/, ''); if (win) { if (win.isMinimized()) win.restore(); win.show(); win.focus(); win.webContents.send('lad-open', url); } }
    else if (t.startsWith('lad-hide')) { mini.hide(); miniSave({ open: false }); }
    else if (t.startsWith('lad-pin')) { miniPin = !miniPin; mini.setAlwaysOnTop(miniPin); miniSend(); miniSave(); }
  });
  mini.on('moved', () => miniSave()); mini.on('resized', () => miniSave());
  mini.on('closed', () => { mini = null; });
  miniSave({ open: true });
  trayMenu();
}
function trayMenu() {
  if (!tray) return;
  tray.setContextMenu(Menu.buildFromTemplate([
    { label: 'Відкрити Лад', click: () => { if (win) { if (win.isMinimized()) win.restore(); win.show(); win.focus(); } } },
    { label: 'Міні-вікно «Сьогодні»  (Ctrl+Shift+L)', click: () => miniToggle() },
    { label: 'Нова справа', click: () => { if (win) { win.show(); win.focus(); win.webContents.send('lad-open', 'lad://add'); } } },
    { type: 'separator' },
    { label: 'Вийти', click: () => app.quit() }
  ]));
}
function setupTray() {
  try {
    tray = new Tray(nativeImage.createFromPath(path.join(__dirname, 'icon.png')).resize({ width: 16, height: 16 }));
    tray.setToolTip('Лад'); tray.on('click', () => miniToggle()); trayMenu();
  } catch (e) {}
  try { globalShortcut.register('CommandOrControl+Shift+L', () => miniToggle()); } catch (e) {}
  ipcMain.on('lad-widget', (_e, json) => { if (typeof json === 'string' && json.length < 20000) { widgetJson = json; miniSend(); } });
  if (miniSettings().open) setTimeout(() => miniToggle(true), 1500);
}

function smoke() {
  const out = process.env.LAD_SMOKE, done = (s) => { try { fs.writeFileSync(out, s); } catch (e) {} app.exit(0); };
  setTimeout(() => done('timeout'), 60000);
  win.webContents.once('did-finish-load', () => setTimeout(async () => {
    try {
      const main = JSON.parse(await win.webContents.executeJavaScript("JSON.stringify({ ok: !!(window.__lad && document.getElementById('view')), desk: !!window.ladDesk, href: location.href, title: document.title, len: document.documentElement.outerHTML.length })"));
      ipcMain.on('lad-widget', (_e, json) => { if (typeof json === 'string') { widgetJson = json; miniSend(); } });
      await win.webContents.executeJavaScript("window.__lad && window.__lad.render && window.__lad.render(true)");
      miniToggle(true);
      await new Promise((r) => setTimeout(r, 3500));
      main.mini = mini ? await mini.webContents.executeJavaScript("document.getElementById('date').textContent + ' | ' + document.getElementById('sub').textContent") : 'no mini';
      done(JSON.stringify(main));
    }
    catch (e) { done('error ' + e.message); }
  }, 4000));
}

if (!app.requestSingleInstanceLock()) app.quit();
else {
  app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus(); } });
  app.whenReady().then(async () => {
    Menu.setApplicationMenu(null);
    protocol.handle('lad', async (req) => {
      const u = new URL(req.url);
      let p = decodeURIComponent(u.pathname || '/'); if (p === '/' || p === '') p = '/index.html';
      p = path.normalize(p).replace(/^(\.\.[\/\\])+/, '');
      const file = p === '/index.html' || p === '\\index.html' ? servedIndex() : path.join(bundled, p);
      if (!file.startsWith(bundled) && !file.startsWith(userWeb())) return new Response('no', { status: 403 });
      try { const data = await fs.promises.readFile(file); return new Response(data, { headers: { 'content-type': MIME[path.extname(file).toLowerCase()] || 'application/octet-stream', 'cache-control': 'no-store' } }); }
      catch (e) { return new Response('not found', { status: 404 }); }
    });
    if (!process.env.LAD_SMOKE) await Promise.race([checkUpdate(), new Promise((r) => setTimeout(r, 4000))]);
    createWindow();
    if (!process.env.LAD_SMOKE) setupTray();
    setInterval(laterCheck, 30 * 60000);
  });
  app.on('window-all-closed', () => app.quit());
  app.on('will-quit', () => { try { globalShortcut.unregisterAll(); } catch (e) {} });
}
