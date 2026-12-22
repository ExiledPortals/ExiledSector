import type { FastifyInstance } from 'fastify';
import crypto from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { existingFileInside, existingProjectFile, existingVanillaFile, type ProjectPaths } from '../paths.ts';

export const GAME_GRAPHICS_ROUTE = '/api/game-graphics/';
const GRAPHICS_FOLDER = 'graphics/';
const GRAPHICS_CACHE_CONTROL = 'no-cache';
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

function moddedFile(modFolders: readonly string[], relativePath: string): string | null {
  for (const modFolder of [...modFolders].reverse()) {
    const filePath = existingFileInside(modFolder, relativePath);
    if (filePath) {
      return filePath;
    }
  }
  return null;
}

function servedFileTag(filePath: string): string {
  const fileStats = fs.statSync(filePath);
  const fileIdentity = `${path.resolve(filePath)}|${fileStats.size}|${fileStats.mtimeMs}`;
  return `"${crypto.createHash('sha1').update(fileIdentity).digest('hex').slice(0, 20)}"`;
}

export function registerGameGraphicsRoutes(app: FastifyInstance, paths: ProjectPaths, moddedFolders: () => readonly string[]): void {
  app.get<{ Params: { '*': string }; Querystring: { content?: string } }>(`${GAME_GRAPHICS_ROUTE}*`, async (request, reply) => {
    const relativePath = gameGraphicsPath(decodeURIComponent(request.params['*'] ?? ''));
    const modFolders = request.query.content === 'modded' ? moddedFolders() : [];
    const filePath = relativePath
      ? existingProjectFile(paths, relativePath) ?? moddedFile(modFolders, relativePath) ?? existingVanillaFile(paths, relativePath)
      : null;
    if (!relativePath || !filePath) {
      return reply.code(404).send({ ok: false, message: 'Not found.' });
    }
    const fileTag = servedFileTag(filePath);
    reply.header('cache-control', GRAPHICS_CACHE_CONTROL);
    reply.header('etag', fileTag);
    if (request.headers['if-none-match'] === fileTag) {
      return reply.code(304).send();
    }
    reply.header('content-type', GRAPHICS_CONTENT_TYPES[path.extname(relativePath).toLowerCase()]);
    return reply.send(fs.readFileSync(filePath));
  });
}
