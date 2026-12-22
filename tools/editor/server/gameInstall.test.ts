import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import type { FastifyInstance } from 'fastify';
import { PNG } from 'pngjs';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { createEditorServer } from './app.ts';
import { DescribeService } from './describe.ts';
import { ENABLED_MODS_FILE, findGameInstall, reportInstall } from './gameInstall.ts';
import type { ProjectPaths } from './paths.ts';
import { EDITOR_HEADERS, TEST_PORT, writeTestFile } from './testSupport.ts';

let tempDir: string;
let app: FastifyInstance | null = null;

function writeGameData(coreDir: string): void {
  writeTestFile(coreDir, 'data/hulls/ship_data.csv', 'name,id\n');
  writeTestFile(coreDir, 'data/weapons/weapon_data.csv', 'name,id\n');
}

function writePng(root: string, relativePath: string, red: number): void {
  const image = new PNG({ width: 1, height: 1 });
  image.data.set([red, 0, 0, 255], 0);
  writeTestFile(root, relativePath, PNG.sync.write(image));
}

function message(folder: string): string {
  const search = findGameInstall(folder);
  return search.ok ? 'found' : search.message;
}

beforeEach(() => {
  tempDir = fs.mkdtempSync(path.join(os.tmpdir(), 'editor-install-'));
});

afterEach(async () => {
  await app?.close();
  app = null;
  fs.rmSync(tempDir, { recursive: true, force: true });
});

describe('finding a Starsector install', () => {
  it('finds the game data and mods folder of the Windows, Linux and macOS layouts', () => {
    const windowsInstall = path.join(tempDir, 'Starsector');
    const windowsCore = path.join(windowsInstall, 'starsector-core');
    writeGameData(windowsCore);
    const linuxInstall = path.join(tempDir, 'starsector-linux');
    writeGameData(linuxInstall);
    const applications = path.join(tempDir, 'Applications');
    const macApp = path.join(applications, 'Starsector.app');
    const macCore = path.join(macApp, 'Contents', 'Resources', 'Java');
    writeGameData(macCore);
    const windows = { ok: true, install: { coreDir: windowsCore, modsDir: path.join(windowsInstall, 'mods') } };
    const mac = { ok: true, install: { coreDir: macCore, modsDir: path.join(macApp, 'mods') } };

    expect(findGameInstall(windowsInstall)).toEqual(windows);
    expect(findGameInstall(windowsCore)).toEqual(windows);
    expect(findGameInstall(`  "${windowsInstall}${path.sep}"  `)).toEqual(windows);
    expect(findGameInstall(linuxInstall)).toEqual({ ok: true, install: { coreDir: linuxInstall, modsDir: path.join(linuxInstall, 'mods') } });
    expect(findGameInstall(macApp)).toEqual(mac);
    expect(findGameInstall(applications)).toEqual(mac);
    expect(findGameInstall(macCore)).toEqual(mac);
  });

  it('says why a folder is not a Starsector install', () => {
    const modFolder = path.join(tempDir, 'Some Mod');
    writeGameData(modFolder);
    writeTestFile(modFolder, 'mod_info.json', '{"id": "some_mod"}');
    const looseFile = writeTestFile(tempDir, 'notes.txt', 'text');
    const emptyFolder = path.join(tempDir, 'Empty');
    fs.mkdirSync(emptyFolder);

    expect(message('Starsector')).toBe('Enter the full path of the Starsector folder.');
    expect(message('')).toBe('Enter the full path of the Starsector folder.');
    expect(message(path.join(tempDir, 'Missing'))).toBe(`There is no folder at ${path.join(tempDir, 'Missing')}.`);
    expect(message(looseFile)).toBe(`${looseFile} is a file, not a folder.`);
    expect(message(modFolder)).toBe(`${modFolder} is a mod folder. Choose the Starsector install instead.`);
    expect(message(emptyFolder)).toContain(`${emptyFolder} is not a Starsector install: found no game data in starsector-core/data (Windows), data (Linux)`);
  });

  it('counts the enabled mods or says why Modded loads none', () => {
    const coreDir = path.join(tempDir, 'starsector-core');
    const modsDir = path.join(tempDir, 'mods');
    const install = { coreDir, modsDir };

    expect(reportInstall(install)).toEqual({
      dataDir: path.join(coreDir, 'data'),
      modsDir,
      gameDataFound: false,
      enabledModCount: null,
      problems: [
        `There is no Starsector game data in ${path.join(coreDir, 'data')}. Choose the install the editor should read.`,
        `There is no mods folder at ${modsDir}, so Modded loads no mods.`,
      ],
    });
    writeGameData(coreDir);
    fs.mkdirSync(modsDir);
    expect(reportInstall(install).problems).toEqual([`${modsDir} has no ${ENABLED_MODS_FILE}, so Modded loads no mods. Enable mods in the game launcher first.`]);
    writeTestFile(modsDir, ENABLED_MODS_FILE, '{ # written by the launcher\n  "enabledMods": ["lazylib", "graphicslib", "",],\n}');
    expect(reportInstall(install)).toMatchObject({ gameDataFound: true, enabledModCount: 2, problems: [] });
    writeTestFile(modsDir, ENABLED_MODS_FILE, '{ broken');
    expect(reportInstall(install)).toMatchObject({ enabledModCount: null, problems: [`${path.join(modsDir, ENABLED_MODS_FILE)} could not be read.`] });
  });
});

