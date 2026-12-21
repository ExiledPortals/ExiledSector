import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { commitInput, findLabelled, getLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../../test/testServer.ts';
import { FIELD_INFO } from './fieldInfo.ts';
import type { BuildPlanFacts, HullFacts, PlanFactsRequest } from './model/facts.ts';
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
const GAZE_BATTERY = 'diktat_gaze_battery';
const GAZE_BATTERY_HULLS = ['onslaught', 'champion', 'conquest', 'odyssey', 'paragon'];
const EDITED_ROW =
  'hegemony_default,ballistic_line,destroyer; cruiser,0.25-0.5,ballistic,missile,mid,bastion,line,ballistic,missile,ballistic,ballistic:1.5; armour:1.5; hull:1,ballistic_mastery:1.5; impact_mitigation:1.5; damage_control:1,,,';

let server: TestServer | undefined;

function hull(name: string, size: string, groupShares: Record<string, number>): HullFacts {
  return {
    name,
    size,
    bays: 0,
    shield: 'FRONT',
    phase: false,
    slots: [{ type: 'BALLISTIC', size: 'LARGE', count: 3 }],
    builtInWeapons: [],
    builtInWings: [],
    groupShares,
  };
}

function stubFacts(plans: PlanFactsRequest[]): BuildPlanFacts {
  const groupIds = (group: string) => (group === 'strikecraft' ? ['talon_wing'] : group === 'missile' ? ['harpoon'] : ['hellbore']);
  return {
    factions: ['hegemony', 'tritachyon', 'luddic_church', 'luddic_path', 'sindrian_diktat', 'lions_guard', 'persean', 'pirates', 'independent', 'remnant', 'omega', 'derelict'],
    hulls: {
      onslaught: { ...hull('Onslaught', 'CAPITAL_SHIP', { ballistic: 0.7 }), builtInWeapons: ['tpc'] },
      champion: hull('Champion', 'CRUISER', { beam: 0.4 }),
      conquest: hull('Conquest', 'CAPITAL_SHIP', { beam: 0.3 }),
      odyssey: hull('Odyssey', 'CAPITAL_SHIP', { beam: 0.6 }),
      paragon: hull('Paragon', 'CAPITAL_SHIP', { beam: 0.9 }),
    },
    weapons: {
      hellbore: { name: 'Hellbore Cannon', group: 'ballistic', type: 'BALLISTIC', size: 'LARGE', range: 900, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      harpoon: { name: 'Harpoon MRM', group: 'missile', type: 'MISSILE', size: 'SMALL', range: 2500, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      tpc: { name: 'Thermal Pulse Cannon', group: 'non_beam_energy', type: 'ENERGY', size: 'LARGE', range: 600, damageType: 'ENERGY', pointDefense: false },
    },
    wings: { talon_wing: { name: 'Talon', role: 'INTERCEPTOR', range: 4000 } },
    factionNames: { tritachyon: 'Tri-Tachyon', hegemony: 'Hegemony', sindrian_diktat: 'Sindrian Diktat', lions_guard: "Lion's Guard", pirates: 'pirates' },
    skillNames: { gunnery_implants: 'Gunnery Implants', energy_weapon_mastery: 'Energy Weapon Mastery' },
    plans: Object.fromEntries(
      plans.map((plan) => [
        plan.id,
        {
          knownHulls: plan.id === GAZE_BATTERY ? GAZE_BATTERY_HULLS : ['onslaught'],
          slots: Object.fromEntries(
            plan.slots.map((slot) => [
              slot.id,
              {
                hulls: slot.id === UNFIT_SLOT ? [] : plan.id === GAZE_BATTERY ? GAZE_BATTERY_HULLS : ['onslaught'],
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
  const cards = await findLabelled('Build plans', document);
  await screen.findByText(/^\d+ warnings$/, undefined, LOAD_TIMEOUT);
  return cards;
}

function planIds(cards: HTMLElement): string[] {
  return [...cards.querySelectorAll('[aria-label^="Plan "]')].map((card) => (card.getAttribute('aria-label') ?? '').slice('Plan '.length));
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

function escaped(text: string): string {
  return text.replace(/[.*+?^${}()|[\]\\]/g, '\\$&');
}

async function pick(label: string, optionLabel: string, search: string = optionLabel) {
  const picker = await findLabelled(label);
  fireEvent.click(picker);
  fireEvent.change(picker, { target: { value: search } });
  fireEvent.click(await screen.findByRole('option', { name: new RegExp(`^${escaped(optionLabel)}`) }, LOAD_TIMEOUT));
}

function inputValue(label: string): string {
  return (getLabelled(label) as HTMLInputElement).value;
}

describe('NPC plans page', () => {
  it('shows a card per plan with its fleet makeup and a readable line per slot, and narrows the cards to one faction', async () => {
    const cards = await openPage();

    expect(planIds(cards)).toHaveLength(29);
    const gazeBattery = getLabelled(`Plan ${GAZE_BATTERY}`);
    expect(within(gazeBattery).getByText('Gaze Battery')).toBeTruthy();
    expect(within(gazeBattery).getByText("Sindrian Diktat, Lion's Guard")).toBeTruthy();
    expect(getLabelled(`Open ${GAZE_BATTERY} beam_anchor`).textContent).toBe(
      'Beam anchor, 30-50%: cruisers and capitals, long range, beams with missiles. Fits Champion, Conquest, Odyssey +2',
    );
    expect(getLabelled(`Open ${GAZE_BATTERY} line_holder`).textContent).toBe(
      'Line holder, the rest: any hull with no energy slots, mid range, ballistics. Fits Champion, Conquest, Odyssey +2',
    );
    const makeup = getLabelled('Fleet makeup', gazeBattery);
    const beamAnchorShare = getLabelled('Beam anchor: 30-50% of the fleet, beam', makeup);
    expect(parseFloat(beamAnchorShare.style.width)).toBeCloseTo(33.33, 1);
    expect(getLabelled('Line holder: the rest, 0-35% of the fleet, ballistic', makeup).textContent).toBe('Line holder');
    expect(within(getLabelled('Plan tritachyon_default')).getByText('Tri-Tachyon default')).toBeTruthy();

    await pick('Faction filter', 'Tri-Tachyon');
    await waitFor(() => expect(planIds(cards)).toEqual(['tritachyon_phase_ambush', 'tritachyon_pulse_skirmish', 'tritachyon_default']));
  }, 90000);

  it('names a slot no known hull fits in the overview line and in the plan detail', async () => {
    await openPage();

    expect(getLabelled('tritachyon_phase_ambush warnings').textContent).toBe('1 warning');
    expect(getLabelled(`tritachyon_phase_ambush ${UNFIT_SLOT} warnings`).textContent).toBe('No Tri-Tachyon hull fits');
    fireEvent.click(getLabelled(`Open tritachyon_phase_ambush ${UNFIT_SLOT}`));

    expect((await findLabelled('Slot warnings')).textContent).toContain('No Tri-Tachyon hull fits');
    expect(getLabelled(`${UNFIT_SLOT} slot warnings`).textContent).toBe('No Tri-Tachyon hull fits');
    expect(getLabelled(`${UNFIT_SLOT} fitting hulls`).textContent).toBe('Fitting hullsNone');
    expect(getLabelled('phase_striker fitting hulls').textContent).toContain('Onslaught · capital · 0% non-beam energy weapons');
    expect(getLabelled('Select slot phase_striker').textContent).toContain('Missile: Harpoon MRM');
  }, 90000);

  it('reads each slot as plain sentences beside an editor in titled sections whose labels explain themselves', async () => {
    await openPage();
    fireEvent.click(getLabelled(`Open ${GAZE_BATTERY} beam_anchor`));

    expect((await findLabelled('beam_anchor summary')).textContent).toBe(
      'A cruiser or capital that fights at long range with beams, plus missiles. Its beams build flux pressure, missiles give it spike, and missiles crack armour. ' +
        'Its tree takes the artillery role and leans to beams, long range and shield. Its officer takes Gunnery Implants and Energy Weapon Mastery.',
    );
    expect(getLabelled('hil_brawler summary').textContent).toContain('It runs Safety Overrides 70% of the time.');
    expect(getLabelled('beam_anchor fitting hulls').textContent).toContain('Paragon · capital · 90% beams');
    const editor = getLabelled('Slot editor');
    expect(within(editor).getByText('Edit Beam anchor')).toBeTruthy();
    expect(within(editor).getAllByRole('group').map((section) => section.querySelector('legend')?.textContent)).toEqual([
      'Which ships',
      'How it fights',
      'Damage jobs',
      'Build',
      'Extras',
    ]);
    expect(inputValue('Main group')).toBe('Beam');
    expect(inputValue('Range')).toBe('Long range');
    expect(inputValue('Role')).toBe('Artillery');
    expect(inputValue('Officer skills 1')).toBe('Gunnery Implants');
    expect(within(within(editor).getByRole('group', { name: 'How it fights' })).getByText('Missile', { selector: '.mantine-Pill-label' })).toBeTruthy();

    fireEvent.mouseEnter(getLabelled('About Pressure'));
    expect(await screen.findByText(FIELD_INFO.pressure)).toBeTruthy();
    fireEvent.click(getLabelled('Role'));
    fireEvent.change(getLabelled('Role'), { target: { value: 'brawl' } });
    expect(await screen.findByRole('option', { name: /^Brawler\s*brawler\s*Tree leans to close range, sustained fire, tank and mobility\. Usual job: line\.$/ })).toBeTruthy();

    fireEvent.click(getLabelled('Select slot graviton_escort'));
    await waitFor(() => expect(within(getLabelled('Slot editor')).getByText('Edit Graviton escort')).toBeTruthy());
  }, 90000);

  it('edits a slot from the plan detail, rewrites its summary and saves only its row', async () => {
    const before = readPlans();
    expect(before).toContain(EDITED_ROW);
    await openPage();

    fireEvent.click(getLabelled('Open hegemony_default ballistic_line'));
    commitInput(await findLabelled('Share'), '0.3-0.45');
    await pick('Range', 'Long range', 'long');
    commitInput(getLabelled('Tree focus 1 weight'), '3');
    commitInput(getLabelled('Safety Overrides chance'), '0.25');
    await waitFor(() => expect(getLabelled('ballistic_line summary').textContent).toContain('It runs Safety Overrides 25% of the time.'));
    expect(getLabelled('ballistic_line summary').textContent).toContain('that fights at long range with ballistics');
    await saveAllowingWarnings();

    expect(readPlans()).toBe(
      before.replace(
        EDITED_ROW,
        'hegemony_default,ballistic_line,destroyer; cruiser,0.3-0.45,ballistic,missile,long,bastion,line,ballistic,missile,ballistic,ballistic:3; armour:1.5; hull:1,ballistic_mastery:1.5; impact_mitigation:1.5; damage_control:1,0.25,,',
      ),
    );
  }, 90000);

  it('adds, copies and removes plans and slots and saves them', async () => {
    const cards = await openPage();

    fireEvent.click(getLabelled('Copy hegemony_default'));
    await waitFor(() => expect(planIds(cards)).toContain('hegemony_default_copy'));
    fireEvent.click(screen.getByText('Add plan'));
    const planWarnings = await findLabelled('Plan warnings');
    expect(planWarnings.textContent).toContain('new_plan is not a fleet theme or <faction>_default, so no fleet uses it');
    fireEvent.click(screen.getByLabelText('Copy slot'));
    await findLabelled('Select slot main_copy');
    commitInput(getLabelled('Plan id'), 'pirates_default_copy');
    fireEvent.click(screen.getByText('All plans'));
    const reopenedCards = await findLabelled('Build plans');
    fireEvent.click(getLabelled('Remove hegemony_default_copy'));
    await waitFor(() => expect(planIds(reopenedCards)).not.toContain('hegemony_default_copy'));
    expect(planIds(reopenedCards).slice(-1)).toEqual(['pirates_default_copy']);
    await saveAllowingWarnings();

    const savedLines = readPlans().split(/\r?\n/);
    expect(savedLines.filter((line) => line.startsWith('pirates_default_copy,')).map((line) => line.split(',')[1])).toEqual(['main', 'main_copy']);
    expect(savedLines.some((line) => line.startsWith('hegemony_default_copy,'))).toBe(false);
  }, 90000);
});
