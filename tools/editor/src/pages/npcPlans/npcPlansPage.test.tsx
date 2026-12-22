import { cleanup, fireEvent, screen, waitFor, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { findLabelled, getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { startTestServer, type TestServer } from '../../test/testServer.ts';
import type { BuildPlanFacts, HullFacts, PlanFactsRequest } from './model/facts.ts';
import type { ModdedContent, SampleBuildaround, SampleFleet, SampleFleetResult, SampleShip, SlotExamplesResult } from './model/sampleFleets.ts';
import { NpcPlansPage } from './NpcPlansPage.tsx';

const LOAD_TIMEOUT = { timeout: 30000 };
const PROJECT_FILES = [
  'tools/editor_vocabulary.json',
  'data/config/exiledSector/npc_build_plans.csv',
  'data/config/exiledSector/npc_ship_builds.csv',
  'data/config/exiledSector/npc_buildarounds.csv',
  'data/config/exiledSector/npc_roles.csv',
  'data/config/exiledSector/npc_jobs.csv',
  'data/config/exiledSector/npc_elite_plans.csv',
  'data/skilltrees/skill_types.json',
];
const UNFIT_SLOT = 'phase_support';
const UNFIT_BUILD = 'phase_support';
const GAZE_BATTERY = 'diktat_gaze_battery';
const GAZE_BATTERY_HULLS = ['onslaught', 'champion', 'conquest', 'odyssey', 'paragon'];
const SIEGE_LINE = 'hegemony_siege_line';
const KNOWN_WEAPON = 'hellbore';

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
    factionNames: { tritachyon: 'Tri-Tachyon', hegemony: 'Hegemony', sindrian_diktat: 'Sindrian Diktat', lions_guard: "Lion's Guard", pirates: 'pirates' },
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
                hulls: build.id === UNFIT_BUILD ? [] : plan.id === GAZE_BATTERY ? GAZE_BATTERY_HULLS : ['onslaught'],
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

const BUILDAROUND_MET: SampleBuildaround = {
  id: 'lions_gaze_battery',
  met: true,
  missingNodes: [],
  missingWings: [],
  weaponRules: [{ rule: 'beam>=0.5', share: 0.62, met: true }],
};
const BUILDAROUND_NOT_MET: SampleBuildaround = {
  id: 'lions_gaze_battery',
  met: false,
  missingNodes: [{ id: 'lions_gaze', name: "Lion's Gaze" }],
  missingWings: ['xyphos_wing'],
  weaponRules: [
    { rule: 'beam>=0.5', share: 0.32, met: false },
    { rule: 'non_beam+(kinetic|energy_damage)<=0.2', share: 0.1, met: true },
  ],
};

function sampleShip(name: string, hullName: string, slot: string, mainGroup: string, matchesSlot: boolean, buildaround: SampleBuildaround | null = BUILDAROUND_MET): SampleShip {
  return {
    name,
    hullId: hullName.toLowerCase(),
    hullName,
    hullSize: 'CRUISER',
    dp: 20,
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
  return { realised: 0.24, concentration: 0.48, concentratedGroup: 'ballistic', dpByGroup: { ballistic: 40, beam: 20 }, ships };
}

const FLEET_RESULT: Omit<SampleFleetResult, 'content'> = {
  elitePlanId: GAZE_BATTERY,
  elite: sampleFleet([
    sampleShip('eagle#0', 'Eagle', 'beam_anchor', 'beam', true),
    sampleShip('executor#1', 'Executor', 'beam_anchor', 'non_beam_energy', false, BUILDAROUND_NOT_MET),
    { ...sampleShip('brawler#2', 'Brawler', 'line_holder', 'ballistic', true, null), build: 'ballistic_line' },
  ]),
  plain: sampleFleet([sampleShip('eagle#0', 'Eagle', 'beam_anchor', 'ballistic', false)]),
  millis: 2400,
};

const EXAMPLES_RESULT: Omit<SlotExamplesResult, 'content'> = {
  fittingHulls: 3,
  turnedAwayHulls: 2,
  ships: [sampleShip('executor#0', 'Executor', 'beam_anchor', 'beam', true), sampleShip('falcon#1', 'Falcon', 'beam_anchor', 'ballistic', false)],
  millis: 700,
};

const MODDED_SHIP: SampleShip = {
  ...sampleShip('nelson#0', 'Nelson', 'beam_anchor', 'beam', true),
  mod: 'Tahlan Shipworks',
  scriptedWeapons: true,
  weapons: [{ id: 'tahlan_lance', name: 'Lance', range: 900, group: 'beam', pointDefense: false, mod: 'Tahlan Shipworks', scripted: true }],
};

const MODDED_FLEET_RESULT: Omit<SampleFleetResult, 'content'> = { ...FLEET_RESULT, elite: sampleFleet([MODDED_SHIP]) };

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
  slotExamples?: Record<string, unknown>;
  sampleContent?: Record<string, unknown>;
}

const sampleRequests: SampleRequest[] = [];
let factsRequest: PlanFactsRequest[] = [];
let releaseSamples: () => void = () => undefined;

function jsonResponse(body: unknown): Response {
  return new Response(JSON.stringify(body), { status: 200, headers: { 'content-type': 'application/json' } });
}

beforeEach(() => {
  server = startTestServer(PROJECT_FILES);
  sampleRequests.length = 0;
  factsRequest = [];
  const serverFetch = globalThis.fetch;
  vi.stubGlobal('fetch', async (input: RequestInfo | URL, init?: RequestInit) => {
    if (String(input) !== '/api/describe') {
      return serverFetch(input, init);
    }
    const request = JSON.parse(String(init?.body)) as SampleRequest & { buildPlanFacts?: { plans: PlanFactsRequest[] } };
    if (request.buildPlanFacts) {
      factsRequest = request.buildPlanFacts.plans;
      return jsonResponse(stubFacts(request.buildPlanFacts.plans));
    }
    sampleRequests.push(request);
    await new Promise<void>((resolve) => {
      releaseSamples = resolve;
    });
    if (request.sampleContent) {
      return jsonResponse(MODDED_CONTENT);
    }
    if (request.sampleFleet) {
      return jsonResponse(request.sampleFleet.content === 'modded' ? MODDED_FLEET_RESULT : FLEET_RESULT);
    }
    return jsonResponse(EXAMPLES_RESULT);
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
  await screen.findByText(/^\d+ warnings$/, undefined, LOAD_TIMEOUT);
  return cards;
}

async function openPlan(planId: string): Promise<HTMLElement> {
  await openPage();
  fireEvent.click(getLabelled(`Open ${planId}`));
  return findLabelled(`Plan detail ${planId}`);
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

describe('NPC plans page', () => {
  it('shows each plan as coloured slot bars whose length is the share and whose text describes the slot, and narrows the cards to one faction', async () => {
    const cards = await openPage();

    expect(planIds(cards)).toHaveLength(17);
    const gazeBatteryFacts = factsRequest.find((plan) => plan.id === GAZE_BATTERY);
    expect(gazeBatteryFacts?.builds.map((build) => build.id)).toEqual(['beam_artillery', 'beam_brawler', 'beam_escort', 'ballistic_line']);
    expect(gazeBatteryFacts?.builds[0]).toEqual({ id: 'beam_artillery', hulls: 'cruiser; capital', main: 'beam', complement: 'missile' });
    expect(factsRequest.find((plan) => plan.id === 'derelict_mothership_swarm')?.builds.map((build) => build.id)).toEqual(['fleet_carrier', 'pd_line']);
    const gazeBattery = getLabelled(`Plan ${GAZE_BATTERY}`);
    expect(within(gazeBattery).getByText('Gaze Battery')).toBeTruthy();
    expect(within(gazeBattery).getByText("Sindrian Diktat, Lion's Guard")).toBeTruthy();
    expect(getLabelled(`${GAZE_BATTERY} beam_anchor bar text`).textContent).toBe(
      'Beam anchor, 30-50%: cruisers and capitals, long range, beams with missiles. Buildaround Lions gaze battery. Fits Champion, Conquest, Odyssey +2',
    );
    expect(getLabelled(`${GAZE_BATTERY} line_holder bar text`).textContent).toBe(
      'Line holder, the rest: any hull, mid range, ballistics. Fits Champion, Conquest, Odyssey +2',
    );
    expect(width(`${GAZE_BATTERY} beam_anchor smallest share`)).toBe('30%');
    expect(width(`${GAZE_BATTERY} beam_anchor largest share`)).toBe('50%');
    expect(width(`${GAZE_BATTERY} line_holder smallest share`)).toBe('0%');
    expect(width(`${GAZE_BATTERY} line_holder largest share`)).toBe('35%');
    expect(within(getLabelled(`Plan ${SIEGE_LINE}`)).getByText('Hegemony, any faction')).toBeTruthy();
    expect(screen.queryByText('Save to project')).toBeNull();
    expect(screen.queryByText('Add plan')).toBeNull();
    expect(queryLabelled(`Copy ${GAZE_BATTERY}`)).toBeNull();

    await pick('Faction filter', 'Tri-Tachyon');
    await waitFor(() => expect(planIds(cards)).toEqual(['tritachyon_phase_ambush', 'tritachyon_pulse_skirmish']));
  }, 90000);

  it('puts a slot warning on its bar in short words with the full sentence on hover', async () => {
    await openPage();

    expect(getLabelled('tritachyon_phase_ambush warnings').textContent).toBe('1 warning');
    const barWarnings = getLabelled(`tritachyon_phase_ambush ${UNFIT_SLOT} warnings`);
    expect(barWarnings.textContent).toBe('no hull fits');
    fireEvent.mouseEnter(barWarnings);
    expect(await screen.findByText('No Tri-Tachyon hull fits')).toBeTruthy();
  }, 90000);

  it('opens a read-only plan detail with the bars, one card per slot and no note for the file', async () => {
    const detail = await openPlan('hegemony_siege_line');

    expect(getLabelled('hegemony_siege_line artillery_anchor bar text', detail).textContent).toContain('Artillery anchor');
    expect(getLabelled('Slot artillery_anchor', detail)).toBeTruthy();
    expect(queryLabelled('Slot note', detail)).toBeNull();
    expect(detail.querySelectorAll('textarea')).toHaveLength(0);
    expect(queryLabelled('Main group')).toBeNull();
    expect(screen.queryByText('Save to project')).toBeNull();

    fireEvent.click(screen.getByText('All plans'));
    expect(await findLabelled('Build plans')).toBeTruthy();
  }, 90000);

  it('shows the elite plan weapon weights beside the slots, telling known weapons from added ones on hover', async () => {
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
    expect(queryLabelled('Weapon weights', await openPlanFromCards('remnant_line_ordo'))).toBeNull();
  }, 90000);

  it('describes each gaze battery slot by its Ship Build in short lines with its hulls, known weapons and buildaround', async () => {
    const detail = await openPlan(GAZE_BATTERY);

    expect(getLabelled('beam_anchor Ship Build beam_artillery', detail).textContent).toContain(
      'Ship Build: beam_artillery, cruisers and capitals, long range, beams with missiles',
    );
    expect(getLabelled('beam_anchor beam_artillery summary', detail).textContent).toBe(
      'Damage: Beams for pressure; missiles for spike and armour cracking.Tree: Artillery role, anchor job, leans to beams, long range and shieldOfficer: Gunnery Implants, Energy Weapon Mastery',
    );
    expect(getLabelled('beam_anchor buildaround', detail).textContent).toBe(
      "Buildaround: Lions gaze batteryRequired nodes: Lion's Gaze, Additional Beam SplitsWeapon rules: beam at least 50%",
    );
    expect(getLabelled('hil_brawler buildaround', detail).textContent).toContain('Required nodes: Safety Overrides, High Scatter Amplifier');
    expect(queryLabelled('line_holder buildaround', detail)).toBeNull();
    expect(getLabelled('graviton_escort slot additions', detail).textContent).toBe('Slot adds tree focus: MissilesSlot adds officer skills: Missile Specialization');
    expect(getLabelled('beam_anchor beam_artillery fitting hulls', detail).textContent).toContain('Paragon · capital · 90% beams');
    expect(getLabelled('beam_anchor beam_artillery known gear', detail).textContent).toContain('Missile: Harpoon MRM');
  }, 90000);

  it('generates the elite fleet for the plan, shows it loading, then groups its ships by slot beside the plain fleet', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const panel = getLabelled('Generate fleet', detail);

    expect(within(panel).getByLabelText('Faction')).toBeTruthy();
    expect((within(panel).getByLabelText('Fleet type') as HTMLInputElement).value).toBe('patrol small');
    expect((within(panel).getByLabelText('Fleet points') as HTMLInputElement).value).toBe('150');
    expect((within(panel).getByLabelText('Seed') as HTMLInputElement).value).toBe('1');
    fireEvent.click(within(panel).getByText('Generate'));

    expect(within(panel).queryByLabelText('Quality')).toBeNull();
    expect(await within(panel).findByText('Building the elite fleet and the plain fleet...')).toBeTruthy();
    expect(sampleRequests).toEqual([
      {
        sampleFleet: {
          content: 'vanilla',
          plan: GAZE_BATTERY,
          faction: 'sindrian_diktat',
          fleetType: 'patrolSmall',
          level: null,
          seed: 1,
          fleetPoints: 150,
        },
      },
    ]);
    releaseSamples();

    expect((await findLabelled('Fleet beam_anchor bar text', panel)).textContent).toBe('Beam anchor, 67% of DP, plan 30-50%: 2 ships, 1 fight with beams');
    expect(width('Fleet beam_anchor smallest share', panel)).toBe('66.7%');
    expect(getLabelled('Fleet hil_brawler bar text', panel).textContent).toBe('HIL brawler, 0% of DP, plan 15-30%: 0 ships');
    expect(getLabelled('Fleet summary', panel).textContent).toBe(
      '3 ships, 60 DP, plan realised 24%, concentration 48% in ballistics.Weapon groups by DP: ballistics 40 DP and beams 20 DP.',
    );
    const executor = getLabelled('Ship executor#1', panel);
    expect(within(executor).getByText('fights with non-beam energy weapons, slot wants beams')).toBeTruthy();
    expect(within(executor).getByText('Lions gaze battery not met')).toBeTruthy();
    expect(executor.textContent).toContain('Ship Build beam_artillery, artillery role, anchor job');
    expect(executor.textContent).toContain("Buildaround: missing Lion's Gaze and Xyphos wing; beam at least 50% (has 32%)");

    expect(within(getLabelled('Ship eagle#0', panel)).getByText('Lions gaze battery met')).toBeTruthy();
    expect(getLabelled('Ship eagle#0', panel).textContent).not.toContain('Buildaround:');
    const brawler = getLabelled('Ship brawler#2', panel);
    expect(brawler.textContent).toContain('Ship Build ballistic_line');
    expect(queryLabelled('Buildaround lions_gaze_battery', brawler)).toBeNull();
    expect(executor.textContent).toContain('Weapons: 2× Graviton Beam 1600');
    expect(executor.textContent).toContain('PD: PD Laser 900');
    expect(executor.textContent).toContain('Tree: Shield Conversion - Omni, Advanced Optics; small nodes 2 beams, 1 midline');
    expect(executor.textContent).toContain('Officer: Energy Weapon Mastery (elite)');
    expect(executor.textContent).toContain('dedication 52% · amplification 217% (tags 39%) · spill 0% (tags 0%) · range fit 94% · officer fit 100%');

    fireEvent.click(within(panel).getByText('Plain fleet'));
    await waitFor(() => expect(getLabelled('Fleet beam_anchor bar text', panel).textContent).toBe('Beam anchor, 100% of DP, plan 30-50%: 1 ship, 0 fight with beams'));
  }, 90000);

  it('rerolls the fleet with a new seed that the slot examples share', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const panel = getLabelled('Generate fleet', detail);

    fireEvent.click(within(panel).getByText('Reroll'));
    await waitFor(() => expect(sampleRequests).toHaveLength(1));
    releaseSamples();

    const rerolledSeed = sampleRequests[0].sampleFleet?.seed;
    expect(rerolledSeed).not.toBe(1);
    expect((within(panel).getByLabelText('Seed') as HTMLInputElement).value).toBe(String(rerolledSeed));
    fireEvent.click(getLabelled('Build hil_brawler examples', detail));
    await waitFor(() => expect(sampleRequests).toHaveLength(2));
    expect(sampleRequests[1].slotExamples).toMatchObject({ plan: GAZE_BATTERY, slot: 'hil_brawler', seed: rerolledSeed, count: 3 });
  }, 90000);

  it('switches both the fleet and the slot examples to Modded, offering its factions and naming the mods behind modded gear', async () => {
    const detail = await openPlan(GAZE_BATTERY);
    const panel = getLabelled('Generate fleet', detail);

    expect(getLabelled('Sample content', detail).textContent).toBe('VanillaModded');
    fireEvent.click(within(getLabelled('Sample content', detail)).getByText('Modded'));
    expect(await findLabelled('Loading the modded content', detail)).toBeTruthy();
    await waitFor(() => expect(sampleRequests).toEqual([{ sampleContent: { content: 'modded' } }]));
    releaseSamples();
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
    fireEvent.click(getLabelled('Faction', panel));
    expect(await screen.findByRole('option', { name: 'Abyssal (rat_abyssals_sim)' }, LOAD_TIMEOUT)).toBeTruthy();
    expect(screen.getByRole('option', { name: "Lion's Guard" })).toBeTruthy();
    fireEvent.click(screen.getByRole('option', { name: 'Legio Infernalis' }));
    fireEvent.click(within(panel).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(2));
    expect(sampleRequests[1].sampleFleet).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis', plan: GAZE_BATTERY });
    releaseSamples();

    const nelson = await findLabelled('Ship nelson#0', panel);
    fireEvent.mouseEnter(within(getLabelled('nelson#0 hull', nelson)).getByText('Nelson'));
    expect(await screen.findByText('From Tahlan Shipworks')).toBeTruthy();
    expect(getLabelled('Weapons line', nelson).textContent).toBe('Weapons: Lance 900');
    fireEvent.mouseEnter(within(nelson).getByText('scripted weapons').closest('.mantine-Badge-root') as HTMLElement);
    expect(await screen.findByText(/count only the weapons' data/)).toBeTruthy();

    fireEvent.click(getLabelled('Build beam_anchor examples', detail));
    await waitFor(() => expect(sampleRequests).toHaveLength(3));
    expect(sampleRequests[2].slotExamples).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis', slot: 'beam_anchor' });
    releaseSamples();

    fireEvent.click(within(getLabelled('Sample content', detail)).getByText('Vanilla'));
    fireEvent.click(within(panel).getByText('Generate'));
    await waitFor(() => expect(sampleRequests).toHaveLength(4));
    expect(sampleRequests[3].sampleFleet).toMatchObject({ content: 'vanilla', faction: 'sindrian_diktat' });
    releaseSamples();
  }, 90000);

  it('generates a plan that rolls for any faction for a modded faction under Modded', async () => {
    const detail = await openPlan(SIEGE_LINE);
    const panel = getLabelled('Generate fleet', detail);

    fireEvent.click(within(getLabelled('Sample content', detail)).getByText('Modded'));
    await waitFor(() => expect(sampleRequests).toEqual([{ sampleContent: { content: 'modded' } }]));
    releaseSamples();
    await waitFor(() => expect(queryLabelled('Loading the modded content', detail)).toBeNull());
    fireEvent.click(getLabelled('Faction', panel));
    fireEvent.click(await screen.findByRole('option', { name: 'Legio Infernalis' }, LOAD_TIMEOUT));
    fireEvent.click(within(panel).getByText('Generate'));

    await waitFor(() => expect(sampleRequests).toHaveLength(2));
    expect(sampleRequests[1].sampleFleet).toMatchObject({ content: 'modded', faction: 'tahlan_legioinfernalis', plan: SIEGE_LINE });
    releaseSamples();
  }, 90000);

  it('builds example ships for one slot with their trees one click away', async () => {
    const detail = await openPlan(GAZE_BATTERY);

    fireEvent.click(getLabelled('Build beam_anchor examples', detail));
    const examples = getLabelled('beam_anchor examples', detail);
    expect(await within(examples).findByText('Building example ships...')).toBeTruthy();
    releaseSamples();

    const falcon = await findLabelled('Ship falcon#1', examples);
    expect(within(examples).getByText('3 hulls fit, 2 turned away by the buildaround, seed 1')).toBeTruthy();
    expect(within(falcon).getByText('Lions gaze battery met')).toBeTruthy();
    expect(falcon.textContent).toContain('Ship Build beam_artillery');
    expect(within(falcon).getByText('fights with ballistics, slot wants beams')).toBeTruthy();
    expect(queryLabelled('falcon#1 nodes', falcon)).toBeNull();
    fireEvent.click(getLabelled('All nodes of falcon#1', falcon));
    expect(getLabelled('falcon#1 nodes', falcon).textContent).toBe(
      'Advanced Optics, Shield Conversion - Omni, Beam Range, Midline Affinity (charged), Beam Damage',
    );
  }, 90000);
});
