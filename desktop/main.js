const { app, BrowserWindow, Tray, Menu, ipcMain, nativeImage, shell } = require('electron');
const fs = require('node:fs');
const path = require('node:path');

// Native Wayland + fractional HiDPI scaling across Omarchy (Hyprland), GNOME, KDE Plasma, Windows, and macOS
if (process.platform === 'linux') {
  app.commandLine.appendSwitch('ozone-platform-hint', 'auto');
  app.commandLine.appendSwitch('enable-features', 'WaylandWindowDecorations,UseOzonePlatform');
}

app.setName('AmbientFlow');

let mainWindow = null;
let tray = null;
let isQuitting = false;
let currentPlaybackState = { isPlaying: false, summary: 'AmbientFlow' };
let minimizeToTray = false;

function getSettingsPath() {
  return path.join(app.getPath('userData'), 'settings.json');
}

function loadSettings() {
  try {
    const raw = fs.readFileSync(getSettingsPath(), 'utf8');
    return JSON.parse(raw);
  } catch {
    return {};
  }
}

function saveSettings(partial) {
  try {
    const existing = loadSettings();
    const merged = { ...existing, ...partial };
    fs.mkdirSync(path.dirname(getSettingsPath()), { recursive: true });
    fs.writeFileSync(getSettingsPath(), JSON.stringify(merged, null, 2), 'utf8');
    if (typeof merged.minimizeToTray === 'boolean') {
      minimizeToTray = merged.minimizeToTray;
    }
    return merged;
  } catch {
    return partial;
  }
}

function createAppWindow() {
  const saved = loadSettings();
  minimizeToTray = Boolean(saved.minimizeToTray);
  const bounds = saved.windowBounds || { width: 1120, height: 760 };
  const iconPath = path.join(__dirname, 'build', 'icon.png');

  mainWindow = new BrowserWindow({
    width: Math.max(380, bounds.width || 1120),
    height: Math.max(520, bounds.height || 760),
    minWidth: 360,
    minHeight: 500,
    backgroundColor: '#000000',
    title: 'AmbientFlow',
    icon: fs.existsSync(iconPath) ? iconPath : undefined,
    autoHideMenuBar: true,
    show: false,
    titleBarStyle: process.platform === 'darwin' ? 'hiddenInset' : 'default',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: true,
      backgroundThrottling: false
    }
  });

  mainWindow.once('ready-to-show', () => {
    mainWindow.show();
  });

  mainWindow.on('resize', () => {
    if (!mainWindow || mainWindow.isMinimized() || mainWindow.isMaximized()) return;
    const [width, height] = mainWindow.getSize();
    saveSettings({ windowBounds: { width, height } });
  });

  mainWindow.on('close', (event) => {
    if (!isQuitting && minimizeToTray && tray) {
      event.preventDefault();
      mainWindow.hide();
    }
  });

  mainWindow.on('closed', () => {
    mainWindow = null;
  });

  mainWindow.loadFile(path.join(__dirname, 'renderer', 'index.html'));
}

function buildTrayMenu() {
  return Menu.buildFromTemplate([
    {
      label: currentPlaybackState.isPlaying
        ? `Playing: ${currentPlaybackState.summary}`
        : `Ready: ${currentPlaybackState.summary}`,
      enabled: false
    },
    { type: 'separator' },
    {
      label: currentPlaybackState.isPlaying ? 'Stop Playback' : 'Start Playback',
      click: () => {
        if (mainWindow && !mainWindow.isDestroyed()) {
          mainWindow.webContents.send('tray:toggle-playback');
        }
      }
    },
    {
      label: mainWindow && mainWindow.isVisible() ? 'Hide Window' : 'Show AmbientFlow',
      click: () => {
        if (!mainWindow) {
          createAppWindow();
          return;
        }
        if (mainWindow.isVisible()) {
          mainWindow.hide();
        } else {
          mainWindow.show();
          mainWindow.focus();
        }
      }
    },
    { type: 'separator' },
    {
      label: 'Quit AmbientFlow',
      click: () => {
        isQuitting = true;
        app.quit();
      }
    }
  ]);
}

function setupTray() {
  try {
    const iconPath = path.join(__dirname, 'build', 'icon.png');
    if (!fs.existsSync(iconPath)) return;
    const img = nativeImage.createFromPath(iconPath).resize({ width: 22, height: 22 });
    tray = new Tray(img);
    tray.setToolTip('AmbientFlow');
    tray.setContextMenu(buildTrayMenu());
    tray.on('click', () => {
      if (!mainWindow) {
        createAppWindow();
      } else if (mainWindow.isVisible()) {
        mainWindow.focus();
      } else {
        mainWindow.show();
        mainWindow.focus();
      }
    });
  } catch {
    // Gracefully continue on minimal Linux tiling setups without a system tray host
    tray = null;
  }
}

const gotSingleLock = app.requestSingleInstanceLock();
if (!gotSingleLock) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (mainWindow) {
      if (mainWindow.isMinimized()) mainWindow.restore();
      mainWindow.show();
      mainWindow.focus();
    }
  });

  app.whenReady().then(() => {
    createAppWindow();
    setupTray();

    app.on('activate', () => {
      if (BrowserWindow.getAllWindows().length === 0) {
        createAppWindow();
      } else if (mainWindow) {
        mainWindow.show();
      }
    });
  });
}

app.on('before-quit', () => {
  isQuitting = true;
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') {
    app.quit();
  }
});

// IPC handlers
ipcMain.handle('settings:load', () => loadSettings());
ipcMain.handle('settings:save', (_event, partial) => saveSettings(partial));
ipcMain.handle('app:info', () => ({
  version: app.getVersion(),
  platform: process.platform,
  arch: process.arch,
  sessionType: process.env.XDG_SESSION_TYPE || '',
  desktopEnv: process.env.XDG_CURRENT_DESKTOP || ''
}));
ipcMain.on('playback:state', (_event, state) => {
  currentPlaybackState = {
    isPlaying: Boolean(state?.isPlaying),
    summary: String(state?.summary || 'AmbientFlow')
  };
  if (tray) {
    tray.setToolTip(
      currentPlaybackState.isPlaying
        ? `AmbientFlow — ${currentPlaybackState.summary}`
        : 'AmbientFlow'
    );
    tray.setContextMenu(buildTrayMenu());
  }
});
ipcMain.on('shell:open-external', (_event, url) => {
  if (typeof url === 'string' && (url.startsWith('https://') || url.startsWith('http://'))) {
    shell.openExternal(url);
  }
});
