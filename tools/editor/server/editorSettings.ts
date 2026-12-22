import fs from 'node:fs';
import path from 'node:path';

export interface EditorSettings {
  starsectorInstall: string | null;
}

export const EMPTY_SETTINGS: EditorSettings = { starsectorInstall: null };

export function defaultSettingsFile(): string {
  return path.resolve(import.meta.dirname, '..', 'editor-settings.local.json');
}

export function readEditorSettings(settingsFile: string | null): EditorSettings {
  if (!settingsFile) {
    return EMPTY_SETTINGS;
  }
  try {
    const saved = JSON.parse(fs.readFileSync(settingsFile, 'utf8')) as Partial<EditorSettings>;
    return { starsectorInstall: typeof saved.starsectorInstall === 'string' && saved.starsectorInstall !== '' ? saved.starsectorInstall : null };
  } catch {
    return EMPTY_SETTINGS;
  }
}

export function writeEditorSettings(settingsFile: string | null, settings: EditorSettings): void {
  if (settingsFile) {
    fs.writeFileSync(settingsFile, JSON.stringify(settings, null, 2) + '\n');
  }
}
