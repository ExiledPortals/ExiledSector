import fs from 'node:fs';
import os from 'node:os';
import path from 'node:path';
import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { getLabelled } from '../test/labelledQueries.ts';
import { renderWithProviders } from '../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../test/testServer.ts';
import { GameInstallPicker } from './GameInstallPicker.tsx';

interface SentRequest {
  method: string;
  url: string;
  body: unknown;
}

let server: TestServer;
let installsDir: string;
let settingsFile: string;
let sentRequests: SentRequest[];

function writeFile(root: string, relativePath: string, content: string): void {
  fs.mkdirSync(path.dirname(path.join(root, relativePath)), { recursive: true });
  fs.writeFileSync(path.join(root, relativePath), content);
}

function writeInstall(installDir: string, enabledModIds: string[]): void {
  writeFile(installDir, 'starsector-core/data/hulls/ship_data.csv', 'name,id\n');
  writeFile(installDir, 'starsector-core/data/weapons/weapon_data.csv', 'name,id\n');
  writeFile(installDir, 'mods/enabled_mods.json', JSON.stringify({ enabledMods: enabledModIds }));
}

beforeEach(() => {
  installsDir = fs.mkdtempSync(path.join(os.tmpdir(), 'editor-installs-'));
  settingsFile = path.join(installsDir, 'editor-settings.local.json');
  server = startTestServer([], { settingsFile });
  sentRequests = [];
  const serverFetch = globalThis.fetch;
  vi.stubGlobal('fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    sentRequests.push({ method: init?.method ?? 'GET', url: String(input), body: typeof init?.body === 'string' ? JSON.parse(init.body) : null });
    return serverFetch(input, init);
  });
});

afterEach(async () => {
  cleanup();
  await server.close();
  fs.rmSync(installsDir, { recursive: true, force: true });
});

async function openDialog(): Promise<HTMLInputElement> {
  const button = await screen.findByRole('button', { name: 'Starsector install' });
  await waitFor(() => expect(button).toHaveProperty('disabled', false));
  fireEvent.click(button);
  return (await screen.findByLabelText('Install folder')) as HTMLInputElement;
}

function enterFolder(input: HTMLInputElement, folder: string): void {
  fireEvent.change(input, { target: { value: folder } });
}

describe('Starsector install picker', () => {
  it('says when the default folders hold no game data and why an entered folder is not an install', async () => {
    const reloadPage = vi.fn();
    renderWithProviders(<GameInstallPicker reloadPage={reloadPage} />);
    const status = await screen.findByTestId('game-install-status');
    await waitFor(() => expect(status.textContent).toBe('No game data found'));

    const input = await openDialog();
    expect(getLabelled('Install report').textContent).toContain(`There is no Starsector game data in ${path.join(server.projectRoot, 'vanilla-core', 'data')}`);
    enterFolder(input, 'Starsector');
    fireEvent.click(screen.getByRole('button', { name: 'Check' }));
    await waitFor(() => expect(getLabelled('Install problem').textContent).toBe('Enter the full path of the Starsector folder.'));
    const missing = path.join(installsDir, 'Missing');
    enterFolder(input, missing);
    fireEvent.click(screen.getByRole('button', { name: 'Save' }));
    await waitFor(() => expect(getLabelled('Install problem').textContent).toBe(`There is no folder at ${missing}.`));

    expect(sentRequests.filter((request) => request.method === 'PUT')).toEqual([]);
    expect(fs.existsSync(settingsFile)).toBe(false);
    expect(reloadPage).not.toHaveBeenCalled();
  });

  it('checks an install, then saves it, restarts the helpers on it and reloads the page', async () => {
    const chosenInstall = path.join(installsDir, 'My Starsector');
    writeInstall(chosenInstall, ['lazylib', 'some_faction']);
    const restartForInstall = vi.spyOn(server.describe, 'restartForInstall');
    const reloadPage = vi.fn();
    renderWithProviders(<GameInstallPicker reloadPage={reloadPage} />);
    const input = await openDialog();

    enterFolder(input, chosenInstall);
    fireEvent.click(screen.getByRole('button', { name: 'Check' }));

    await waitFor(() => expect(getLabelled('Install report').textContent).toContain('Enabled mods: 2'));
    expect(getLabelled('Install report').textContent).toContain(`Game data: ${path.join(chosenInstall, 'starsector-core', 'data')}`);
    expect(getLabelled('Install report').textContent).toContain(`Mods folder: ${path.join(chosenInstall, 'mods')}`);
    expect(restartForInstall).not.toHaveBeenCalled();

    fireEvent.click(screen.getByRole('button', { name: 'Save' }));

    await waitFor(() => expect(reloadPage).toHaveBeenCalledTimes(1));
    expect(sentRequests.filter((request) => request.method !== 'GET')).toEqual([
      { method: 'POST', url: '/api/game-install/check', body: { folder: chosenInstall } },
      { method: 'POST', url: '/api/game-install/check', body: { folder: chosenInstall } },
      { method: 'PUT', url: '/api/game-install', body: { folder: chosenInstall } },
    ]);
    expect(restartForInstall).toHaveBeenCalledTimes(1);
    expect(JSON.parse(fs.readFileSync(settingsFile, 'utf8'))).toEqual({ starsectorInstall: chosenInstall });

    cleanup();
    renderWithProviders(<GameInstallPicker reloadPage={reloadPage} />);
    const status = await screen.findByTestId('game-install-status');
    await waitFor(() => expect(status.textContent).toBe('My Starsector, 2 mods enabled'));
  });
});
