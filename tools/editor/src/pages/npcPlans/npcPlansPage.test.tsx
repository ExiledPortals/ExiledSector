import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { commitField, commitInput, findLabelled, getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import type { ModifierLineRequest } from '../../api/describe.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../../test/testServer.ts';
import type { FactionTech } from '../factionTech/model/factionTech.ts';
import { forgetDescriptionsForTests } from '../items/describedLines.ts';
import type { BuildPlanFacts, HullFacts, PlanFactsRequest } from './model/facts.ts';
import { parseBuildaroundsCsv, parseElitePlansCsv } from './model/plans.ts';
import type { ModdedContent } from '../../shared/sampleContent/sampleContent.ts';
import type { SampleBuildaround, SampleFleet, SampleFleetResult, SampleShip, SlotHullsResult } from './model/sampleFleets.ts';
import { NpcPlansPage } from './NpcPlansPage.tsx';
import { BUILDAROUNDS_FILE, ELITE_PLANS_FILE, FACTION_TECH_FILE, PLAN_FILES, PLANS_FILE, SLOTS_FILE } from './testPlanFiles.ts';

const LOAD_TIMEOUT = { timeout: 30000 };
const PROJECT_FILES = [
  'tools/editor_vocabulary.json',
  'data/config/exiledSector/npc_roles.csv',
  'data/config/exiledSector/npc_jobs.csv',
  'data/skilltrees/skill_types.json',
  'data/config/exiledSector/hull_items.csv',
  'data/config/exiledSector/item_modifiers.csv',
];
const TECH_REACH = 20;
const VANILLA_TECH: FactionTech[] = [
    { id: 'hegemony', name: 'Hegemony', hulls: 30, shares: {}, derived: 15, automated: false, nexerelin: false },
    { id: 'pirates', name: 'Pirates', hulls: 25, shares: {}, derived: 17, automated: false, nexerelin: false },
    { id: 'sindrian_diktat', name: 'Sindrian Diktat', hulls: 20, shares: {}, derived: 50, automated: false, nexerelin: false },
    { id: 'lions_guard', name: "Lion's Guard", hulls: 9, shares: {}, derived: 50, automated: false, nexerelin: false },
    { id: 'tritachyon', name: 'Tri-Tachyon', hulls: 25, shares: {}, derived: 96, automated: false, nexerelin: false },
    { id: 'remnant', name: 'Remnants', hulls: 8, shares: {}, derived: 22, automated: true, nexerelin: false },
];
const IRON_LEGION: FactionTech = { id: 'iron_legion', name: 'Iron Legion', hulls: 12, shares: {}, derived: 73, automated: false, nexerelin: true, mod: 'Iron Mod' };
const TECH_FAILURE = 'The factions could not be read';
const UNFIT_SLOT = 'objective_runner';
const UNFIT_PLAN = 'black_ops_detachment';
const UNFIT_BUILDS = ['ballistic_runner', 'energy_runner'];
const GAZE_BATTERY = 'gaze_battery';
const GAZE_BATTERY_HULLS = ['onslaught', 'champion', 'conquest', 'odyssey', 'paragon'];
const SIEGE_LINE = 'siege_line';
const DAGGERSTORM = 'daggerstorm';
const KNOWN_WEAPON = 'hellbore';

let server: TestServer | undefined;

function hull(name: string, size: string, groupShares: Record<string, number>): HullFacts {
  return {
    name,
    size,
    bays: 0,
    shield: 'FRONT',
    phase: false,
    speed: 50,
    slots: [{ type: 'BALLISTIC', size: 'LARGE', count: 3 }],
    builtInWeapons: [],
    builtInWings: [],
    groupShares,
  };
}

function weightedWeapon(weaponId: string) {
  return { name: `${weaponId} gun`, group: 'ballistic', type: 'BALLISTIC', size: 'MEDIUM', range: 700, damageType: 'KINETIC', pointDefense: false };
}

function stubFacts(plans: PlanFactsRequest[]): BuildPlanFacts {
  const groupIds = (group: string) => (group === 'strikecraft' ? ['talon_wing'] : group === 'missile' ? ['harpoon'] : [KNOWN_WEAPON]);
  const weightedWeapons = Object.fromEntries(plans.flatMap((plan) => plan.weapons).map((weaponId) => [weaponId, weightedWeapon(weaponId)]));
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
      ...weightedWeapons,
      hellbore: { name: 'Hellbore Cannon', group: 'ballistic', type: 'BALLISTIC', size: 'LARGE', range: 900, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      harpoon: { name: 'Harpoon MRM', group: 'missile', type: 'MISSILE', size: 'SMALL', range: 2500, damageType: 'HIGH_EXPLOSIVE', pointDefense: false },
      tpc: { name: 'Thermal Pulse Cannon', group: 'non_beam_energy', type: 'ENERGY', size: 'LARGE', range: 600, damageType: 'ENERGY', pointDefense: false },
    },
    wings: { talon_wing: { name: 'Talon', role: 'INTERCEPTOR', range: 4000 } },
    skillNames: { gunnery_implants: 'Gunnery Implants', energy_weapon_mastery: 'Energy Weapon Mastery' },
    plans: Object.fromEntries(
      plans.map((plan) => [
        plan.id,
        {
          knownHulls: plan.id === GAZE_BATTERY ? GAZE_BATTERY_HULLS : ['onslaught'],
          unknownWeapons: plan.weapons.filter((weaponId) => weaponId !== KNOWN_WEAPON),
          builds: Object.fromEntries(
            plan.builds.map((build) => [
              build.id,
              {
                hulls: buildHulls(plan.id, build.id),
                groups: Object.fromEntries(
                  [build.main, ...build.complement.split(';').map((group) => group.trim())].filter((group) => group !== '').map((group) => [group, groupIds(group)]),
                ),
              },
            ]),
          ),
        },
      ]),
    ),
  };
}

function buildHulls(planId: string, buildId: string): string[] {
  if (planId === GAZE_BATTERY) {
    return GAZE_BATTERY_HULLS;
  }
  return planId === UNFIT_PLAN && UNFIT_BUILDS.includes(buildId) ? [] : ['onslaught'];
}

