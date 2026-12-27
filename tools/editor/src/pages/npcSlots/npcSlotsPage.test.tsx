import { cleanup, fireEvent, screen, waitFor } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it } from 'vitest';
import { findLabelled, getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { readRepositoryFile, startTestServer, type TestServer } from '../../test/testServer.ts';
import { NpcSlotsPage } from './NpcSlotsPage.tsx';

const PLANS_FILE = 'data/config/exiledSector/npc_build_plans.csv';
const SLOTS_FILE = 'data/config/exiledSector/npc_slots.csv';
const PROJECT_FILES = [
  'tools/editor_vocabulary.json',
  PLANS_FILE,
  SLOTS_FILE,
  'data/config/exiledSector/npc_ship_builds.csv',
  'data/config/exiledSector/npc_elite_plans.csv',
];
const SIEGE_LINE = 'hegemony_siege_line';

let server: TestServer | undefined;

beforeEach(() => {
  server = startTestServer(PROJECT_FILES);
});

afterEach(async () => {
  cleanup();
  await server?.close();
});

describe('NPC slots page', () => {
  it('places a library slot into an archetype with its share, removes another and saves only the placements', async () => {
    renderWithProviders(<NpcSlotsPage />);
    await findLabelled(`Archetype ${SIEGE_LINE}`);
    expect(getLabelled('picket archetypes').textContent).not.toBe('In no archetype');
    expect(getLabelled(`${SIEGE_LINE} share total`).textContent).toBe('Shares 60% to 125%');

    fireEvent.click(getLabelled(`Add slot to ${SIEGE_LINE}`));
    fireEvent.click(await screen.findByRole('option', { name: 'Picket' }));
    fireEvent.change(await findLabelled(`${SIEGE_LINE} picket max share`), { target: { value: '10' } });
    fireEvent.change(getLabelled(`${SIEGE_LINE} picket min share`), { target: { value: '5' } });
    fireEvent.click(getLabelled(`Remove he_breaker from ${SIEGE_LINE}`));

    expect(queryLabelled(`Placement ${SIEGE_LINE} he_breaker`)).toBeNull();
    expect(getLabelled(`${SIEGE_LINE} share total`).textContent).toBe('Shares 50% to 105%');
    fireEvent.click(screen.getByRole('button', { name: 'Save to project' }));
    const saveAnyway = await screen.findByRole('button', { name: 'Save anyway' }).catch(() => null);
    if (saveAnyway) {
      fireEvent.click(saveAnyway);
    }
    await waitFor(() => expect(screen.getByText('Saved')).toBeTruthy());

    const savedPlans = server?.readProjectFile(PLANS_FILE) ?? '';
    expect(savedPlans).toContain(`${SIEGE_LINE},picket,0.05-0.1,`);
    expect(savedPlans).not.toContain(`${SIEGE_LINE},he_breaker,`);
    expect(server?.readProjectFile(SLOTS_FILE)).toBe(readRepositoryFile(SLOTS_FILE));
  }, 60000);
});