describe('Starsector install setting', () => {
  let paths: ProjectPaths;
  let describeService: DescribeService;
  let settingsFile: string;
  let defaultCore: string;
  let chosenInstall: string;
  let chosenCore: string;

  beforeEach(() => {
    const projectRoot = path.join(tempDir, 'project');
    fs.mkdirSync(projectRoot);
    defaultCore = path.join(tempDir, 'default-core');
    writeGameData(defaultCore);
    writePng(defaultCore, 'graphics/ships/hull.png', 1);
    chosenInstall = path.join(tempDir, 'Chosen Starsector');
    chosenCore = path.join(chosenInstall, 'starsector-core');
    writeGameData(chosenCore);
    writePng(chosenCore, 'graphics/ships/hull.png', 2);
    writeTestFile(chosenInstall, `mods/${ENABLED_MODS_FILE}`, '{"enabledMods": ["lazylib", "some_faction", "weapon_pack"]}');
    paths = { projectRoot, vanillaCoreDir: defaultCore, modsDir: path.join(tempDir, 'default-mods') };
    describeService = new DescribeService(paths, { javaHome: null, maven: null }, Date.now, path.join(tempDir, 'tooltip-code'));
    settingsFile = path.join(tempDir, 'editor-settings.local.json');
  });

  function startServer(): FastifyInstance {
    app = createEditorServer({ paths, port: TEST_PORT, describe: describeService, settingsFile });
    return app;
  }

  async function hullRed(server: FastifyInstance): Promise<number> {
    return PNG.sync.read((await server.inject({ method: 'GET', url: '/api/game-graphics/graphics/ships/hull.png' })).rawPayload).data[0];
  }

  function savedSetting(): unknown {
    return JSON.parse(fs.readFileSync(settingsFile, 'utf8'));
  }

  it('checks a folder without using it, then saves it, restarts the helpers and serves its graphics, and goes back to the defaults', async () => {
    const server = startServer();
    const restartForInstall = vi.spyOn(describeService, 'restartForInstall');
    const put = (folder: string, headers: Record<string, string> = EDITOR_HEADERS) =>
      server.inject({ method: 'PUT', url: '/api/game-install', headers, payload: { folder } });

    expect((await server.inject({ method: 'GET', url: '/api/game-install' })).json()).toMatchObject({
      ok: true,
      chosenFolder: null,
      dataDir: path.join(defaultCore, 'data'),
      gameDataFound: true,
      enabledModCount: null,
    });
    const checked = await server.inject({ method: 'POST', url: '/api/game-install/check', headers: EDITOR_HEADERS, payload: { folder: chosenInstall } });
    expect(checked.json()).toMatchObject({ ok: true, dataDir: path.join(chosenCore, 'data'), modsDir: path.join(chosenInstall, 'mods'), enabledModCount: 3 });
    expect(fs.existsSync(settingsFile)).toBe(false);
    expect(paths.vanillaCoreDir).toBe(defaultCore);
    expect((await put(chosenInstall, { host: `localhost:${TEST_PORT}` })).statusCode).toBe(403);
    const refused = await put(path.join(tempDir, 'Missing'));
    expect(refused.statusCode).toBe(400);
    expect(refused.json().message).toContain('There is no folder at');
    expect(restartForInstall).not.toHaveBeenCalled();
    expect(await hullRed(server)).toBe(1);

    const saved = await put(chosenInstall);

    expect(saved.json()).toMatchObject({ ok: true, chosenFolder: chosenInstall, dataDir: path.join(chosenCore, 'data'), enabledModCount: 3, problems: [] });
    expect(savedSetting()).toEqual({ starsectorInstall: chosenInstall });
    expect(paths).toMatchObject({ vanillaCoreDir: chosenCore, modsDir: path.join(chosenInstall, 'mods') });
    expect(restartForInstall).toHaveBeenCalledTimes(1);
    expect(await hullRed(server)).toBe(2);
    await put(chosenInstall);
    expect(restartForInstall).toHaveBeenCalledTimes(1);

    const backToDefault = await put('');

    expect(backToDefault.json()).toMatchObject({ chosenFolder: null, dataDir: path.join(defaultCore, 'data') });
    expect(savedSetting()).toEqual({ starsectorInstall: null });
    expect(restartForInstall).toHaveBeenCalledTimes(2);
    expect(await hullRed(server)).toBe(1);
  });

  it('starts on the saved install, and on the default folders with the reason when the saved one is gone', async () => {
    fs.writeFileSync(settingsFile, JSON.stringify({ starsectorInstall: chosenInstall }));
    startServer();
    expect(paths.vanillaCoreDir).toBe(chosenCore);
    await app?.close();

    paths.vanillaCoreDir = defaultCore;
    paths.modsDir = path.join(tempDir, 'default-mods');
    fs.rmSync(chosenInstall, { recursive: true });
    const server = startServer();
    const view = (await server.inject({ method: 'GET', url: '/api/game-install' })).json();

    expect(paths.vanillaCoreDir).toBe(defaultCore);
    expect(view.chosenFolder).toBe(chosenInstall);
    expect(view.problems[0]).toBe(
      `The saved Starsector install is not usable, so the editor uses the default folders. There is no folder at ${chosenInstall}.`,
    );
  });
});
