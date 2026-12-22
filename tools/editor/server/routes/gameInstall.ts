import type { FastifyInstance } from 'fastify';
import type { DescribeService } from '../describe.ts';
import { readEditorSettings, writeEditorSettings } from '../editorSettings.ts';
import { cleanFolderText, findGameInstall, reportInstall, type GameInstall, type InstallReport, type InstallSearch } from '../gameInstall.ts';
import type { ProjectPaths } from '../paths.ts';

export const GAME_INSTALL_ROUTE = '/api/game-install';

export interface GameInstallRouteOptions {
  paths: ProjectPaths;
  describe: DescribeService;
  settingsFile: string | null;
}

interface GameInstallView extends InstallReport {
  ok: true;
  chosenFolder: string | null;
}

function requestedFolder(body: { folder?: unknown } | undefined): string | null {
  const folderText = typeof body?.folder === 'string' ? cleanFolderText(body.folder) : '';
  return folderText === '' ? null : folderText;
}

export function registerGameInstallRoutes(app: FastifyInstance, options: GameInstallRouteOptions): void {
  const { paths, describe, settingsFile } = options;
  const fallbackInstall: GameInstall = { coreDir: paths.vanillaCoreDir, modsDir: paths.modsDir };
  let chosenFolder = readEditorSettings(settingsFile).starsectorInstall;
  let savedProblem: string | null = null;

  const useInstall = (install: GameInstall) => {
    paths.vanillaCoreDir = install.coreDir;
    paths.modsDir = install.modsDir;
  };

  if (chosenFolder) {
    const search = findGameInstall(chosenFolder);
    if (search.ok) {
      useInstall(search.install);
    } else {
      savedProblem = `The saved Starsector install is not usable, so the editor uses the default folders. ${search.message}`;
    }
  }

  const view = (): GameInstallView => {
    const report = reportInstall({ coreDir: paths.vanillaCoreDir, modsDir: paths.modsDir });
    return { ok: true, chosenFolder, ...report, problems: savedProblem ? [savedProblem, ...report.problems] : report.problems };
  };

  const installFor = (folder: string | null): InstallSearch => (folder === null ? { ok: true, install: fallbackInstall } : findGameInstall(folder));

  app.get(GAME_INSTALL_ROUTE, async () => view());

  app.post<{ Body: { folder?: unknown } }>(`${GAME_INSTALL_ROUTE}/check`, async (request, reply) => {
    const folder = requestedFolder(request.body);
    const search = installFor(folder);
    if (!search.ok) {
      return reply.code(400).send({ ok: false, message: search.message });
    }
    return { ok: true, chosenFolder: folder, ...reportInstall(search.install) };
  });

  app.put<{ Body: { folder?: unknown } }>(GAME_INSTALL_ROUTE, async (request, reply) => {
    const folder = requestedFolder(request.body);
    const search = installFor(folder);
    if (!search.ok) {
      return reply.code(400).send({ ok: false, message: search.message });
    }
    const install = search.install;
    try {
      writeEditorSettings(settingsFile, { starsectorInstall: folder });
    } catch (error) {
      return reply.code(500).send({ ok: false, message: `The setting could not be saved: ${(error as Error).message}` });
    }
    chosenFolder = folder;
    savedProblem = null;
    if (install.coreDir !== paths.vanillaCoreDir || install.modsDir !== paths.modsDir) {
      useInstall(install);
      describe.restartForInstall();
    }
    return view();
  });
}
