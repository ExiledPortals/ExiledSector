import type { FastifyInstance } from 'fastify';
import fs from 'node:fs';
import path from 'node:path';
import { existingFileInside, existingProjectFile, existingVanillaFile, type ProjectPaths } from '../paths.ts';

export const GAME_GRAPHICS_ROUTE = '/api/game-graphics/';
const GRAPHICS_FOLDER = 'graphics/';
const GRAPHICS_CACHE_CONTROL = 'public, max-age=86400';
const GRAPHICS_CONTENT_TYPES: Record<string, string> = {
  '.png': 'image/png',
  '.jpg': 'image/jpeg',
  '.jpeg': 'image/jpeg',
};

export function gameGraphicsPath(relativePath: string): string | null {
  const segments = relativePath.split(/[\\/]/);
  const isGraphicsPath = relativePath.startsWith(GRAPHICS_FOLDER) && !segments.includes('..') && !path.isAbsolute(relativePath);
  return isGraphicsPath && GRAPHICS_CONTENT_TYPES[path.extname(relativePath).toLowerCase()] ? segments.join('/') : null;
}

function modListFile(modFolders: readonly string[], relativePath: string): string | null {
  for (const modFolder of [...modFolders].reverse()) {
    const filePath = existingFileInside(modFolder, relativePath);
    if (filePath) {
      return filePath;
    }
  }
  return null;
}

export function registerGameGraphicsRoutes(app: FastifyInstance, paths: ProjectPaths, modListFolders: () => readonly string[]): void {
  app.get<{ Params: { '*': string }; Querystring: { content?: string } }>(`${GAME_GRAPHICS_ROUTE}*`, async (request, reply) => {
    const relativePath = gameGraphicsPath(decodeURIComponent(request.params['*'] ?? ''));
    const modFolders = request.query.content === 'modlist' ? modListFolders() : [];
    const filePath = relativePath
      ? existingProjectFile(paths, relativePath) ?? modListFile(modFolders, relativePath) ?? existingVanillaFile(paths, relativePath)
      : null;
    if (!relativePath || !filePath) {
      return reply.code(404).send({ ok: false, message: 'Not found.' });
    }
    reply.header('content-type', GRAPHICS_CONTENT_TYPES[path.extname(relativePath).toLowerCase()]);
    reply.header('cache-control', GRAPHICS_CACHE_CONTROL);
    return reply.send(fs.readFileSync(filePath));
  });
}
