// A tiny bridge: the page sends its widget summary, the app sends back links from the mini window.
const { contextBridge, ipcRenderer } = require('electron');
contextBridge.exposeInMainWorld('ladDesk', {
  widget: (json) => ipcRenderer.send('lad-widget', String(json || '')),
  onOpen: (cb) => ipcRenderer.on('lad-open', (_e, url) => { try { cb(url); } catch (e) {} })
});
