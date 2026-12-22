import fs from 'node:fs';
import path from 'node:path';

export interface ProjectPaths {
  projectRoot: string;
  vanillaCoreDir: string;
  mainCheckoutRoot?: string;
  modListModsDir?: string;
}

const COMPILE_GAME_CORE_DIR = 'E:/Dev/Starsector Installs/Starsector-0.98.5a-RC10/starsector-core';
const PLAYED_INSTALL_MODS_DIR = 'C:/Games/Starsector-0.98.5a-RC9/mods';

export function modListModsDir(paths: ProjectPaths): string {
  return path.normalize(paths.modListModsDir ?? PLAYED_INSTALL_MODS_DIR);
}

function defaultVanillaCoreDir(projectRoot: string): string {
  const candidates = [path.join(path.dirname(projectRoot), 'Starsector', 'starsector-core'), path.normalize(COMPILE_GAME_CORE_DIR)];
  return candidates.find((candidate) => fs.existsSync(path.join(candidate, 'data'))) ?? candidates[0];
}

export function defaultProjectPaths(): ProjectPaths {
  const projectRoot = path.resolve(import.meta.dirname, '..', '..', '..');
  return {
    projectRoot,
    vanillaCoreDir: defaultVanillaCoreDir(projectRoot),
  };
}

function resolveInside(rootDir: string, relativePath: string | undefined | null): string | null {
  if (!relativePath || path.isAbsolute(relativePath) || /^[a-zA-Z]:/.test(relativePath)) {
    return null;
  }
  const resolvedRoot = path.resolve(rootDir);
  const rootPrefix = resolvedRoot.endsWith(path.sep) ? resolvedRoot : resolvedRoot + path.sep;
  const resolved = path.resolve(rootDir, relativePath);
  return resolved.toLowerCase().startsWith(rootPrefix.toLowerCase()) ? resolved : null;
}

export function resolveProjectPath(paths: ProjectPaths, relativePath: string | undefined | null): string | null {
  return resolveInside(paths.projectRoot, relativePath);
}

export function resolveVanillaPath(paths: ProjectPaths, relativePath: string | undefined | null): string | null {
  return resolveInside(paths.vanillaCoreDir, relativePath);
}

function existingFile(fullPath: string | null): string | null {
  return fullPath && fs.existsSync(fullPath) && fs.statSync(fullPath).isFile() ? fullPath : null;
}

export function existingProjectFile(paths: ProjectPaths, relativePath: string | undefined | null): string | null {
  return existingFile(resolveProjectPath(paths, relativePath));
}

export function existingFileInside(rootDir: string, relativePath: string | undefined | null): string | null {
  return existingFile(resolveInside(rootDir, relativePath));
}

export function existingVanillaFile(paths: ProjectPaths, relativePath: string | undefined | null): string | null {
  return existingFile(resolveVanillaPath(paths, relativePath));
}

export function toProjectRelative(paths: ProjectPaths, fullPath: string): string {
  return path.relative(paths.projectRoot, fullPath).split(path.sep).join('/');
}