const BUILDAROUND_MET: SampleBuildaround = {
  id: 'lions_gaze_battery',
  met: true,
  nodes: [
    { id: 'lions_gaze', name: "Lion's Gaze", applies: true, taken: true, ifEligible: false, integrated: false, integratedOnShip: true, needed: 1, takenCount: 1, arcTarget: null, chance: null, optional: false },
    { id: 'additional_beam_splits', name: 'Additional Beam Splits', applies: true, taken: true, ifEligible: false, integrated: false, integratedOnShip: false, needed: 1, takenCount: 1, arcTarget: null, chance: null, optional: false },
  ],
  wings: [],
  weaponRules: [{ rule: 'beam>=0.5', share: 0.62, met: true }],
  officerSkills: [],
  affinity: null,
  root: null,
  wingRole: null,
};
const BUILDAROUND_NOT_MET: SampleBuildaround = {
  id: 'lions_gaze_battery',
  met: false,
  nodes: [
    { id: 'lions_gaze', name: "Lion's Gaze", applies: true, taken: false, ifEligible: false, integrated: false, integratedOnShip: false, needed: 1, takenCount: 0, arcTarget: null, chance: null, optional: false },
    { id: 'escort_package', name: 'Escort Package', applies: false, taken: false, ifEligible: true, integrated: false, integratedOnShip: false, needed: 0, takenCount: 0, arcTarget: null, chance: null, optional: false },
    { id: 'shield_arc', name: 'Shield Arc', applies: true, taken: false, ifEligible: false, integrated: false, integratedOnShip: false, needed: 4, takenCount: 1, arcTarget: 300, chance: null, optional: true },
  ],
  wings: [
    { id: 'xyphos_wing', name: 'Xyphos', present: false, everyBay: false, needed: 1, carried: 0 },
    { id: 'dagger_wing', name: 'Dagger', present: false, everyBay: true, needed: 3, carried: 2 },
  ],
  weaponRules: [
    { rule: 'beam>=0.5', share: 0.32, met: false },
    { rule: 'non_beam+(kinetic|energy_damage)<=0.2', share: 0.1, met: true },
  ],
  officerSkills: [{ id: 'field_modulation', name: 'Field Modulation', present: false }],
  affinity: 'high_tech',
  root: null,
  wingRole: null,
};

function sampleShip(name: string, hullName: string, slot: string | null, mainGroup: string, matchesSlot: boolean, buildaround: SampleBuildaround | null = BUILDAROUND_MET): SampleShip {
  return {
    name,
    hullId: hullName.toLowerCase(),
    hullName,
    hullSize: 'CRUISER',
    dp: 20,
    officerLevel: 5,
    personality: 'steady',
    role: 'artillery',
    job: 'anchor',
    build: 'beam_artillery',
    buildaround,
    safetyOverrides: false,
    convertedHangar: false,
    weapons: [
      { id: 'gravitonbeam', name: 'Graviton Beam', range: 1600, group: 'beam', pointDefense: false },
      { id: 'gravitonbeam', name: 'Graviton Beam', range: 1600, group: 'beam', pointDefense: false },
      { id: 'pdlaser', name: 'PD Laser', range: 900, group: 'non_beam_energy', pointDefense: true },
    ],
    wings: [],
    nodes: [
      { id: 'advanced_optics', name: 'Advanced Optics', tier: 'NOTABLE', charged: false, tag: 'beam' },
      { id: 'shield_conversion_omni', name: 'Shield Conversion - Omni', tier: 'KEYSTONE', charged: false, tag: 'shield' },
      { id: 'beam_small', name: 'Beam Range', tier: 'SMALL', charged: false, tag: 'beam' },
      { id: 'midline_small', name: 'Midline Affinity', tier: 'SMALL', charged: true, tag: 'midline' },
      { id: 'beam_small_2', name: 'Beam Damage', tier: 'SMALL', charged: false, tag: 'beam' },
    ],
    officerSkills: [{ id: 'energy_weapon_mastery', name: 'Energy Weapon Mastery', elite: true }],
    mainGroup,
    dedication: 0.52,
    withComplement: 0.6,
    statAmplification: 2.17,
    tagAmplification: 0.39,
    statSpill: 0,
    tagSpill: 0,
    rangeCoherence: 0.94,
    officerFit: 1,
    slot,
    slotScore: 0.8,
    matchesSlot,
  };
}

function sampleFleet(ships: SampleShip[]): SampleFleet {
  return { realised: 0.24, concentration: 0.48, concentratedGroup: 'ballistic', dpByGroup: { ballistic: 40, beam: 40 }, ships };
}

const UNSLOTTED_SHIP: SampleShip = {
  ...sampleShip('kite#3', 'Kite', null, 'ballistic', false, null),
  officerLevel: 0,
  personality: 'reckless',
  build: null,
  role: null,
  job: null,
  unslottedReasons: [
    { slot: 'beam_anchor', reason: "mounts can't hold beam ≥ 50% (best 10%)" },
    { slot: 'objective_runner', reason: 'no room left' },
  ],
};

const FLEET_RESULT: Omit<SampleFleetResult, 'content'> = {
  elitePlanId: GAZE_BATTERY,
  fleet: sampleFleet([
    sampleShip('eagle#0', 'Eagle', 'beam_anchor', 'beam', true),
    sampleShip('executor#1', 'Executor', 'beam_anchor', 'non_beam_energy', false, BUILDAROUND_NOT_MET),
    { ...sampleShip('brawler#2', 'Brawler', 'objective_runner', 'ballistic', true, null), build: 'ballistic_runner' },
    UNSLOTTED_SHIP,
  ]),
  millis: 2400,
};

function slotHullsResult(gates: unknown): Omit<SlotHullsResult, 'content'> {
  const gated = gates === 'unmet';
  return {
    slots: [
      {
        slot: 'beam_anchor',
        admitted: 3,
        qualifying: [
          { id: 'eagle', name: 'Eagle' },
          { id: 'executor', name: 'Executor' },
        ],
        failing: [{ id: 'falcon', name: 'Falcon', reason: "mounts can't hold beam ≥ 50% (best 32%)" }],
        buildarounds: [
          {
            id: 'lions_gaze_battery',
            weight: 1,
            usable: !gated,
            unusableReason: gated ? "Lion's Gaze waits for the diktat_gate gate" : null,
            nodes: [
              { id: 'lions_gaze', name: "Lion's Gaze", volume: 'sindrian_dictat', anchor: 'wormhole_anchor_sindrian_dictat', gate: gated ? 'diktat_gate' : null, problem: null },
              { id: 'additional_beam_splits', name: 'Additional Beam Splits', volume: null, anchor: null, gate: null, problem: null },
            ],
          },
        ],
      },
      { slot: 'objective_runner', admitted: 2, qualifying: [{ id: 'eagle', name: 'Eagle' }, { id: 'falcon', name: 'Falcon' }], failing: [], buildarounds: [] },
    ],
    millis: 300,
  };
}

const MODDED_SHIP: SampleShip = {
  ...sampleShip('nelson#0', 'Nelson', 'beam_anchor', 'beam', true),
  mod: 'Tahlan Shipworks',
  scriptedWeapons: true,
  unrunHullMods: ['Tahlan Integration'],
  weapons: [{ id: 'tahlan_lance', name: 'Lance', range: 900, group: 'beam', pointDefense: false, mod: 'Tahlan Shipworks', scripted: true }],
};

const MODDED_FLEET_RESULT: Omit<SampleFleetResult, 'content'> = { ...FLEET_RESULT, fleet: sampleFleet([MODDED_SHIP]) };

const MODDED_CONTENT: ModdedContent = {
  mods: [{ id: 'tahlan', name: 'Tahlan Shipworks' }],
  addedDependencies: [],
  missing: ['lost_sector'],
  skipped: [
    { id: 'lunalib', reason: 'no weapons, hulls, hull mods or factions' },
    { id: 'superweapons', reason: 'never loaded (Superweapons Arsenal)' },
  ],
  factions: [
    { id: 'tahlan_legioinfernalis', name: 'Legio Infernalis' },
    { id: 'rat_abyssals_sim', name: 'Abyssal' },
    { id: 'rat_abyssals_solitude', name: 'Abyssal' },
  ],
};

