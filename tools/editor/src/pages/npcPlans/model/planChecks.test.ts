import { describe, expect, it } from 'vitest';
import { parseCsvTable } from '../../../shared/csv.ts';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { auraItemIds, hullItemLinesOf } from './auras.ts';
import { slotHullIds, type BuildPlanFacts, type HullFacts } from './facts.ts';
import { buildaroundIssues } from './buildaroundChecks.ts';
import type { PlanCheckContext, PlanFaction } from './checkProblems.ts';
import { parseShare, planIssues } from './planChecks.ts';
import { parseBuildaroundsCsv, parseElitePlansCsv, parseWeights, type Buildaround, type BuildPlan, type ElitePlan, type PlanSlot, type ShipBuild, type WeightedEntry } from './plans.ts';
import { blankBuildaround, blankShipBuild, blankSlot } from './testSlots.ts';
import { shipThemeTagIds, skillTypeNamesOf } from './workspace.ts';

const vocabulary = repositoryVocabulary();
const HEGEMONY: PlanFaction = { id: 'hegemony', name: 'Hegemony', vanilla: true };
const IRON_LEGION: PlanFaction = { id: 'iron_legion', name: 'Iron Legion', vanilla: false };
const SHIP_BUILDS: ShipBuild[] = [
  build({ id: 'gun', complement: 'missile', spike: 'missile', treeFocus: 'ballistic:2; long_range:1', officerSkills: 'ballistic_mastery:2' }),
  build({ id: 'line', hulls: 'cruiser; no_phase' }),
  build({ id: 'phase_beam', main: 'beam', hulls: 'phase' }),
  build({ id: 'carrier', main: 'strikecraft', role: 'carrier', job: 'pure_carrier' }),
  build({
    id: 'bad_gun',
    hulls: 'cruiser; wings; no_shields',
    main: 'railgun',
    complement: 'missile; lasers',
    range: 'far',
    role: 'sniper',
    job: '',
    pressure: 'beam',
    treeFocus: 'energy:2; sparkle:1; armour:x',
    officerSkills: 'helmsmanship:1; gunnery:2',
  }),
];
const BUILDAROUNDS: Buildaround[] = [
  blankBuildaround({
    id: 'lions_gaze_battery',
    nodes: 'lions_gaze; additional_beam_splits; safety_overrides (Integrated); lions_gaze|additional_beam_splits (cruiser, capital, if eligible)',
    wings: 'xyphos_wing',
    personality: 'reckless',
    weapons: 'beam>=0.5; missile<=0.15; close<=0.2; burst>=0; non_beam+(kinetic|energy_damage)>=0.2; missile + high_explosive<=0.1',
    lean: 'disable:4; long_range:1',
    treeFocus: 'ballistic:2; burst:1',
    officerSkills: 'field_modulation',
    affinity: 'high_tech',
  }),
  blankBuildaround({
    id: 'odd_rules',
    nodes: 'lions_gaze; made_up_node (cruiser); safety_overrides; lions_gaze|made_up_alternative; escort_package (if eligble); heavy_armor (destroyer; safety_overrides (arc 400); safety_overrides (chance 2); safety_overrides|',
    personality: 'brave',
    weapons: 'beam>0.5; lasers>=0.5; missile<=1.5; energy>=lots; non_beam+(kinetic|lasers)>=0.6; missile++kinetic>=0.1; beam+over_700>=0.5; over_far>=0.5',
    lean: 'disable:4; sparkle:1',
    treeFocus: 'ballistic:x',
    officerSkills: 'field_modulation; gunnery',
    affinity: 'hi_tech',
    hulls: 'capital; titan',
    root: 'hi_tech',
    wingRole: 'gunboat',
    dMods: '6',
  }),
  blankBuildaround({
    id: 'odd_grants',
    nodes: 'lions_gaze; additional_beam_splits|safety_overrides',
    criticalStrikeChance: '120',
    auraCount: '2',
    auraShips: '0',
    auras: 'unique_clarity:lots',
  }),
  blankBuildaround({ id: 'too_many_auras', nodes: 'lions_gaze', criticalStrikeChance: '20', auraCount: '4', auraShips: '2', auras: 'unique_clarity:2' }),
  blankBuildaround({ id: 'decimal_auras', nodes: 'lions_gaze', auraCount: '2.0', auraShips: '1.0', auras: 'unique_clarity; unique_clarty:1' }),
  blankBuildaround({ id: 'repeated_nodes', nodes: 'lions_gaze; lions_gaze (capital); lions_gaze|safety_overrides; lions_gaze|safety_overrides (integrated)' }),
  blankBuildaround({ id: 'odd_wings', nodes: 'lions_gaze', wings: 'xyphos_wing; dagger_wing (every bay); talon_wing (every bay); perdition_wing (two bays)', wingRole: 'bomber' }),
  blankBuildaround({ id: 'no_nodes', nodes: '', weapons: '' }),
];
const context: PlanCheckContext = {
  npcPlans: vocabulary.npcPlans,
  shipThemeTags: new Set(['ballistic', 'energy', 'beam', 'missile', 'armour', 'strikecraft', 'hull']),
  roleIds: new Set(['artillery', 'brawler', 'carrier']),
  jobIds: new Set(['anchor', 'line', 'pure_carrier']),
  auraIds: new Set(['unique_clarity']),
  elitePlans: new Map([
    ['siege_line', elitePlan('siege_line', [{ id: 'hellbore', weight: '2' }])],
    [
      'odd_weights',
      elitePlan('odd_weights', [
        { id: 'gauss', weight: '1.5' },
        { id: 'not_a_gun', weight: '2' },
        { id: 'hellbore', weight: '0' },
      ]),
    ],
    ['odd_splash', { ...elitePlan('odd_splash', []), splashChance: '1.5' }],
    ['odd_tech', { ...elitePlan('odd_tech', []), tech: '140' }],
    ['blank_weight', elitePlan('blank_weight', [{ id: 'hellbore', weight: '' }])],
    [
      'odd_leans',
      {
        ...elitePlan('odd_leans', []),
        roles: parseWeights('brawler:2; sniper:1'),
        weaponBias: parseWeights('burst:1; sparkle:1'),
        treeFocus: parseWeights('armour:2; glitter:1'),
        officerSkills: parseWeights('helmsmanship:x; gunnery:1'),
        auras: 'unique_clarity:1; unique_claritty:1',
      },
    ],
    ['set_splash', { ...elitePlan('set_splash', []), splashChance: '0.3' }],
  ]),
  factionsByPlan: new Map(['siege_line', 'odd_weights', 'odd_splash', 'odd_tech', 'set_splash'].map((planId) => [planId, [HEGEMONY]])),
  shipBuilds: new Map(SHIP_BUILDS.map((shipBuild) => [shipBuild.id, shipBuild])),
  buildarounds: new Map(BUILDAROUNDS.map((buildaround) => [buildaround.id, buildaround])),
  skillTypeNames: new Map([
    ['lions_gaze', "Lion's Gaze"],
    ['additional_beam_splits', 'Additional Beam Splits'],
    ['safety_overrides', 'Safety Overrides'],
  ]),
};

