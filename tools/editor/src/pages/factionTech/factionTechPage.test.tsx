import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { findLabelled, getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../../test/testServer.ts';
import { FactionTechPage } from './FactionTechPage.tsx';
import type { FactionTech } from './model/factionTech.ts';

const OVERRIDES_FILE = 'data/config/exiledSector/npc_faction_tech.csv';
const OVERRIDES_CSV = 'faction,market,tech,note\r\nhegemony,yes,,\r\nlions_guard,yes,,\r\ntritachyon,yes,,\r\nindependent,yes,,\r\nremnant,,,automated\r\n';
const REACH = 20;

const FACTIONS: FactionTech[] = [
  { id: 'hegemony', name: 'Hegemony', hulls: 30, shares: { low_tech: 0.77, midline: 0.15, high_tech: 0.08 }, derived: 15.4, automated: false, nexerelin: false },
  { id: 'lions_guard', name: "Lion's Guard", hulls: 9, shares: { low_tech: 0, midline: 1, high_tech: 0 }, derived: 50, automated: false, nexerelin: false },
  { id: 'tritachyon', name: 'Tri-Tachyon', hulls: 25, shares: { low_tech: 0, midline: 0.08, high_tech: 0.92 }, derived: 96, automated: false, nexerelin: false },
  { id: 'independent', name: 'Independent', hulls: 0, shares: {}, derived: null, automated: false, nexerelin: false },
  { id: 'remnant', name: 'Remnants', hulls: 8, shares: { low_tech: 0, midline: 0, high_tech: 1 }, derived: 100, automated: true, nexerelin: false },
  { id: 'neutral', name: 'Neutral', hulls: 0, shares: {}, derived: null, automated: false, nexerelin: false },
  { id: 'iron_legion', name: 'Iron Legion', hulls: 12, shares: { low_tech: 0.5, midline: 0.5, high_tech: 0 }, derived: 25, automated: false, nexerelin: true, mod: 'Iron Mod' },
  { id: 'iron_raiders', name: 'Iron Raiders', hulls: 6, shares: { low_tech: 1, midline: 0, high_tech: 0 }, derived: 0, automated: false, nexerelin: false, mod: 'Iron Mod' },
];

let server: TestServer | undefined;
const techRequests: Record<string, unknown>[] = [];
let techFails = false;

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), { status: 200, headers: { 'content-type': 'application/json' } });
}

beforeEach(() => {
  const testServer = startTestServer([OVERRIDES_FILE]);
  testServer.writeProjectFile(OVERRIDES_FILE, OVERRIDES_CSV);
  server = testServer;
  techFails = false;
  techRequests.length = 0;
  const serverFetch = globalThis.fetch;
  vi.stubGlobal('fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    if (String(input) !== '/api/describe') {
      return serverFetch(input, init);
    }
    const request = JSON.parse(String(init?.body)) as { factionTech?: Record<string, unknown> };
    if (request.factionTech) {
      techRequests.push(request.factionTech);
      if (techFails) {
        return jsonResponse({ error: 'The factions could not be read' });
      }
      const factions = request.factionTech.content === 'modded' ? FACTIONS : FACTIONS.filter((faction) => faction.mod === undefined);
      return jsonResponse({ content: request.factionTech.content, reach: REACH, factions });
    }
    return jsonResponse({ content: 'modded', mods: [], addedDependencies: [], missing: [], skipped: [], factions: [] });
  });
});

afterEach(async () => {
  cleanup();
  await server?.close();
  server = undefined;
});

async function openPage(): Promise<HTMLElement> {
  renderWithProviders(<FactionTechPage />);
  return findLabelled('Tech line');
}

function saveAndExpect(fileText: string): Promise<void> {
  fireEvent.click(screen.getByRole('button', { name: 'Save to project' }));
  return waitFor(() => expect(server?.readProjectFile(OVERRIDES_FILE)).toBe(fileText));
}

