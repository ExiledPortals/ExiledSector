import { fireEvent, screen, waitFor } from '@testing-library/react';
import fs from 'node:fs';
import path from 'node:path';
import { afterAll, beforeAll, describe, expect, it, vi } from 'vitest';
import { renderWithProviders } from '../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../test/testServer.ts';
import { atlasIconDestination, shipTreeIconDestination } from './imageFolders.ts';
import { ImagePickButton } from './ImagePickButton.tsx';

const SOURCE_ICON = 'graphics/exiledSector/campaign/abilities/outer_reach_atlas.png';
const CIRCULAR_ICON = 'art/unused/circular/rat_grid_splice.png';
const UNUSED_ART_ICON = 'art/unused/spare_icon.png';

let server: TestServer;

function placeCopy(relativePath: string): void {
  const target = path.join(server.projectRoot, relativePath);
  fs.mkdirSync(path.dirname(target), { recursive: true });
  fs.copyFileSync(path.join(server.projectRoot, SOURCE_ICON), target);
}

function projectFileExists(relativePath: string): boolean {
  return fs.existsSync(path.join(server.projectRoot, relativePath));
}

beforeAll(() => {
  server = startTestServer([SOURCE_ICON]);
  placeCopy(CIRCULAR_ICON);
  placeCopy(UNUSED_ART_ICON);
});

afterAll(async () => {
  await server.close();
});

describe('image pick button', () => {
  it('moves unshipped art into the Atlas Tree folder under the type id, keeping its mod prefix', async () => {
    const onPicked = vi.fn();
    renderWithProviders(<ImagePickButton destination={atlasIconDestination('travel_catalysts')} onPicked={onPicked} />);
    fireEvent.click(screen.getByRole('button', { name: 'Select image' }));
    fireEvent.click(await screen.findByTitle(CIRCULAR_ICON));

    const placed = 'graphics/exiledSector/tree/atlas/rat_travel_catalysts.png';
    await waitFor(() => expect(onPicked).toHaveBeenCalledWith(placed));
    expect(projectFileExists(placed)).toBe(true);
    expect(projectFileExists(CIRCULAR_ICON)).toBe(false);
  });

  it('moves unshipped art into the ship tree folder under the type id and leaves shipped images where they are', async () => {
    const onPicked = vi.fn();
    renderWithProviders(<ImagePickButton destination={shipTreeIconDestination('heavy_armor')} onPicked={onPicked} />);
    fireEvent.click(screen.getByRole('button', { name: 'Select image' }));
    fireEvent.click(await screen.findByTitle(UNUSED_ART_ICON));

    await waitFor(() => expect(onPicked).toHaveBeenCalledWith('graphics/exiledSector/tree/base/heavy_armor.png'));
    expect(projectFileExists(UNUSED_ART_ICON)).toBe(false);

    fireEvent.click(screen.getByRole('button', { name: 'Select image' }));
    fireEvent.click(await screen.findByTitle(SOURCE_ICON));
    await waitFor(() => expect(onPicked).toHaveBeenLastCalledWith(SOURCE_ICON));
    expect(projectFileExists(SOURCE_ICON)).toBe(true);
  });
});
