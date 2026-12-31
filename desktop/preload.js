const { contextBridge, ipcRenderer } = require('electron');

contextBridge.exposeInMainWorld('ambientDesktop', {
  loadSettings: () => ipcRenderer.invoke('settings:load'),
  saveSettings: (partial) => ipcRenderer.invoke('settings:save', partial),
  getAppInfo: () => ipcRenderer.invoke('app:info'),
  updatePlaybackState: (state) => ipcRenderer.send('playback:state', state),
  openExternal: (url) => ipcRenderer.send('shell:open-external', url),
  onTrayTogglePlayback: (callback) => {
    ipcRenderer.on('tray:toggle-playback', () => callback());
  }
});