describe('Faction tech page', () => {
  it('places the market factions and the automated ones on the tech line and leaves every other faction off it', async () => {
    const line = await openPage();

    expect(techRequests[0]).toEqual({ content: 'modded' });
    for (const factionId of ['hegemony', 'tritachyon', 'remnant', 'iron_legion']) {
      expect(getLabelled(`Place ${factionId}`, line)).toBeTruthy();
    }
    for (const factionId of ['iron_raiders', 'neutral']) {
      expect(queryLabelled(`Place ${factionId}`, line)).toBeNull();
      expect(queryLabelled(`Faction ${factionId}`)).toBeNull();
    }
    expect(getLabelled('Factions without combat hulls').textContent).toBe('No combat hulls: Independent');
    expect(getLabelled('Place hegemony', line).getAttribute('title')).toBe('Hegemony (hegemony): 15');
    expect(getLabelled('hegemony low_tech share').textContent).toBe('77%');
    expect(getLabelled('hegemony market')).toHaveProperty('value', 'yes');
    expect(getLabelled('iron_legion market')).toHaveProperty('value', 'derived');
    expect(within(getLabelled('iron_legion market')).getByText('Derived: yes')).toBeTruthy();
    expect(getLabelled('Faction iron_legion').textContent).toContain('Iron Mod');
    expect(getLabelled('Faction hegemony').textContent).toContain('Vanilla');
    expect(getLabelled('Faction remnant').textContent).toContain('Automated');

    fireEvent.click(screen.getByRole('switch', { name: 'Every faction' }));
    expect(getLabelled('Faction iron_raiders')).toBeTruthy();
    expect(queryLabelled('Place iron_raiders', line)).toBeNull();

    fireEvent.change(getLabelled('Faction search'), { target: { value: 'iron' } });
    expect(queryLabelled('Place hegemony', line)).toBeNull();
    expect(getLabelled('Place iron_legion', line)).toBeTruthy();
    expect(queryLabelled('Faction hegemony')).toBeNull();
  }, 60000);

  it('marks a faction as a market faction to put it on the line, moves it with an override and clears both back out of the file', async () => {
    const line = await openPage();

    fireEvent.click(screen.getByRole('switch', { name: 'Every faction' }));
    fireEvent.change(getLabelled('iron_raiders market'), { target: { value: 'yes' } });
    fireEvent.click(getLabelled('Place iron_raiders', line));
    await waitFor(() => expect(document.activeElement).toBe(getLabelled('iron_raiders override')));
    fireEvent.change(getLabelled('iron_raiders override'), { target: { value: '65' } });
    expect(getLabelled('iron_raiders tech').textContent).toBe('65');
    expect(getLabelled('Place iron_raiders', line).getAttribute('title')).toBe('Iron Raiders (iron_raiders): 65');
    await saveAndExpect(`${OVERRIDES_CSV}iron_raiders,yes,65,\r\n`);

    fireEvent.change(getLabelled('iron_raiders override'), { target: { value: '' } });
    fireEvent.change(getLabelled('iron_raiders market'), { target: { value: 'derived' } });
    expect(queryLabelled('Place iron_raiders', line)).toBeNull();
    await saveAndExpect(OVERRIDES_CSV);
  }, 60000);

  it('keeps the row of an unloaded faction in sight and in place while its override is cleared and typed again', async () => {
    const fileText = OVERRIDES_CSV.replace('lions_guard,yes,,', 'gone_faction,,40,');
    server?.writeProjectFile(OVERRIDES_FILE, fileText);
    await openPage();
    fireEvent.click(screen.getByRole('switch', { name: 'Every faction' }));

    fireEvent.change(getLabelled('gone_faction override'), { target: { value: '' } });
    expect(getLabelled('Faction gone_faction')).toBeTruthy();
    fireEvent.change(getLabelled('gone_faction override'), { target: { value: '45' } });
    await saveAndExpect(fileText.replace('40', '45'));
  }, 60000);

  it('offers to ask again when the factions could not be read', async () => {
    techFails = true;
    renderWithProviders(<FactionTechPage />);
    fireEvent.click(await screen.findByRole('button', { name: 'Retry' }));
    await waitFor(() => expect(techRequests).toHaveLength(2));
    techFails = false;
    fireEvent.click(await screen.findByRole('button', { name: 'Retry' }));
    expect(await findLabelled('Tech line')).toBeTruthy();
  }, 60000);

  it('takes a faction Nexerelin lists off the line when it is marked as no market faction', async () => {
    const line = await openPage();

    fireEvent.change(getLabelled('iron_legion market'), { target: { value: 'no' } });

    expect(queryLabelled('Place iron_legion', line)).toBeNull();
    await saveAndExpect(`${OVERRIDES_CSV}iron_legion,no,,\r\n`);
  }, 60000);

  it('shows the vanilla factions alone under Vanilla', async () => {
    await openPage();

    fireEvent.click(within(getLabelled('Sample content')).getByText('Vanilla'));
    await waitFor(() => expect(techRequests.at(-1)).toEqual({ content: 'vanilla' }));
    await waitFor(() => expect(queryLabelled('Place iron_legion')).toBeNull());
    expect(getLabelled('Place hegemony')).toBeTruthy();
  }, 60000);
});