function build(fields: Partial<ShipBuild>): ShipBuild {
  return blankShipBuild({ role: 'brawler', job: 'line', ...fields });
}

function elitePlan(id: string, weaponWeights: WeightedEntry[]): ElitePlan {
  return {
    id,
    tech: '15',
    weaponWeights,
    roles: [],
    weaponBias: [],
    treeFocus: [],
    officerSkills: [],
    splashChance: '',
    auras: '',
  };
}

function slot(fields: Partial<PlanSlot>): PlanSlot {
  return blankSlot({ slot: 'line', builds: 'line', share: 'rest', ...fields });
}

function messages(plan: BuildPlan, facts: BuildPlanFacts | null = null): string[] {
  return planIssues(plan, [plan], context, facts).map((issue) => (issue.slotIndex === null ? issue.message : `${issue.slotIndex}: ${issue.message}`));
}

describe('build plan checks', () => {
  it('reads shares as one target, a target marked optional or the rest', () => {
    const words = { restShare: 'rest', optionalShare: 'optional' };
    expect(parseShare(' 0.3 ', words)).toEqual({ target: 0.3, optional: false, rest: false });
    expect(parseShare('0.1 optional', words)).toEqual({ target: 0.1, optional: true, rest: false });
    expect(parseShare('rest', words)).toEqual({ target: 0, optional: false, rest: true });
    expect(parseShare('', words)).toBeNull();
    expect(parseShare('0.2-0.4', words)).toBeNull();
    expect(parseShare('1.2', words)).toBeNull();
  });

  it('passes a plan whose slots name known Ship Builds and buildarounds and whose shares can make up the fleet', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [
        slot({ slot: 'gun', share: '0.4', builds: 'gun; line', treeFocus: 'missile:1', officerSkills: 'helmsmanship:0.5', buildaround: 'lions_gaze_battery' }),
        slot({ slot: 'line', share: 'rest' }),
      ],
    };
    expect(messages(plan)).toEqual([]);
  });

  it('runs the field checks on each Ship Build of a slot, naming the build', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [slot({ slot: 'gun', share: '0.6', builds: 'bad_gun' }), slot({ slot: 'gun', share: '0.5' })],
    };
    expect(messages(plan)).toEqual([
      'The targets add up to 110%',
      '0: Ship Build bad_gun: Hulls "wings" is not a hull size or hull fact',
      '0: Ship Build bad_gun: Hulls "no_shields" is not a hull size or hull fact',
      '0: Ship Build bad_gun: Main group "railgun" is not a weapon group, so the game skips the build',
      '0: Ship Build bad_gun: Complement "lasers" is not a weapon group',
      "0: Ship Build bad_gun: Pressure uses beams, which the build doesn't mount",
      "0: Ship Build bad_gun: Tree focus leans to energy, which the build doesn't mount",
      '0: Ship Build bad_gun: Range "far" is not close, mid or long',
      '0: Ship Build bad_gun: Role "sniper" is not in npc_roles.csv',
      '0: Ship Build bad_gun: No job',
      '0: Ship Build bad_gun: Tree focus "sparkle" is not a theme or NPC tag',
      '0: Ship Build bad_gun: Tree focus entry "armour:x" needs a weight of 0 or more',
      '0: Ship Build bad_gun: Officer skill "gunnery" is not one the NPC builder manages',
      '1: A slot above is also gun, so the game skips this one',
    ]);
  });

  it("flags slots without Ship Builds, unknown builds and buildarounds, and the slot's own unknown weights", () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [
        slot({ slot: 'empty', share: '0.1', builds: '' }),
        slot({ slot: 'mystery', share: '0.1', builds: 'line; ghost_build', buildaround: 'ghost_rules' }),
        slot({ slot: 'extras', share: 'rest', builds: 'gun', treeFocus: 'energy:1; sparkle:1', officerSkills: 'gunnery:1' }),
      ],
    };
    expect(messages(plan)).toEqual([
      '0: The slot names no Ship Build, so no ship joins it',
      '1: Ship Build "ghost_build" is not in npc_ship_builds.csv',
      '1: Buildaround "ghost_rules" is not in npc_buildarounds.csv',
      '2: Tree focus "sparkle" is not a theme or NPC tag',
      '2: Officer skill "gunnery" is not one the NPC builder manages',
      "2: Tree focus leans to energy, which the slot's Ship Builds don't mount",
    ]);
  });

  it("reads a slot's buildarounds as a weighted list and flags bad weights and unknown ids in it", () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [slot({ slot: 'line', share: 'rest', builds: 'gun', buildaround: 'lions_gaze_battery:2; ghost_rules:1; lions_gaze_battery:x' })],
    };
    expect(messages(plan)).toEqual([
      '0: Buildaround "ghost_rules" is not in npc_buildarounds.csv',
      '0: Buildaround entry "lions_gaze_battery:x" needs a weight of 0 or more',
    ]);
  });

  it('flags a bad wing entry, a second wing in every bay and a wing role beside one', () => {
    const plan: BuildPlan = { id: 'siege_line', slots: [slot({ slot: 'odd', share: 'rest', buildaround: 'odd_wings' })] };
    expect(messages(plan)).toEqual([
      '0: Buildaround odd_wings: Wing "talon_wing (every bay)" is not a wing id, which one wing may follow with (every bay)',
      '0: Buildaround odd_wings: Wing "perdition_wing (two bays)" is not a wing id, which one wing may follow with (every bay)',
      '0: Buildaround odd_wings: Wing role "bomber" does nothing, as dagger_wing already fills every bay',
    ]);
  });

  it('flags a base crit, aura count or aura ships the game cannot read, and auras on ships with Safety Overrides', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [slot({ slot: 'odd', share: '0.5', buildaround: 'odd_grants' }), slot({ slot: 'many', share: 'rest', buildaround: 'too_many_auras' })],
    };
    expect(messages(plan)).toEqual([
      '0: Buildaround odd_grants: Base crit "120" is not a percentage from 0 to 100',
      '0: Buildaround odd_grants: Aura ships "0" is not a whole number of 1 or more',
      '0: Buildaround odd_grants: A ship with Safety Overrides carries no auras',
      '0: Buildaround odd_grants: Aura entry "unique_clarity:lots" needs a weight of 0 or more',
      '1: Buildaround too_many_auras: Auras "4" is not a whole number from 0 to 3',
    ]);
  });

  it('flags aura counts and aura ships written with a decimal, which the game cannot read, and auras that are no aura item', () => {
    const plan: BuildPlan = { id: 'siege_line', slots: [slot({ buildaround: 'decimal_auras' })] };
    expect(messages(plan)).toEqual([
      '0: Buildaround decimal_auras: Auras "2.0" is not a whole number from 0 to 3',
      '0: Buildaround decimal_auras: Aura ships "1.0" is not a whole number of 1 or more',
      '0: Buildaround decimal_auras: Aura "unique_clarty" is not an aura item in hull_items.csv',
    ]);
  });

  it('flags the same node type listed twice in one buildaround', () => {
    const plan: BuildPlan = { id: 'siege_line', slots: [slot({ buildaround: 'repeated_nodes' })] };
    expect(messages(plan)).toEqual([
      '0: Buildaround repeated_nodes: Node "lions_gaze (capital)" lists lions_gaze a second time, and the game keeps only the first',
      '0: Buildaround repeated_nodes: Node "lions_gaze|safety_overrides (integrated)" lists lions_gaze|safety_overrides a second time, and the game keeps only the first',
    ]);
  });

  it("flags an archetype's unknown roles, weapon bias tags, tree focus tags, officer skills and auras", () => {
    expect(messages({ id: 'odd_leans', slots: [slot({})] })).toEqual([
      'Role "sniper" is not in npc_roles.csv',
      'Weapon bias "sparkle" is not a weapon bias tag',
      'Tree focus "glitter" is not a theme or NPC tag',
      'Officer skill entry "helmsmanship:x" needs a weight of 0 or more',
      'Officer skill "gunnery" is not one the NPC builder manages',
      'Aura "unique_claritty" is not an aura item in hull_items.csv',
    ]);
    expect(messages({ id: 'blank_weight', slots: [slot({})] })).toEqual([]);
  });

  it('flags bad buildaround nodes, personalities, weapon rules, weapon lean, tree focus, hull sizes and roots, and a buildaround without nodes', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [slot({ slot: 'odd', share: '0.5', buildaround: 'odd_rules' }), slot({ slot: 'bare', share: 'rest', buildaround: 'no_nodes' })],
    };
    expect(messages(plan)).toEqual([
      '0: Buildaround odd_rules: Node "made_up_node" is not a skill tree node type in skill_types.json',
      '0: Buildaround odd_rules: Node "made_up_alternative" is not a skill tree node type in skill_types.json',
      '0: Buildaround odd_rules: Node "escort_package" is not a skill tree node type in skill_types.json',
      '0: Buildaround odd_rules: Node "escort_package (if eligble)" names ship fact "eligble", which is neither a fact id of npc_node_tags.csv nor shield_hull, armour_hull or phase_hull',
      '0: Buildaround odd_rules: Node "heavy_armor (destroyer" is not a node type, or node types joined by |, optionally followed in one pair of brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact, with at most one ship fact, one of shield_hull, armour_hull and phase_hull, and no arc beside optional',
      '0: Buildaround odd_rules: Node "safety_overrides (arc 400)" is not a node type, or node types joined by |, optionally followed in one pair of brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact, with at most one ship fact, one of shield_hull, armour_hull and phase_hull, and no arc beside optional',
      '0: Buildaround odd_rules: Node "safety_overrides (chance 2)" is not a node type, or node types joined by |, optionally followed in one pair of brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact, with at most one ship fact, one of shield_hull, armour_hull and phase_hull, and no arc beside optional',
      '0: Buildaround odd_rules: Node "safety_overrides|" is not a node type, or node types joined by |, optionally followed in one pair of brackets by hull sizes, if eligible, integrated, optional, arc followed by up to 360 degrees, chance followed by a share from 0 to 1 or if followed by a ship fact, with at most one ship fact, one of shield_hull, armour_hull and phase_hull, and no arc beside optional',
      '0: Buildaround odd_rules: Personality "brave" is not aggressive, cautious, reckless, steady or timid',
      '0: Buildaround odd_rules: Weapon rule "beam>0.5" is not property>=share or property<=share, with properties joined by + or grouped as (a|b)',
      '0: Buildaround odd_rules: Weapon rule "lasers>=0.5" names "lasers", which is not a weapon group, range band, range threshold such as over_700, damage type, missile guidance or weapon axis',
      '0: Buildaround odd_rules: Weapon rule "missile<=1.5" has share 1.5, which is not from 0 to 1',
      '0: Buildaround odd_rules: Weapon rule "energy>=lots" has share lots, which is not from 0 to 1',
      '0: Buildaround odd_rules: Weapon rule "non_beam+(kinetic|lasers)>=0.6" names "lasers", which is not a weapon group, range band, range threshold such as over_700, damage type, missile guidance or weapon axis',
      '0: Buildaround odd_rules: Weapon rule "missile++kinetic>=0.1" is not property>=share or property<=share, with properties joined by + or grouped as (a|b)',
      '0: Buildaround odd_rules: Weapon rule "over_far>=0.5" names "over_far", which is not a weapon group, range band, range threshold such as over_700, damage type, missile guidance or weapon axis',
      '0: Buildaround odd_rules: Lean "sparkle" is not a weapon bias tag',
      '0: Buildaround odd_rules: Tree focus entry "ballistic:x" needs a weight of 0 or more',
      '0: Buildaround odd_rules: Officer skill "gunnery" is not one the NPC builder manages',
      '0: Buildaround odd_rules: Affinity "hi_tech" is not low_tech, midline or high_tech',
      '0: Buildaround odd_rules: Hull size "titan" is not frigate, destroyer, cruiser or capital',
      '0: Buildaround odd_rules: Root "hi_tech" is not low_tech, midline or high_tech',
      '0: Buildaround odd_rules: Wing role "gunboat" is not assault, bomber, fighter, interceptor or support',
      '0: Buildaround odd_rules: D-mods "6" is not a whole number from 0 to 5',
      '1: Buildaround no_nodes: Names no node type, so the game skips it',
    ]);
    expect(planIssues(plan, [plan], context, null).map((issue) => issue.short)).toEqual([
      'unknown buildaround node',
      'unknown buildaround node',
      'unknown buildaround node',
      'unknown ship fact',
      'bad buildaround node',
      'bad buildaround node',
      'bad buildaround node',
      'bad buildaround node',
      'unknown personality',
      'bad weapon rule',
      'unknown weapon rule property',
      'bad weapon rule share',
      'bad weapon rule share',
      'unknown weapon rule property',
      'bad weapon rule',
      'unknown weapon rule property',
      'unknown lean',
      'bad tree focus',
      'unknown officer skill',
      'unknown affinity',
      'unknown hull size',
      'unknown root',
      'unknown wing role',
      'bad d-mod count',
      'no buildaround nodes',
    ]);
  });

  it('finds no problem in the buildarounds and elite plans of the repository', () => {
    const elitePlans = parseElitePlansCsv(readRepositoryFile('data/config/exiledSector/npc_elite_plans.csv', { stripByteOrderMark: true }));
    const repositoryContext: PlanCheckContext = {
      ...context,
      shipThemeTags: new Set(shipThemeTagIds(vocabulary)),
      roleIds: new Set(parseCsvTable(readRepositoryFile('data/config/exiledSector/npc_roles.csv')).rows.map((cells) => cells[0])),
      auraIds: new Set(auraItemIds(hullItemLinesOf(readRepositoryFile('data/config/exiledSector/hull_items.csv'), readRepositoryFile('data/config/exiledSector/item_modifiers.csv')))),
      elitePlans: new Map(elitePlans.map((plan) => [plan.id, plan])),
      skillTypeNames: skillTypeNamesOf(readRepositoryFile('data/skilltrees/skill_types.json')),
    };
    const buildarounds = parseBuildaroundsCsv(readRepositoryFile('data/config/exiledSector/npc_buildarounds.csv', { stripByteOrderMark: true })).records;
    expect(buildarounds.length).toBeGreaterThan(0);
    expect(buildarounds.flatMap((buildaround) => buildaroundIssues(buildaround, repositoryContext)).map((found) => found.message)).toEqual([]);
    expect(elitePlans.length).toBeGreaterThan(0);
    const planMessages = elitePlans.flatMap(({ id }) => {
      const plan = { id, slots: [slot({})] };
      return planIssues(plan, [plan], repositoryContext, null).filter((issue) => issue.slotIndex === null);
    });
    expect(planMessages.map((issue) => issue.message)).toEqual([]);
  });

  it('flags shares that cannot fill the fleet, a second rest slot and plan ids that match no elite plan', () => {
    expect(messages({ id: 'mystery_fleet', slots: [slot({ slot: 'a', share: '0.4' }), slot({ slot: 'b', share: '0.3 optional' })] })).toEqual([
      'mystery_fleet is not an elite plan in npc_elite_plans.csv, so no fleet uses it',
      'The targets add up to only 70% and no slot takes the rest',
    ]);
    expect(messages({ id: 'siege_line', slots: [slot({ slot: 'a' }), slot({ slot: 'b' })] })).toEqual([
      '2 slots take the rest; the game keeps only the first',
    ]);
  });

  it('flags slots no known hull fits and Ship Builds whose main group the factions know nothing for once the facts arrive', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [
        slot({ slot: 'phase_beam', share: '0.2', builds: 'phase_beam' }),
        slot({ slot: 'carrier', share: '0.2', builds: 'carrier' }),
        slot({ slot: 'mixed', builds: 'line; phase_beam' }),
      ],
    };
    const facts: BuildPlanFacts = {
      factions: ['hegemony', 'pirates'],
      hulls: {},
      weapons: {},
      wings: {},
      skillNames: {},
      plans: {
        siege_line: {
          knownHulls: ['condor', 'onslaught'],
          builds: {
            phase_beam: { hulls: [], groups: { beam: [] } },
            carrier: { hulls: ['condor'], groups: { strikecraft: [] } },
            line: { hulls: ['onslaught'], groups: { ballistic: ['hellbore'] } },
          },
        },
      },
    };
    expect(messages(plan, facts)).toEqual([
      '0: No Hegemony hull fits',
      '0: Ship Build phase_beam: Hegemony knows no beams',
      '1: Ship Build carrier: Hegemony knows no fighter wings',
      '2: Ship Build phase_beam: No Hegemony hull fits',
      '2: Ship Build phase_beam: Hegemony knows no beams',
    ]);
    expect(planIssues(plan, [plan], context, facts).map((issue) => issue.short)).toEqual([
      'no hull fits',
      'no known beams',
      'no known fighter wings',
      'no hull fits build',
      'no known beams',
    ]);
    const weaponFacts: BuildPlanFacts = {
      ...facts,
      weapons: { hellbore: { name: 'Hellbore Cannon', group: 'ballistic', type: 'BALLISTIC', size: 'LARGE', range: 900, damageType: 'HIGH_EXPLOSIVE', pointDefense: false } },
    };
    expect(messages({ id: 'odd_weights', slots: [slot({})] }, weaponFacts)).toEqual([
      'Weapon weight "gauss:1.5" is not a whole number, so the game skips it',
      'Weapon weight names not_a_gun, which is not a vanilla weapon',
    ]);
  });

  it('checks and names only the vanilla factions of a plan, as the hull facts know no others', () => {
    const plan: BuildPlan = { id: 'siege_line', slots: [slot({ builds: 'phase_beam' })] };
    const facts: BuildPlanFacts = {
      factions: ['hegemony'],
      hulls: {},
      weapons: {},
      wings: {},
      skillNames: {},
      plans: { siege_line: { knownHulls: [], builds: { phase_beam: { hulls: [], groups: { beam: [] } } } } },
    };
    const issuesFor = (factions: PlanFaction[]) =>
      planIssues(plan, [plan], { ...context, factionsByPlan: new Map([[plan.id, factions]]) }, facts).map((issue) => issue.message);
    expect(issuesFor([HEGEMONY, IRON_LEGION])).toEqual(['No Hegemony hull fits', 'Ship Build phase_beam: Hegemony knows no beams']);
    expect(issuesFor([IRON_LEGION])).toEqual([]);
  });

  it('flags a tech that is not a number from 0 to 100', () => {
    expect(messages({ id: 'odd_tech', slots: [slot({})] })).toEqual(['Tech "140" is not a number from 0 to 100, so the game skips the archetype']);
  });

  it('flags a splash chance that is not a number from 0 to 1', () => {
    expect(messages({ id: 'odd_splash', slots: [slot({})] })).toEqual([
      `Splash chance "1.5" is not a number from 0 to 1, so the game uses the fleet's splash rates`,
    ]);
    expect(messages({ id: 'set_splash', slots: [slot({})] })).toEqual([]);
  });

  it('keeps slow hulls in a slot that prefers speed and flags a prefers speed that is not yes or no', () => {
    const plan: BuildPlan = {
      id: 'siege_line',
      slots: [
        slot({ slot: 'runner', share: '0.2', builds: 'line', prefersSpeed: 'yes' }),
        slot({ slot: 'sprinter', share: '0.2', builds: 'line', prefersSpeed: 'no' }),
        slot({ slot: 'odd', builds: 'line', prefersSpeed: 'fast' }),
      ],
    };
    const facts: BuildPlanFacts = {
      factions: ['hegemony'],
      hulls: { wolf: speedHull('Wolf', 150), onslaught: speedHull('Onslaught', 50) },
      weapons: {},
      wings: {},
      skillNames: {},
      plans: {
        siege_line: {
          knownHulls: ['wolf', 'onslaught'],
          builds: { line: { hulls: ['wolf', 'onslaught'], groups: { ballistic: ['hellbore'] } } },
        },
      },
    };
    expect(slotHullIds(facts, plan.id, SHIP_BUILDS.filter((build) => build.id === 'line'))).toEqual(['wolf', 'onslaught']);
    expect(messages(plan, facts)).toEqual(['2: Prefers speed "fast" is not yes or no']);
  });
});

function speedHull(name: string, speed: number): HullFacts {
  return { name, size: 'FRIGATE', bays: 0, shield: 'FRONT', phase: false, speed, slots: [], builtInWeapons: [], builtInWings: [], groupShares: {} };
}