interface SampleRequest {
  sampleFleet?: Record<string, unknown>;
  slotHulls?: Record<string, unknown>;
  sampleContent?: Record<string, unknown>;
  factionTech?: Record<string, unknown>;
}

const sampleRequests: SampleRequest[] = [];
const slotHullsRequests: Record<string, unknown>[] = [];
const moddedContentRequests: Record<string, unknown>[] = [];
let factsRequest: PlanFactsRequest[] = [];
let moddedTech: FactionTech[] = [];
let factionTechFails = false;
let releaseSamples: () => void = () => undefined;
let releaseModdedContent: () => void = () => undefined;

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), { status: 200, headers: { 'content-type': 'application/json' } });
}

beforeEach(() => {
  const testServer = startTestServer(PROJECT_FILES);
  Object.entries(PLAN_FILES).forEach(([file, text]) => testServer.writeProjectFile(file, text));
  server = testServer;
  forgetDescriptionsForTests();
  sampleRequests.length = 0;
  slotHullsRequests.length = 0;
  moddedContentRequests.length = 0;
  factsRequest = [];
  moddedTech = [];
  factionTechFails = false;
  const serverFetch = globalThis.fetch;
  vi.stubGlobal('fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    if (String(input) !== '/api/describe') {
      return serverFetch(input, init);
    }
    const request = JSON.parse(String(init?.body)) as SampleRequest & { buildPlanFacts?: { plans: PlanFactsRequest[] }; modifierLines?: ModifierLineRequest[] };
    if (request.modifierLines) {
      return jsonResponse({ lines: request.modifierLines.map((line) => `Tooltip of <good>${line.effect}</good>`) });
    }
    if (request.buildPlanFacts) {
      factsRequest = request.buildPlanFacts.plans;
      return jsonResponse(stubFacts(request.buildPlanFacts.plans));
    }
    if (request.factionTech) {
      if (factionTechFails) {
        return jsonResponse({ error: TECH_FAILURE });
      }
      const { content } = request.factionTech;
      return jsonResponse({ content, reach: TECH_REACH, factions: content === 'modded' ? [...VANILLA_TECH, ...moddedTech] : VANILLA_TECH });
    }
    if (request.slotHulls) {
      slotHullsRequests.push(request.slotHulls);
      return jsonResponse(slotHullsResult(request.slotHulls.gates));
    }
    if (request.sampleContent) {
      moddedContentRequests.push(request.sampleContent);
      await new Promise<void>((resolve) => {
        releaseModdedContent = resolve;
      });
      return jsonResponse(MODDED_CONTENT);
    }
    sampleRequests.push(request);
    await new Promise<void>((resolve) => {
      releaseSamples = resolve;
    });
    return jsonResponse(request.sampleFleet?.content === 'modded' ? MODDED_FLEET_RESULT : FLEET_RESULT);
  });
});

afterEach(async () => {
  cleanup();
  await server?.close();
  server = undefined;
});

async function openPage(): Promise<HTMLElement> {
  renderWithProviders(<NpcPlansPage />);
  const cards = await findLabelled('Build plans', document);
  await waitFor(() => expect(getLabelled('Warning total').textContent).toMatch(/^\d+ warnings$/), LOAD_TIMEOUT);
  return cards;
}

async function openPlan(planId: string): Promise<HTMLElement> {
  await openPage();
  fireEvent.click(getLabelled(`Open ${planId}`));
  return findLabelled(`Plan detail ${planId}`);
}

async function openVanillaPlan(planId: string): Promise<HTMLElement> {
  const detail = await openPlan(planId);
  fireEvent.click(within(getLabelled('Sample content', detail)).getByText('Vanilla'));
  return detail;
}

function checkedContent(detail: HTMLElement): string | undefined {
  return [...getLabelled('Sample content', detail).querySelectorAll('input')].find((input) => input.checked)?.value;
}

async function openPlanFromCards(planId: string): Promise<HTMLElement> {
  fireEvent.click(screen.getByText('All plans'));
  await findLabelled('Build plans');
  fireEvent.click(getLabelled(`Open ${planId}`));
  return findLabelled(`Plan detail ${planId}`);
}

function planIds(cards: HTMLElement): string[] {
  return [...cards.querySelectorAll('[aria-label^="Plan "]')].map((card) => (card.getAttribute('aria-label') ?? '').slice('Plan '.length));
}

function width(label: string, container: ParentNode = document): string {
  return getLabelled(label, container).style.width;
}

async function pick(label: string, optionLabel: string) {
  fireEvent.click(await findLabelled(label));
  fireEvent.click(await screen.findByRole('option', { name: optionLabel }, LOAD_TIMEOUT));
}

function columnLabels(detail: HTMLElement): string[] {
  return [...getLabelled('Slot columns', detail).children].map((column) => column.getAttribute('aria-label') ?? '');
}

function shipNames(column: HTMLElement): string[] {
  return [...column.querySelectorAll('[aria-label^="Ship "]')].map((card) => (card.getAttribute('aria-label') ?? '').slice('Ship '.length));
}

async function saveAnyway() {
  fireEvent.click(screen.getByRole('button', { name: 'Save to project' }));
  const confirm = await screen.findByRole('button', { name: 'Save anyway' }).catch(() => null);
  if (confirm) {
    fireEvent.click(confirm);
  }
  await waitFor(() => expect(screen.getByText('Saved')).toBeTruthy());
}

async function generateFleet(detail: HTMLElement) {
  fireEvent.click(within(getLabelled('Generate fleet', detail)).getByText('Generate'));
  await waitFor(() => expect(sampleRequests.filter((request) => request.sampleFleet)).not.toHaveLength(0));
  releaseSamples();
  await findLabelled('Ship eagle#0', detail);
}

