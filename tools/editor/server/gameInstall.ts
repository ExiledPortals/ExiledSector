import fs from 'node:fs';
import path from 'node:path';
import { parseStarsectorJson } from './starsectorJson.ts';

export interface GameInstall {
  coreDir: string;
  modsDir: string;
}

export type InstallSearch = { ok: true; install: GameInstall } | { ok: false; message: string };

export interface InstallReport {
  dataDir: string;
  modsDir: string;
  gameDataFound: boolean;
  enabledModCount: number | null;
  problems: string[];
}

const FALLBACK_CORE_DIR = 'E:/Dev/Starsector Installs/Starsector-0.98.5a-RC10/starsector-core';
const FALLBACK_MODS_DIR = 'C:/Games/Starsector-0.98.5a-RC9/mods';
const DATA_FOLDER = 'data';
const MODS_FOLDER = 'mods';
const WINDOWS_CORE_FOLDER = 'starsector-core';
const MAC_APP_FOLDER = 'Starsector.app';
const MAC_CORE_PATH = path.join('Contents', 'Resources', 'Java');
const GAME_DATA_FILES = [path.join('hulls', 'ship_data.csv'), path.join('weapons', 'weapon_data.csv')];
const MOD_INFO_FILE = 'mod_info.json';
export const ENABLED_MODS_FILE = 'enabled_mods.json';
const LAYOUT_HINT = 'starsector-core/data (Windows), data (Linux) or Starsector.app/Contents/Resources/Java/data (macOS)';

function isDirectory(folder: string): boolean {
  try {
    return fs.statSync(folder).isDirectory();
  } catch {
    return false;
  }
}

function holdsGameData(coreDir: string): boolean {
  return GAME_DATA_FILES.every((file) => fs.existsSync(path.join(coreDir, DATA_FOLDER, file))) && !fs.existsSync(path.join(coreDir, MOD_INFO_FILE));
}

function sameName(first: string, second: string): boolean {
  return first.toLowerCase() === second.toLowerCase();
}

function installDirOf(coreDir: string): string {
  if (sameName(path.basename(coreDir), WINDOWS_CORE_FOLDER)) {
    return path.dirname(coreDir);
  }
  const macCoreSuffix = path.sep + MAC_CORE_PATH;
  if (coreDir.toLowerCase().endsWith(macCoreSuffix.toLowerCase())) {
    return coreDir.slice(0, -macCoreSuffix.length);
  }
  return coreDir;
}

export function cleanFolderText(folderText: string): string {
  return folderText.trim().replace(/^["']|["']$/g, '').trim();
}

export function findGameInstall(folderText: string): InstallSearch {
  const folder = cleanFolderText(folderText);
  if (!path.isAbsolute(folder)) {
    return { ok: false, message: 'Enter the full path of the Starsector folder.' };
  }
  const chosenDir = path.resolve(folder);
  if (!fs.existsSync(chosenDir)) {
    return { ok: false, message: `There is no folder at ${chosenDir}.` };
  }
  if (!isDirectory(chosenDir)) {
    return { ok: false, message: `${chosenDir} is a file, not a folder.` };
  }
  if (fs.existsSync(path.join(chosenDir, MOD_INFO_FILE))) {
    return { ok: false, message: `${chosenDir} is a mod folder. Choose the Starsector install instead.` };
  }
  const coreCandidates = [
    path.join(chosenDir, WINDOWS_CORE_FOLDER),
    path.join(chosenDir, MAC_CORE_PATH),
    path.join(chosenDir, MAC_APP_FOLDER, MAC_CORE_PATH),
    chosenDir,
  ];
  const coreDir = coreCandidates.find(holdsGameData);
  if (!coreDir) {
    return { ok: false, message: `${chosenDir} is not a Starsector install: found no game data in ${LAYOUT_HINT}.` };
  }
  return { ok: true, install: { coreDir, modsDir: path.join(installDirOf(coreDir), MODS_FOLDER) } };
}

export function fallbackGameInstall(projectRoot: string): GameInstall {
  const coreCandidates = [path.join(path.dirname(projectRoot), 'Starsector', WINDOWS_CORE_FOLDER), path.normalize(FALLBACK_CORE_DIR)];
  return { coreDir: coreCandidates.find(holdsGameData) ?? coreCandidates[0], modsDir: path.normalize(FALLBACK_MODS_DIR) };
}

function enabledModCount(modsDir: string): { count: number } | { problem: string } {
  if (!isDirectory(modsDir)) {
    return { problem: `There is no mods folder at ${modsDir}, so Modded loads no mods.` };
  }
  const enabledModsFile = path.join(modsDir, ENABLED_MODS_FILE);
  if (!fs.existsSync(enabledModsFile)) {
    return { problem: `${modsDir} has no ${ENABLED_MODS_FILE}, so Modded loads no mods. Enable mods in the game launcher first.` };
  }
  try {
    const enabledMods = (parseStarsectorJson(fs.readFileSync(enabledModsFile, 'utf8')) as { enabledMods?: unknown }).enabledMods;
    return { count: Array.isArray(enabledMods) ? enabledMods.filter((modId) => typeof modId === 'string' && modId.trim() !== '').length : 0 };
  } catch {
    return { problem: `${enabledModsFile} could not be read.` };
  }
}

export function reportInstall(install: GameInstall): InstallReport {
  const gameDataFound = holdsGameData(install.coreDir);
  const enabledMods = enabledModCount(install.modsDir);
  const problems = [
    ...(gameDataFound ? [] : [`There is no Starsector game data in ${path.join(install.coreDir, DATA_FOLDER)}. Choose the install the editor should read.`]),
    ...('problem' in enabledMods ? [enabledMods.problem] : []),
  ];
  return {
    dataDir: path.join(install.coreDir, DATA_FOLDER),
    modsDir: install.modsDir,
    gameDataFound,
    enabledModCount: 'count' in enabledMods ? enabledMods.count : null,
    problems,
  };
}
