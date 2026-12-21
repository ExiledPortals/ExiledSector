import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { commitInput, findLabelled, getLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../../test/testServer.ts';
import type { BuildPlanFacts, PlanFactsRequest } from './model/facts.ts';
import { NpcPlansPage } from './NpcPlansPage.tsx';

const LOAD_TIMEOUT = { timeout: 30000 };
const PLANS_FILE = 'data/config/exiledSector/npc_build_plans.csv';
const PROJECT_FILES = [
  'tools/editor_vocabulary.json',
  PLANS_FILE,
  'data/config/exiledSector/npc_roles.csv',
  'data/config/exiledSector/npc_jobs.csv',
  'data/config/exiledSector/npc_fleet_themes.csv',
];
const UNFIT_SLOT = 'phase_support';
const EDITED_ROW =
  'hegemony_default,ballistic_line,destroyer; cruiser,0.25-0.5,ballistic,missile,mid,bastion,line,ballistic,missile,ballistic,ballistic:1.5; armour:1.5; hull:1,ballistic_mastery:1.5; impact_mitigation:1.5; damage_control:1,,,';

let server: TestServer | undefined;

function stubFacts(plans: PlanFactsRequest[]): BuildPlanFacts {
  const groupIds = (group: string) => (group === 'strikecraft' ? ['talon_wing'] : group === 'missile' ? ['harpoon'] : ['hellbore']);
  return {
    factions: ['hegemony', 'tritachyon', 'luddic_church', 'luddic_path', 'sindrian_diktat', 'lions_guard', 'persean', 'pirates', 'independent', 'remnant', 'omega', 'derelict'],
    hulls: {
      onslaught: {
        name: 'Onslaught',
        size: 'CAPITAL_SHIP',
        bays: 0,
        shield: 'FRONT',
        phase: false,
        slots: [{ type: 'BALLISTIC', size: 'LARGE', count: 3 }],
        builtInWeapons: ['tpc'],
        builtInWings: [],
        groupShares: { ballistic: 0.7 },
      },
    },
    weapons: {
      hellbore: { name: 'Hellbore Cannon', group: 'ballistic', type: 'BALLISTIC', size: 'LARGE', range: 900, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      harpoon: { name: 'Harpoon MRM', group: 'missile', type: 'MISSILE', size: 'SMALL', range: 2500, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      tpc: { name: 'Thermal Pulse Cannon', group: 'non_beam_energy', type: 'ENERGY', size: 'LARGE', range: 600, damageType: 'ENERGY', pointDefense: false },
    },
    wings: { talon_wing: { name: 'Talon', role: 'INTERCEPTOR', range: 4000 } },
    plans: Object.fromEntries(
      plans.map((plan) => [
        plan.id,
        {
          knownHulls: ['onslaught'],
          slots: Object.fromEntries(
            plan.slots.map((slot) => [
              slot.id,
              {
                hulls: slot.id === UNFIT_SLOT ? [] : ['onslaught'],
                groups: Object.fromEntries(
                  [slot.main, ...slot.complement.split(';').map((group) => group.trim())].filter((group) => group !== '').map((group) => [group, groupIds(group)]),
                ),
              },
            ]),
          ),
        },
      ]),
    ),
  };
}

beforeEach(() => {
  server = startTestServer(PROJECT_FILES);
  const serverFetch = globalThis.fetch;
  vi.stubGlobal('fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    if (String(input) === '/api/describe') {
      const { buildPlanFacts } = JSON.parse(String(init?.body)) as { buildPlanFacts: { plans: PlanFactsRequest[] } };
      return new Response(JSON.stringify(stubFacts(buildPlanFacts.plans)), { status: 200, headers: { 'content-type': 'application/json' } });
    }
    return serverFetch(input, init);
  });
});

afterEach(async () => {
  cleanup();
  await server?.close();
  server = undefined;
});

function readPlans(): string {
  if (!server) {
    throw new Error('The project is only open while a test runs');
  }
  return server.readProjectFile(PLANS_FILE);
}

async function openPage(): Promise<HTMLElement> {
  renderWithProviders(<NpcPlansPage />);
  const grid = await screen.findByRole('table', { name: 'Build plans' }, LOAD_TIMEOUT);
  await screen.findByText(/^\d+ warnings$/, undefined, LOAD_TIMEOUT);
  return grid;
}

function planIds(grid: HTMLElement): string[] {
  return within(grid)
    .getAllByRole('row')
    .slice(1)
    .map((row) => within(row).getAllByRole('button')[0].textContent ?? '');
}

async function saveAllowingWarnings() {
  fireEvent.click(screen.getByText('Save to project').closest('button') as HTMLButtonElement);
  await waitFor(() => {
    const saveAnyway = screen.queryByRole('button', { name: 'Save anyway' });
    if (saveAnyway) {
      fireEvent.click(saveAnyway);
    }
    screen.getByText('Saved npc_build_plans.csv');
  }, LOAD_TIMEOUT);
}

async function pick(label: string, optionName: string, container: HTMLElement = document.body) {
  const picker = await findLabelled(label, container);
  fireEvent.click(picker);
  fireEvent.change(picker, { target: { value: optionName } });
  fireEvent.click(await screen.findByRole('option', { name: optionName }, LOAD_TIMEOUT));
}

describe('NPC plans page', () => {
  it('shows a row per plan with a cell per slot and narrows the rows to one faction', async () => {
    const grid = await openPage();

    expect(planIds(grid)).toHaveLength(29);
    const anchorCell = getLabelled('Open hegemony_siege_line artillery_anchor');
    expect(anchorCell.textContent).toContain('30%-50% of DP');
    expect(anchorCell.textContent).toContain('ballistic + missile');
    expect(anchorCell.textContent).toContain('long range - 1 hull');
    await pick('Faction filter', 'tritachyon');
    await waitFor(() => expect(planIds(grid)).toEqual(['tritachyon_phase_ambush', 'tritachyon_pulse_skirmish', 'tritachyon_default']));
  }, 90000);

  it('flags a slot no known hull fits in the grid and in the plan detail with the hulls and weapons of its factions', async () => {
    await openPage();

    expect(getLabelled(`${UNFIT_SLOT} warnings`).textContent).toBe('1');
    fireEvent.click(getLabelled(`Open tritachyon_phase_ambush ${UNFIT_SLOT}`));
    const slotWarnings = await findLabelled('Slot warnings');
    expect(slotWarnings.textContent).toContain('No hull tritachyon knows fits this slot');
    expect(screen.getByText('No hull these factions know fits this slot.')).toBeTruthy();

    fireEvent.click(getLabelled('Open tritachyon_phase_ambush phase_striker'));
    const hulls = await screen.findByRole('table', { name: 'Fitting hulls' });
    expect(within(hulls).getByText('Onslaught')).toBeTruthy();
    expect(within(hulls).getByText('3L ballistic')).toBeTruthy();
    expect(within(hulls).getByText('Thermal Pulse Cannon')).toBeTruthy();
    expect(screen.getByText('Harpoon MRM (S, 2500)')).toBeTruthy();
  }, 90000);

  it('edits a slot from the plan detail and saves only its row', async () => {
    const before = readPlans();
    expect(before).toContain(EDITED_ROW);
    await openPage();

    fireEvent.click(getLabelled('Open hegemony_default ballistic_line'));
    commitInput(await findLabelled('Share'), '0.3-0.45');
    await pick('Range', 'long');
    commitInput(getLabelled('Tree focus 1 weight'), '3');
    commitInput(getLabelled('Safety overrides chance'), '0.25');
    await waitFor(() => expect(getLabelled('Open hegemony_default ballistic_line').textContent).toContain('30%-45% of DP'));
    await saveAllowingWarnings();

    expect(readPlans()).toBe(
      before.replace(
        EDITED_ROW,
        'hegemony_default,ballistic_line,destroyer; cruiser,0.3-0.45,ballistic,missile,long,bastion,line,ballistic,missile,ballistic,ballistic:3; armour:1.5; hull:1,ballistic_mastery:1.5; impact_mitigation:1.5; damage_control:1,0.25,,',
      ),
    );
  }, 90000);

  it('adds, copies and removes plans and slots and saves them', async () => {
    const grid = await openPage();

    fireEvent.click(getLabelled('Copy hegemony_default'));
    await waitFor(() => expect(planIds(grid)).toContain('hegemony_default_copy'));
    fireEvent.click(screen.getByText('Add plan'));
    const planWarnings = await findLabelled('Plan warnings');
    expect(planWarnings.textContent).toContain('new_plan is neither a theme in npc_fleet_themes.csv nor <faction>_default');
    fireEvent.click(screen.getByLabelText('Copy slot'));
    await findLabelled('Open new_plan main_copy');
    commitInput(getLabelled('Plan id'), 'pirates_default_copy');
    fireEvent.click(screen.getByText('All plans'));
    const reopenedGrid = await screen.findByRole('table', { name: 'Build plans' });
    fireEvent.click(getLabelled('Remove hegemony_default_copy'));
    await waitFor(() => expect(planIds(reopenedGrid)).not.toContain('hegemony_default_copy'));
    expect(planIds(reopenedGrid).slice(-1)).toEqual(['pirates_default_copy']);
    await saveAllowingWarnings();

    const savedLines = readPlans().split(/\r?\n/);
    expect(savedLines.filter((line) => line.startsWith('pirates_default_copy,')).map((line) => line.split(',')[1])).toEqual(['main', 'main_copy']);
    expect(savedLines.some((line) => line.startsWith('hegemony_default_copy,'))).toBe(false);
  }, 90000);
});
