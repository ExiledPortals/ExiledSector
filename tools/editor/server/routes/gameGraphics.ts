import type { FastifyInstance } from 'fastify';
import fs from 'node:fs';
import path from 'node:path';
import { existingProjectFile, existingVanillaFile, type ProjectPaths } from '../paths.ts';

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

export function registerGameGraphicsRoutes(app: FastifyInstance, paths: ProjectPaths): void {
  app.get<{ Params: { '*': string } }>(`${GAME_GRAPHICS_ROUTE}*`, async (request, reply) => {
    const relativePath = gameGraphicsPath(decodeURIComponent(request.params['*'] ?? ''));
    const filePath = relativePath ? existingProjectFile(paths, relativePath) ?? existingVanillaFile(paths, relativePath) : null;
    if (!relativePath || !filePath) {
      return reply.code(404).send({ ok: false, message: 'Not found.' });
    }
    reply.header('content-type', GRAPHICS_CONTENT_TYPES[path.extname(relativePath).toLowerCase()]);
    reply.header('cache-control', GRAPHICS_CACHE_CONTROL);
    return reply.send(fs.readFileSync(filePath));
  });
}