describe('NPC plans page', () => {
  it('shows each plan as coloured slot bars whose length is the share, each with the slot name and its share fields, and narrows the cards to one faction', async () => {
    const cards = await openPage();

    expect(planIds(cards)).toHaveLength(6);
    const gazeBatteryFacts = factsRequest.find((plan) => plan.id === GAZE_BATTERY);
    expect(gazeBatteryFacts?.builds.map((build) => build.id)).toEqual(['beam_artillery', 'beam_brawler', 'beam_escort', 'ballistic_runner', 'energy_runner']);
    expect(gazeBatteryFacts?.builds[0]).toEqual({ id: 'beam_artillery', hulls: 'cruiser; capital', main: 'beam', complement: 'missile' });
    expect(factsRequest.find((plan) => plan.id === 'fighter_swarm')?.builds.map((build) => build.id)).toEqual(['fleet_carrier', 'strike_carrier', 'shield_line', 'frigate_escort']);
    const gazeBattery = getLabelled(`Plan ${GAZE_BATTERY}`);
    expect(within(gazeBattery).getByText('Gaze Battery')).toBeTruthy();
    expect(within(gazeBattery).getByText("Sindrian Diktat, Lion's Guard")).toBeTruthy();
    expect(getLabelled(`${GAZE_BATTERY} beam_anchor bar text`).textContent).toBe('Beam anchor');
    expect(getLabelled(`${GAZE_BATTERY} beam_anchor target share`)).toHaveProperty('value', '40%');
    expect(getLabelled(`${GAZE_BATTERY} beam_anchor optional`)).toHaveProperty('checked', false);
    expect(getLabelled(`${GAZE_BATTERY} objective_runner bar text`).textContent).toBe('Objective runner');
    expect(getLabelled(`${GAZE_BATTERY} objective_runner rest`)).toHaveProperty('checked', true);
    expect(queryLabelled(`${GAZE_BATTERY} objective_runner target share`)).toBeNull();
    expect(width(`${GAZE_BATTERY} beam_anchor target fill`)).toBe('40%');
    expect(width(`${GAZE_BATTERY} objective_runner target fill`)).toBe('20%');
    expect(within(getLabelled(`Plan ${SIEGE_LINE}`)).getByText('Hegemony, Pirates')).toBeTruthy();
    expect(screen.queryByText('Add plan')).toBeNull();
    expect(queryLabelled(`Copy ${GAZE_BATTERY}`)).toBeNull();

    await pick('Faction filter', 'Tri-Tachyon');
    await waitFor(() => expect(planIds(cards)).toEqual(['black_ops_detachment', 'experimental_research_flotilla']));
  }, 90000);

  it('puts a slot warning on its bar in short words with the full sentence on hover', async () => {
    await openPage();

    expect(getLabelled(`${UNFIT_PLAN} warnings`).textContent).toBe('1 warning');
    const barWarnings = getLabelled(`${UNFIT_PLAN} ${UNFIT_SLOT} warnings`);
    expect(barWarnings.textContent).toBe('no hull fits');
    fireEvent.mouseEnter(barWarnings);
    expect(await screen.findByText('No Tri-Tachyon hull fits')).toBeTruthy();
  }, 90000);

  it('opens a plan detail with one column per slot in plan order, an unslotted column, an add slot column and no note for the file', async () => {
    const detail = await openPlan(SIEGE_LINE);

    expect(columnLabels(detail)).toEqual(['Slot artillery_anchor', 'Slot he_breaker', 'Slot carrier_support', 'Slot objective_runner', 'Slot add', 'Slot unslotted']);
    expect(getLabelled(`${SIEGE_LINE} artillery_anchor target share`, detail)).toHaveProperty('value', '40%');
    expect(queryLabelled('artillery_anchor actual share', detail)).toBeNull();
    expect(queryLabelled('Slot note', detail)).toBeNull();
    expect(queryLabelled(`${SIEGE_LINE} artillery_anchor bar text`, detail)).toBeNull();
    expect(detail.querySelectorAll('textarea')).toHaveLength(0);

    fireEvent.click(screen.getByText('All plans'));
    expect(await findLabelled('Build plans')).toBeTruthy();
  }, 90000);

  it('places a slot into an archetype card with its share, removes another and saves only the placements', async () => {
    await openPage();
    expect(getLabelled('frigate_escort archetypes').textContent).not.toBe('In no archetype');
    expect(getLabelled(`${SIEGE_LINE} share total`).textContent).toBe('Targets add up to 85% plus the rest');

    await pick(`Add slot to ${SIEGE_LINE}`, 'Frigate escort');
    fireEvent.change(await findLabelled(`${SIEGE_LINE} frigate_escort target share`), { target: { value: '10' } });
    fireEvent.click(getLabelled(`${SIEGE_LINE} frigate_escort optional`));
    fireEvent.click(getLabelled(`Remove he_breaker from ${SIEGE_LINE}`));

    expect(queryLabelled(`Placement ${SIEGE_LINE} he_breaker`)).toBeNull();
    expect(getLabelled(`${SIEGE_LINE} share total`).textContent).toBe('Targets add up to 70% plus the rest');
    await saveAnyway();

    const savedPlans = server?.readProjectFile(PLANS_FILE) ?? '';
    expect(savedPlans).toContain(`${SIEGE_LINE},frigate_escort,0.1 optional,`);
    expect(savedPlans).not.toContain(`${SIEGE_LINE},he_breaker,`);
    expect(server?.readProjectFile(SLOTS_FILE)).toBe(PLAN_FILES[SLOTS_FILE]);
    expect(server?.readProjectFile(ELITE_PLANS_FILE)).toBe(PLAN_FILES[ELITE_PLANS_FILE]);
  }, 90000);

  it('places an archetype on the tech line beside its title, counts the factions within reach and saves it into the elite plans', async () => {
    await openPage();
    expect(getLabelled(`${SIEGE_LINE} tech`)).toHaveProperty('value', '15');
    await waitFor(() => expect(getLabelled(`${SIEGE_LINE} reached factions`).textContent).toBe('2 factions'), LOAD_TIMEOUT);
    expect(getLabelled(`Plan ${SIEGE_LINE}`).textContent).toContain('Hegemony, Pirates');
    expect(getLabelled(`Plan ${DAGGERSTORM}`).textContent).toContain("Sindrian Diktat, Lion's Guard");

    commitField(`${SIEGE_LINE} tech`, '40');
    await waitFor(() => expect(getLabelled(`${SIEGE_LINE} reached factions`).textContent).toBe('2 factions'));
    await waitFor(() => expect(getLabelled(`Plan ${SIEGE_LINE}`).textContent).toContain("Sindrian Diktat, Lion's Guard"));

    await saveAnyway();

    const savedElitePlans = parseElitePlansCsv(server?.readProjectFile(ELITE_PLANS_FILE) ?? '');
    expect(savedElitePlans.find((plan) => plan.id === SIEGE_LINE)?.tech).toBe('40');
    expect(savedElitePlans.find((plan) => plan.id === DAGGERSTORM)?.tech).toBe('50');
    expect(savedElitePlans.find((plan) => plan.id === UNFIT_PLAN)?.tech).toBe('90');
  }, 90000);

  it('sets the splash chance of an archetype on its plan detail and saves it into the elite plans', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const splashChance = getLabelled(`${GAZE_BATTERY} splash chance`, detail);
    expect(splashChance).toHaveProperty('value', '30%');

    fireEvent.change(splashChance, { target: { value: '45' } });
    await saveAnyway();

    const savedElitePlans = parseElitePlansCsv(server?.readProjectFile(ELITE_PLANS_FILE) ?? '');
    expect(savedElitePlans.find((plan) => plan.id === GAZE_BATTERY)?.splashChance).toBe('0.45');
    expect(savedElitePlans.find((plan) => plan.id === SIEGE_LINE)?.splashChance).toBe('0.3');
    expect(server?.readProjectFile(PLANS_FILE)).toBe(PLAN_FILES[PLANS_FILE]);
  }, 90000);

  it('sets the base crit, auras and aura ships of a buildaround on its slot column and saves them into the buildarounds', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const baseCrit = getLabelled('beam_anchor lions_gaze_battery base crit', detail);
    expect(baseCrit).toHaveProperty('value', '15%');
    expect(queryLabelled('beam_anchor lions_gaze_battery aura ships', detail)).toBeNull();

    fireEvent.change(baseCrit, { target: { value: '30' } });
    fireEvent.change(getLabelled('beam_anchor lions_gaze_battery auras', detail), { target: { value: '2' } });
    const auraShips = await findLabelled('beam_anchor lions_gaze_battery aura ships', detail);
    expect(auraShips).toHaveProperty('value', '');
    expect(auraShips.getAttribute('placeholder')).toBe('1');
    fireEvent.change(auraShips, { target: { value: '3' } });
    fireEvent.click(getLabelled('beam_anchor lions_gaze_battery aura list', detail));
    fireEvent.click(await screen.findByRole('option', { name: /^Vitality/ }));
    await saveAnyway();

    const saved = parseBuildaroundsCsv(server?.readProjectFile(BUILDAROUNDS_FILE) ?? '').records;
    expect(saved.find((buildaround) => buildaround.id === 'lions_gaze_battery')).toMatchObject({
      criticalStrikeChance: '30',
      auraCount: '2',
      auraShips: '3',
      auras: 'unique_vitality:1',
    });
    const unchanged = parseBuildaroundsCsv(PLAN_FILES[BUILDAROUNDS_FILE]).records.filter((buildaround) => buildaround.id !== 'lions_gaze_battery');
    expect(saved.filter((buildaround) => buildaround.id !== 'lions_gaze_battery')).toEqual(unchanged);
  }, 90000);

  it('adds an aura to the list of an archetype and keeps the weights of the others', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    fireEvent.click(getLabelled(`${GAZE_BATTERY} auras`, detail));
    fireEvent.click(await screen.findByRole('option', { name: /^Vitality/ }));
    await saveAnyway();

    const savedElitePlans = parseElitePlansCsv(server?.readProjectFile(ELITE_PLANS_FILE) ?? '');
    expect(savedElitePlans.find((plan) => plan.id === GAZE_BATTERY)?.auras).toBe(
      'unique_prismatic_cascade_emitter:3; unique_clarity:1.5; unique_vitality:1',
    );
  }, 90000);

  it('keeps offering an aura it removes, gives it its weight back and edits the weights next to the list', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const clarityWeight = `${GAZE_BATTERY} auras unique_clarity weight`;
    expect(getLabelled(clarityWeight, detail)).toHaveProperty('value', '1.5');

    fireEvent.click(getLabelled(`${GAZE_BATTERY} auras`, detail));
    fireEvent.click(await screen.findByRole('option', { name: /^Coureuse|^Clarity/ }));
    await waitFor(() => expect(queryLabelled(clarityWeight, detail)).toBeNull());
    fireEvent.click(await screen.findByRole('option', { name: /^Coureuse|^Clarity/ }));
    expect(await findLabelled(clarityWeight, detail)).toHaveProperty('value', '1.5');

    commitInput(getLabelled(`${GAZE_BATTERY} auras unique_prismatic_cascade_emitter weight`, detail), '2');
    await saveAnyway();
    const savedElitePlans = parseElitePlansCsv(server?.readProjectFile(ELITE_PLANS_FILE) ?? '');
    expect(savedElitePlans.find((plan) => plan.id === GAZE_BATTERY)?.auras).toBe('unique_prismatic_cascade_emitter:2; unique_clarity:1.5');
  }, 90000);

  it('names the other slots that follow the same buildaround, as its grants change in all of them', async () => {
    const detail = await openPlan(GAZE_BATTERY);

    expect(getLabelled('beam_anchor lions_gaze_battery other slots', detail).textContent).toBe('Also in Graviton escort');
    expect(getLabelled('graviton_escort lions_gaze_battery other slots', detail).textContent).toBe('Also in Beam anchor');
    expect(queryLabelled('hil_brawler scatter_overrides other slots', detail)).toBeNull();
  }, 90000);

  it('shows the tooltip lines of each aura under its name in the aura list', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    fireEvent.click(getLabelled(`${GAZE_BATTERY} auras`, detail));

    const vitality = await screen.findByRole('option', { name: /^Vitality/ });
    await waitFor(() => expect(within(vitality).getByText('Tooltip of AURA_HULL_DAMAGE_TAKEN_MULT')).toBeTruthy());
    const fireControl = screen.getByRole('option', { name: /^Networked fire control/ });
    expect(within(fireControl).getAllByText(/^Tooltip of /).map((line) => line.textContent)).toEqual([
      'Tooltip of AURA_BALLISTIC_WEAPON_DAMAGE_PERCENT',
      'Tooltip of AURA_BALLISTIC_WEAPON_PROJECTILE_SPEED_PERCENT',
    ]);
  }, 90000);

  it('asks before a slot takes the rest, then hands the former rest slot the target it had', async () => {
    await openPage();
    fireEvent.click(getLabelled(`${GAZE_BATTERY} beam_anchor rest`));
    expect(await screen.findByText(/Beam anchor takes what the other slots leave and loses its 40% target\./)).toBeTruthy();
    expect(screen.getByText(/Objective runner stops taking the rest and gets the 40% target instead\./)).toBeTruthy();
    fireEvent.click(screen.getByRole('button', { name: 'Cancel' }));
    await waitFor(() => expect(getLabelled(`${GAZE_BATTERY} beam_anchor rest`)).toHaveProperty('checked', false));

    fireEvent.click(getLabelled(`${GAZE_BATTERY} beam_anchor rest`));
    fireEvent.click(await screen.findByRole('button', { name: 'Make it the rest slot' }));

    await waitFor(() => expect(getLabelled(`${GAZE_BATTERY} beam_anchor rest`)).toHaveProperty('checked', true));
    expect(getLabelled(`${GAZE_BATTERY} objective_runner rest`)).toHaveProperty('checked', false);
    expect(getLabelled(`${GAZE_BATTERY} objective_runner target share`)).toHaveProperty('value', '40%');
  }, 90000);

  it('edits a share and removes a slot on the plan detail columns, naming the other archetypes that place the slot', async () => {
    const detail = await openPlan(SIEGE_LINE);
    const otherArchetypes = queryLabelled('carrier_support other archetypes', detail);
    expect(otherArchetypes === null || otherArchetypes.textContent?.startsWith('Also in ')).toBe(true);

    fireEvent.change(getLabelled(`${SIEGE_LINE} artillery_anchor target share`, detail), { target: { value: '45' } });
    fireEvent.click(getLabelled(`Remove objective_runner from ${SIEGE_LINE}`, detail));

    expect(columnLabels(detail)).not.toContain(`Slot ${UNFIT_SLOT}`);
    expect(within(getLabelled('Generate fleet', detail)).getByText('Save and generate')).toBeTruthy();
    await saveAnyway();
    expect(within(getLabelled('Generate fleet', detail)).getByText('Generate')).toBeTruthy();

    const savedPlans = server?.readProjectFile(PLANS_FILE) ?? '';
    expect(savedPlans).toContain(`${SIEGE_LINE},artillery_anchor,0.45,`);
    expect(savedPlans).not.toContain(`${SIEGE_LINE},${UNFIT_SLOT},`);
  }, 90000);

  it('shows the elite plan weapon weights beside the toolbar, telling known weapons from added ones on hover', async () => {
    const elitePlans = server?.readProjectFile(ELITE_PLANS_FILE) ?? '';
    server?.writeProjectFile(ELITE_PLANS_FILE, elitePlans.replace(/^(siege_line,[^,]*,)/m, '$1hellbore:2; mark9:2; gauss:1; heavymauler:1'));
    const detail = await openPlan(SIEGE_LINE);
    const weights = getLabelled('Weapon weights', detail);

    expect([...weights.querySelectorAll('[aria-label^="Weapon weight "]')].map((badge) => badge.textContent)).toEqual([
      'Hellbore Cannon2',
      'mark9 gun2',
      'gauss gun1',
      'heavymauler gun1',
    ]);
    fireEvent.mouseEnter(getLabelled('Weapon weight hellbore', weights));
    expect(await screen.findByText("Weight 2. The plan's factions know it, and elite fleets favour it.")).toBeTruthy();
    fireEvent.mouseEnter(getLabelled('Weapon weight gauss', weights));
    expect(await screen.findByText("Weight 1. The plan's factions do not know it, so elite fleets add it to what they can fit.")).toBeTruthy();
  }, 90000);

  it('heads each slot column with its Ship Builds and its buildaround in full: node icons, conditions, anchors, weapon rules, wings and focus', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const beamAnchor = getLabelled('Slot beam_anchor', detail);

    expect(getLabelled('beam_anchor Ship Build beam_artillery', beamAnchor).textContent).toContain(
      'Ship Build: beam_artillery, cruisers and capitals, long range, beams with missiles',
    );
    expect(getLabelled('beam_anchor beam_artillery summary', beamAnchor).textContent).toBe(
      'Damage: Beams for pressure; missiles for spike and armour cracking.Tree: Artillery role, anchor job, leans to beams, long range and shieldOfficer: Gunnery Implants, Energy Weapon Mastery',
    );
    const buildaround = getLabelled('beam_anchor buildaround', beamAnchor);
    expect(within(buildaround).getByText('Lions gaze battery')).toBeTruthy();
    const lionsGaze = getLabelled('Required node lions_gaze', buildaround);
    expect(lionsGaze.textContent).toContain("Lion's Gaze");
    expect(lionsGaze.querySelector('img')?.getAttribute('src')).toBe('/files/graphics/exiledSector/tree/sindrian_dictat/lions_gaze.png');
    expect(getLabelled('Weapon rules', buildaround).textContent).toBe('Weapon rules:beam at least 50%beam + range over 700 at least 50%');
    expect((await findLabelled('lions_gaze anchor', buildaround)).textContent).toBe('Sindrian dictat');
    expect(queryLabelled('additional_beam_splits anchor', buildaround)).toBeNull();
    expect(queryLabelled('beam_anchor buildaround locked', buildaround)).toBeNull();
    expect(queryLabelled('graviton_escort slot additions', detail)).toBeNull();
    expect(getLabelled('hil_brawler buildaround', detail).textContent).toContain('Safety Overrides');
    expect(queryLabelled('beam_anchor buildaround locked', detail)).toBeNull();

    const siegeLine = await openPlanFromCards(SIEGE_LINE);
    expect(getLabelled('carrier_support slot additions', siegeLine).textContent).toBe('Slot adds officer skills: Point Defense');
    const carrier = getLabelled('carrier_support buildaround', siegeLine);
    expect(getLabelled('Required node escort_package', carrier).textContent).toContain('if eligible');
    expect(getLabelled('Wings', carrier).textContent).toBe('Wings:Xyphos wing');
  }, 90000);

  it('counts the qualifying hulls of each slot for the faction, with the reason each other hull is turned away on hover', async () => {
    const detail = await openVanillaPlan(GAZE_BATTERY);

    await waitFor(() => expect(getLabelled('beam_anchor hulls', detail).textContent).toBe('2 of 3 hulls qualify'));
    const hulls = getLabelled('beam_anchor hulls', detail);
    expect(slotHullsRequests.at(-1)).toEqual({ content: 'vanilla', plan: GAZE_BATTERY, faction: 'sindrian_diktat', gates: 'met' });
    expect(getLabelled('objective_runner hulls', detail).textContent).toBe('2 of 2 hulls qualify');
    fireEvent.mouseEnter(hulls);
    expect(await screen.findByText("Falcon: mounts can't hold beam ≥ 50% (best 32%)")).toBeTruthy();
    expect(screen.getByText('Eagle, Executor')).toBeTruthy();
  }, 90000);

  it('locks a buildaround whose node waits behind a gate the Gates setting leaves unmet, and builds fleets with that setting', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    await waitFor(() => expect(getLabelled('beam_anchor hulls', detail).textContent).toBe('2 of 3 hulls qualify'));

    fireEvent.click(within(getLabelled('Gates', detail)).getByText('Gates not met'));

    expect(await findLabelled('beam_anchor buildaround locked', detail)).toBeTruthy();
    expect(getLabelled('lions_gaze gate', detail).textContent).toBe('Diktat gate');
    expect(slotHullsRequests.at(-1)).toMatchObject({ gates: 'unmet' });
    fireEvent.click(within(getLabelled('Generate fleet', detail)).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(1));
    expect(sampleRequests[0].sampleFleet).toMatchObject({ gates: 'unmet' });
    releaseSamples();
  }, 90000);

  it('starts on Modded at 200 fleet points and level 50, and the dice button picks a random seed', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const toolbar = getLabelled('Generate fleet', detail);

    expect(checkedContent(detail)).toBe('modded');
    expect((within(toolbar).getByLabelText('Fleet points') as HTMLInputElement).value).toBe('200');
    expect((within(toolbar).getByLabelText('Level') as HTMLInputElement).value).toBe('50');
    expect((within(toolbar).getByLabelText('Seed') as HTMLInputElement).value).toBe('1');
    await waitFor(() => expect(moddedContentRequests).toEqual([{ content: 'modded' }]));
    releaseModdedContent();
    await waitFor(() => expect(queryLabelled('Loading the modded content', detail)).toBeNull());

    const random = vi.spyOn(Math, 'random').mockReturnValue(0.5);
    fireEvent.click(getLabelled('Random seed', toolbar));
    random.mockRestore();
    expect((within(toolbar).getByLabelText('Seed') as HTMLInputElement).value).toBe('50000');
    fireEvent.click(within(toolbar).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(1));
    expect(sampleRequests[0].sampleFleet).toMatchObject({ content: 'modded', fleetPoints: 200, level: 50, seed: 50000 });
    releaseSamples();
  }, 90000);

  it('generates the fleet into the slot columns with a card per ship and the share each slot got', async () => {
    const detail = await openVanillaPlan(GAZE_BATTERY);
    const toolbar = getLabelled('Generate fleet', detail);

    expect((within(toolbar).getByLabelText('Fleet type') as HTMLInputElement).value).toBe('patrol small');
    fireEvent.click(within(toolbar).getByText('Generate'));
    expect(await within(detail).findByText('Building the fleet...')).toBeTruthy();
    expect(sampleRequests).toEqual([
      {
        sampleFleet: {
          content: 'vanilla',
          plan: GAZE_BATTERY,
          faction: 'sindrian_diktat',
          gates: 'met',
          fleetType: 'patrolSmall',
          level: 50,
          seed: 1,
          fleetPoints: 200,
        },
      },
    ]);
    releaseSamples();

    await findLabelled('Ship eagle#0', detail);
    expect(shipNames(getLabelled('Slot beam_anchor', detail))).toEqual(['eagle#0', 'executor#1']);
    expect(shipNames(getLabelled('Slot objective_runner', detail))).toEqual(['brawler#2']);
    expect(shipNames(getLabelled('Slot hil_brawler', detail))).toEqual([]);
    expect(shipNames(getLabelled('Slot unslotted', detail))).toEqual(['kite#3']);
    expect(getLabelled('beam_anchor actual share', detail).textContent).toBe('got 50%');
    expect(getLabelled('hil_brawler actual share', detail).textContent).toBe('got 0%');
    expect(getLabelled('Unslotted share', detail).textContent).toBe('1 ship, 25% of DP');
    expect(getLabelled('Fleet summary', detail).textContent).toBe(
      'Seed 1: 4 ships, 80 DP, plan realised 24%, concentration 48% in ballistics, by DP ballistics 40 DP and beams 40 DP.',
    );
  }, 90000);

  it("shows each ship card's officer, buildaround checklist with its weapon shares, gear and tree, and why an unslotted ship fits no slot", async () => {
    const detail = await openVanillaPlan(GAZE_BATTERY);
    await generateFleet(detail);

    const eagle = getLabelled('Ship eagle#0', detail);
    expect(getLabelled('eagle#0 officer', eagle).textContent).toBe('Officer level 5, steady');
    expect(getLabelled("Lion's Gaze met", eagle).textContent).toContain('integrated');
    expect(getLabelled('Additional Beam Splits met', eagle).textContent).not.toContain('integrated');
    expect(getLabelled('beam 62% ≥ 50% met', eagle)).toBeTruthy();
    expect(within(eagle).getByText('fights with beams')).toBeTruthy();

    const executor = getLabelled('Ship executor#1', detail);
    expect(within(executor).getByText('not met')).toBeTruthy();
    expect(getLabelled("Lion's Gaze missed", executor)).toBeTruthy();
    expect(getLabelled('Escort Package, does not apply not applying', executor)).toBeTruthy();
    expect(getLabelled('Shield Arc, 1 of 4, optional not applying', executor)).toBeTruthy();
    expect(getLabelled('beam 32% ≥ 50% missed', executor)).toBeTruthy();
    expect(getLabelled('non-beam + (kinetic or energy damage) 10% ≤ 20% met', executor)).toBeTruthy();
    expect(getLabelled('Xyphos missing missed', executor)).toBeTruthy();
    expect(getLabelled('Dagger, 2 of 3 bays missed', executor)).toBeTruthy();
    expect(within(executor).getByText('fights with non-beam energy weapons, slot wants beams')).toBeTruthy();
    expect(executor.textContent).toContain('Ship Build beam_artillery, artillery role, anchor job');
    expect(getLabelled('Weapons line', executor).textContent).toBe('Weapons: 2× Graviton Beam 1600');
    expect(getLabelled('PD line', executor).textContent).toBe('PD: PD Laser 900');
    expect(executor.textContent).toContain('Tree: Shield Conversion - Omni, Advanced Optics; small nodes 2 beams, 1 midline');
    expect(executor.textContent).toContain('Officer skills: Energy Weapon Mastery (elite)');
    expect(executor.textContent).toContain('dedication 52% · amplification 217% (tags 39%) · spill 0% (tags 0%) · range fit 94% · officer fit 100%');
    expect(queryLabelled('executor#1 nodes', executor)).toBeNull();
    fireEvent.click(getLabelled('All nodes of executor#1', executor));
    expect(getLabelled('executor#1 nodes', executor).textContent).toBe('Advanced Optics, Shield Conversion - Omni, Beam Range, Midline Affinity (charged), Beam Damage');

    const brawler = getLabelled('Ship brawler#2', detail);
    expect(queryLabelled('Buildaround lions_gaze_battery', brawler)).toBeNull();

    const kite = getLabelled('Ship kite#3', detail);
    expect(getLabelled('kite#3 officer', kite).textContent).toBe('No officer, reckless');
    expect(getLabelled('Why no slot', kite).textContent).toBe("Fits no slot:Beam anchor: mounts can't hold beam ≥ 50% (best 10%)Objective runner: no room left");
  }, 90000);

  it('appends another fleet with the next seed to the same columns and counts every shown ship in the shares', async () => {
    const detail = await openVanillaPlan(GAZE_BATTERY);
    const toolbar = getLabelled('Generate fleet', detail);
    await generateFleet(detail);

    fireEvent.click(within(toolbar).getByText('Generate more'));
    await waitFor(() => expect(sampleRequests).toHaveLength(2));
    expect(sampleRequests[1].sampleFleet).toMatchObject({ seed: 2 });
    expect((within(toolbar).getByLabelText('Seed') as HTMLInputElement).value).toBe('2');
    releaseSamples();

    await waitFor(() => expect(shipNames(getLabelled('Slot beam_anchor', detail))).toEqual(['eagle#0', 'executor#1', 'eagle#0', 'executor#1']));
    expect(getLabelled('beam_anchor actual share', detail).textContent).toBe('got 50%');
    expect(getLabelled('Unslotted share', detail).textContent).toBe('2 ships, 25% of DP');
    expect(getLabelled('Fleet summary', detail).textContent).toContain('Seed 2: 4 ships');

    fireEvent.click(within(toolbar).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(3));
    expect(sampleRequests[2].sampleFleet).toMatchObject({ seed: 2 });
    releaseSamples();
    await waitFor(() => expect(shipNames(getLabelled('Slot beam_anchor', detail))).toEqual(['eagle#0', 'executor#1']));
  }, 90000);

  it('builds the fleet and the slot hulls from Modded, offering its factions and naming the mods behind modded gear', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const toolbar = getLabelled('Generate fleet', detail);

    expect(getLabelled('Sample content', detail).textContent).toBe('VanillaModded');
    expect(await findLabelled('Loading the modded content', detail)).toBeTruthy();
    await waitFor(() => expect(moddedContentRequests).toEqual([{ content: 'modded' }]));
    releaseModdedContent();
    await waitFor(() => expect(queryLabelled('Loading the modded content', detail)).toBeNull());

    fireEvent.mouseEnter(getLabelled('Sample content', detail));
    const note = await findLabelled('Sample content note');
    expect(note.textContent).toContain('plus the mods enabled in the Starsector install chosen in the sidebar.');
    expect(note.textContent).toContain('1 mods with ships, weapons or factions loaded from the Starsector install.');
    expect(note.textContent).not.toContain('C:');
    expect(note.textContent).toContain('1 enabled mods add none, so they are left out.');
    expect(note.textContent).toContain('Left out superweapons: never loaded (Superweapons Arsenal).');
    expect(note.textContent).toContain('Enabled but not found: lost_sector.');
    fireEvent.mouseLeave(getLabelled('Sample content', detail));
    fireEvent.click(getLabelled('Faction', toolbar));
    expect(await screen.findByRole('option', { name: 'Abyssal (rat_abyssals_sim)' }, LOAD_TIMEOUT)).toBeTruthy();
    expect(screen.getByRole('option', { name: "Lion's Guard" })).toBeTruthy();
    fireEvent.click(screen.getByRole('option', { name: 'Legio Infernalis' }));
    await waitFor(() => expect(slotHullsRequests.at(-1)).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis' }));
    fireEvent.click(within(toolbar).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(1));
    expect(sampleRequests[0].sampleFleet).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis', plan: GAZE_BATTERY });
    releaseSamples();

    const nelson = await findLabelled('Ship nelson#0', detail);
    fireEvent.mouseEnter(within(getLabelled('nelson#0 hull', nelson)).getByText('Nelson'));
    expect(await screen.findByText('From Tahlan Shipworks')).toBeTruthy();
    expect(getLabelled('Weapons line', nelson).textContent).toBe('Weapons: Lance 900');
    fireEvent.mouseEnter(within(nelson).getByText('scripted weapons').closest('.mantine-Badge-root') as HTMLElement);
    expect(await screen.findByText(/count only the weapons' data/)).toBeTruthy();
    fireEvent.mouseEnter(within(nelson).getByText('scripted hull mods').closest('.mantine-Badge-root') as HTMLElement);
    expect(await screen.findByText(/^Tahlan Integration\. Its built-in hull mods run their own scripts/)).toBeTruthy();

    fireEvent.click(within(getLabelled('Sample content', detail)).getByText('Vanilla'));
    fireEvent.click(within(toolbar).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(2));
    expect(sampleRequests[1].sampleFleet).toMatchObject({ content: 'vanilla', faction: 'sindrian_diktat' });
    releaseSamples();
  }, 90000);

  it('rolls only vanilla factions under Vanilla, asks no hull facts for modded ones and can switch back when none is left', async () => {
    moddedTech = [IRON_LEGION];
    const elitePlans = PLAN_FILES[ELITE_PLANS_FILE];
    server?.writeProjectFile(ELITE_PLANS_FILE, elitePlans.replace('siege_line,15,', 'siege_line,73,').replace('daggerstorm,50,', 'daggerstorm,60,'));
    await openPage();
    await waitFor(() => expect(getLabelled(`Plan ${DAGGERSTORM}`).textContent).toContain('Iron Legion'), LOAD_TIMEOUT);
    expect(factsRequest.find((plan) => plan.id === DAGGERSTORM)?.factions).not.toContain('iron_legion');

    fireEvent.click(getLabelled(`Open ${DAGGERSTORM}`));
    const daggerstorm = await findLabelled(`Plan detail ${DAGGERSTORM}`);
    fireEvent.click(within(getLabelled('Sample content', daggerstorm)).getByText('Vanilla'));
    fireEvent.click(getLabelled('Faction', getLabelled('Generate fleet', daggerstorm)));
    expect(await screen.findByRole('option', { name: 'Sindrian Diktat' })).toBeTruthy();
    expect(screen.queryByRole('option', { name: 'Iron Legion' })).toBeNull();

    const siegeLine = await openPlanFromCards(SIEGE_LINE);
    fireEvent.click(within(getLabelled('Sample content', siegeLine)).getByText('Vanilla'));
    expect(await within(siegeLine).findByText('No vanilla faction is within reach of its tech.')).toBeTruthy();
    fireEvent.click(within(getLabelled('Sample content', siegeLine)).getByText('Modded'));
    await waitFor(() => expect(slotHullsRequests.at(-1)).toMatchObject({ content: 'modded', plan: SIEGE_LINE, faction: 'iron_legion' }));
  }, 90000);

  it('keeps a card under the faction filter while its tech is being typed', async () => {
    const cards = await openPage();
    await pick('Faction filter', 'Hegemony');
    await waitFor(() => expect(planIds(cards)).toEqual([SIEGE_LINE]));

    fireEvent.change(getLabelled(`${SIEGE_LINE} tech`), { target: { value: '8' } });
    fireEvent.change(getLabelled(`${SIEGE_LINE} tech`), { target: { value: '80' } });
    expect(planIds(cards)).toEqual([SIEGE_LINE]);
    fireEvent.blur(getLabelled(`${SIEGE_LINE} tech`));
    await waitFor(() => expect(planIds(cards)).toEqual([]));
  }, 90000);

  it('reads a faction tech changed on disk when the page reloads its files', async () => {
    await openPage();
    await waitFor(() => expect(getLabelled(`Plan ${SIEGE_LINE}`).textContent).toContain('Hegemony, Pirates'), LOAD_TIMEOUT);

    server?.writeProjectFile(FACTION_TECH_FILE, PLAN_FILES[FACTION_TECH_FILE].replace('hegemony,yes,,', 'hegemony,yes,90,'));
    fireEvent.click(screen.getByRole('button', { name: 'Reload from disk' }));

    await waitFor(() => expect(getLabelled(`Plan ${SIEGE_LINE}`).textContent).not.toContain('Hegemony'), LOAD_TIMEOUT);
    expect(getLabelled(`Plan ${UNFIT_PLAN}`).textContent).toContain('Hegemony, Tri-Tachyon');
  }, 90000);

  it('says why the factions could not be read and asks again on Retry', async () => {
    factionTechFails = true;
    renderWithProviders(<NpcPlansPage />);
    expect((await findLabelled('Faction tech problem')).textContent).toBe(TECH_FAILURE);

    factionTechFails = false;
    fireEvent.click(screen.getByRole('button', { name: 'Retry' }));
    await waitFor(() => expect(getLabelled(`Plan ${SIEGE_LINE}`).textContent).toContain('Hegemony, Pirates'), LOAD_TIMEOUT);
    expect(queryLabelled('Faction tech problem')).toBeNull();
  }, 90000);

  it('generates a plan for a modded faction under Modded', async () => {
    const detail = await openPlan(SIEGE_LINE);
    const toolbar = getLabelled('Generate fleet', detail);

    await waitFor(() => expect(moddedContentRequests).toEqual([{ content: 'modded' }]));
    releaseModdedContent();
    await waitFor(() => expect(queryLabelled('Loading the modded content', detail)).toBeNull());
    fireEvent.click(getLabelled('Faction', toolbar));
    fireEvent.click(await screen.findByRole('option', { name: 'Legio Infernalis' }, LOAD_TIMEOUT));
    fireEvent.click(within(toolbar).getByText('Generate'));

    await waitFor(() => expect(sampleRequests).toHaveLength(1));
    expect(sampleRequests[0].sampleFleet).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis', plan: SIEGE_LINE });
    releaseSamples();
  }, 90000);
});
