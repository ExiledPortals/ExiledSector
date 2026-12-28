import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import {
  namedFactionIds,
  parseBuildaroundsCsv,
  joinPlans,
  parseBuildPlansCsv,
  parseElitePlansCsv,
  parseElitePlansFile,
  parseShipBuildsCsv,
  parseSlotsCsv,
  parseWeights,
  rollsForAnyFaction,
  serializeBuildaroundsCsv,
  serializeBuildPlansCsv,
  serializeElitePlansFile,
  serializeShipBuildsCsv,
  serializeSlotsCsv,
  slotBuildIds,
  splashChanceFromPercent,
  splashChancePercent,
} from './plans.ts';

const PLANS_PATH = 'data/config/exiledSector/npc_build_plans.csv';
const SLOTS_PATH = 'data/config/exiledSector/npc_slots.csv';
const SHIP_BUILDS_PATH = 'data/config/exiledSector/npc_ship_builds.csv';
const BUILDAROUNDS_PATH = 'data/config/exiledSector/npc_buildarounds.csv';
const ELITE_PLANS_PATH = 'data/config/exiledSector/npc_elite_plans.csv';
const SMALL_PLANS_CSV =
  'plan,slot,share,note\n' +
  'hegemony_siege_line,line,0.3-0.5,"format, note"\n' +
  'hegemony_siege_line,escort,rest,\n' +
  'pirate_raider_pack,raider,rest,\n' +
  'pirate_raider_pack,ghost,0.1,\n';
const SMALL_SLOTS_CSV =
  'slot,builds,tree_focus,officer_skills,buildaround,prefers_speed,note\n' +
  'line,ballistic_artillery; he_breaker,long_range:2,ballistic_mastery:2,,,"format, note"\n' +
  'escort,armoured_escort,,,safety_overrides_brawler,,a quick escort\n' +
  'raider,ballistic_raider,,,,yes,\n';
const SMALL_SHIP_BUILDS_CSV =
  'build,hulls,main,complement,range,role,job,pressure,spike,finisher,tree_focus,officer_skills,note\r\n' +
  'beam_artillery,cruiser; capital,beam,missile,long,artillery,anchor,beam,missile,missile,beam:2,gunnery_implants:2,"a note, quoted"\r\n' +
  'pd_line,,ballistic,missile,mid,support,escort,ballistic,missile,ballistic,point_defense:2,,\r\n';
const SMALL_BUILDAROUNDS_CSV =
  'buildaround,nodes,wings,personality,weapons,lean,tree_focus,officer_skills,affinity,hulls,root,wing_role,d_mods,preferred_hull_mods,note\n' +
  'lions_gaze_battery,lions_gaze; additional_beam_splits,,,beam>=0.5; missile<=0.15,,,,,,,,,,"Shared by, any slot"\n' +
  'pd_escort_carrier,defensive_targeting_array; escort_package (if eligible),xyphos_wing; talon_wing,reckless,non_beam+(kinetic|energy_damage)>=0.6,disable:4,ballistic:2; damage:1,point_defense,low_tech,cruiser; capital,midline,bomber,5,rugged; solar_shielding,carrier\n' +
  'converted_hangar,converted_hangar,,,,,,,,,,,,,\n';

describe('npc_build_plans.csv and npc_slots.csv', () => {
  it('saves the unchanged files byte for byte', () => {
    const plansText = readRepositoryFile(PLANS_PATH, { stripByteOrderMark: true });
    const slotsText = readRepositoryFile(SLOTS_PATH, { stripByteOrderMark: true });
    expect(serializeBuildPlansCsv(parseBuildPlansCsv(plansText))).toBe(plansText);
    expect(serializeSlotsCsv(parseSlotsCsv(slotsText))).toBe(slotsText);
  });

  it('groups consecutive placements into plans and writes each with its plan id', () => {
    const model = parseBuildPlansCsv(SMALL_PLANS_CSV);
    expect(model.plans.map((plan) => [plan.id, plan.placements.map((placement) => `${placement.slot} ${placement.share}`)])).toEqual([
      ['hegemony_siege_line', ['line 0.3-0.5', 'escort rest']],
      ['pirate_raider_pack', ['raider rest', 'ghost 0.1']],
    ]);
    expect(serializeBuildPlansCsv(model)).toBe(SMALL_PLANS_CSV);
    model.plans[0].id = 'hegemony_breacher_gunline';
    expect(serializeBuildPlansCsv(model).split('\n').slice(1, 3).map((line) => line.split(',')[0])).toEqual(['hegemony_breacher_gunline', 'hegemony_breacher_gunline']);
  });

  it('joins every placement with its slot, keeping the file note off the first slot and marking slots the slot file lacks', () => {
    const slotsFile = parseSlotsCsv(SMALL_SLOTS_CSV);
    const plans = joinPlans(parseBuildPlansCsv(SMALL_PLANS_CSV), slotsFile);
    expect(serializeSlotsCsv(slotsFile)).toBe(SMALL_SLOTS_CSV);
    expect(plans[0].slots[0]).toMatchObject({ slot: 'line', share: '0.3-0.5', defined: true, treeFocus: 'long_range:2', officerSkills: 'ballistic_mastery:2', note: '' });
    expect(slotBuildIds(plans[0].slots[0])).toEqual(['ballistic_artillery', 'he_breaker']);
    expect(plans[0].slots[1]).toMatchObject({ buildaround: 'safety_overrides_brawler', note: 'a quick escort' });
    expect(plans[1].slots[0]).toMatchObject({ share: 'rest', prefersSpeed: 'yes' });
    expect(plans[1].slots[1]).toMatchObject({ slot: 'ghost', share: '0.1', defined: false, builds: '' });
  });

  it('reads weighted lists, keeping entries without a weight', () => {
    const entries = parseWeights('long_range:2; ballistic ;range:1.5');
    expect(entries).toEqual([
      { id: 'long_range', weight: '2' },
      { id: 'ballistic', weight: '' },
      { id: 'range', weight: '1.5' },
    ]);
  });

  it('reads each elite plan with its factions, the any entry and its weapon weights', () => {
    const elitePlans = parseElitePlansCsv(readRepositoryFile(ELITE_PLANS_PATH, { stripByteOrderMark: true }));
    const honorGuard = elitePlans.find((plan) => plan.id === 'diktat_honor_guard');
    const siegeLine = elitePlans.find((plan) => plan.id === 'hegemony_siege_line');
    expect(honorGuard && namedFactionIds(honorGuard)).toEqual(['sindrian_diktat', 'lions_guard']);
    expect(honorGuard && rollsForAnyFaction(honorGuard)).toBe(false);
    expect(siegeLine && namedFactionIds(siegeLine)).toEqual(['hegemony']);
    expect(siegeLine && rollsForAnyFaction(siegeLine)).toBe(true);
    expect(siegeLine?.weaponWeights[0]).toEqual({ id: 'hellbore', weight: '2' });
    expect(siegeLine && 'safetyOverrides' in siegeLine).toBe(false);
    expect(siegeLine?.splashChance).toBe('0.3');
    expect(siegeLine?.tech).toBe('15');
    expect(elitePlans.find((plan) => plan.id === 'luddic_knight_lance')?.tech).toBe('');
    expect(parseElitePlansCsv('plan,factions,weapon_weights\n,hegemony:1,\nkeepers,any:1,lightmg:0\n')).toMatchObject([
      { id: 'keepers', weaponWeights: [{ id: 'lightmg', weight: '0' }] },
    ]);
  });
});

describe('npc_ship_builds.csv', () => {
  it('saves the unchanged file byte for byte', () => {
    const text = readRepositoryFile(SHIP_BUILDS_PATH, { stripByteOrderMark: true });
    expect(serializeShipBuildsCsv(parseShipBuildsCsv(text))).toBe(text);
  });

  it('reads one Ship Build per row by its build id and writes a changed cell back in place', () => {
    const model = parseShipBuildsCsv(SMALL_SHIP_BUILDS_CSV);
    expect(model.records.map((build) => build.id)).toEqual(['beam_artillery', 'pd_line']);
    expect(model.records[0]).toMatchObject({ hulls: 'cruiser; capital', main: 'beam', complement: 'missile', range: 'long', role: 'artillery', job: 'anchor', finisher: 'missile', note: 'a note, quoted' });
    expect(serializeShipBuildsCsv(model)).toBe(SMALL_SHIP_BUILDS_CSV);
    model.records[1].range = 'long';
    expect(serializeShipBuildsCsv(model).split('\r\n')[2]).toBe('pd_line,,ballistic,missile,long,support,escort,ballistic,missile,ballistic,point_defense:2,,');
  });
});

describe('npc_buildarounds.csv', () => {
  it('saves the unchanged file byte for byte', () => {
    const text = readRepositoryFile(BUILDAROUNDS_PATH, { stripByteOrderMark: true });
    expect(serializeBuildaroundsCsv(parseBuildaroundsCsv(text))).toBe(text);
  });

  it('reads each buildaround with every column as written and writes it back unchanged', () => {
    const model = parseBuildaroundsCsv(SMALL_BUILDAROUNDS_CSV);
    expect(model.records).toMatchObject([
      { id: 'lions_gaze_battery', nodes: 'lions_gaze; additional_beam_splits', wings: '', personality: '', weapons: 'beam>=0.5; missile<=0.15', lean: '', treeFocus: '', note: 'Shared by, any slot' },
      {
        id: 'pd_escort_carrier',
        nodes: 'defensive_targeting_array; escort_package (if eligible)',
        wings: 'xyphos_wing; talon_wing',
        personality: 'reckless',
        weapons: 'non_beam+(kinetic|energy_damage)>=0.6',
        lean: 'disable:4',
        treeFocus: 'ballistic:2; damage:1',
        officerSkills: 'point_defense',
        affinity: 'low_tech',
        hulls: 'cruiser; capital',
        root: 'midline',
        wingRole: 'bomber',
        dMods: '5',
        preferredHullMods: 'rugged; solar_shielding',
        note: 'carrier',
      },
      { id: 'converted_hangar', nodes: 'converted_hangar', wings: '', personality: '', weapons: '', lean: '', treeFocus: '', note: '' },
    ]);
    expect(serializeBuildaroundsCsv(model)).toBe(SMALL_BUILDAROUNDS_CSV);
    model.records[1].personality = 'steady';
    expect(serializeBuildaroundsCsv(model).split('\n')[2]).toBe(
      'pd_escort_carrier,defensive_targeting_array; escort_package (if eligible),xyphos_wing; talon_wing,steady,non_beam+(kinetic|energy_damage)>=0.6,disable:4,ballistic:2; damage:1,point_defense,low_tech,cruiser; capital,midline,bomber,5,rugged; solar_shielding,carrier',
    );
  });
});


describe('npc_elite_plans.csv', () => {
  it('saves the unchanged file byte for byte and writes a changed splash chance back in place', () => {
    const text = readRepositoryFile(ELITE_PLANS_PATH, { stripByteOrderMark: true });
    const model = parseElitePlansFile(text);
    expect(serializeElitePlansFile(model)).toBe(text);
    model.records[0].splashChance = '0.15';
    expect(parseElitePlansCsv(serializeElitePlansFile(model))[0].splashChance).toBe('0.15');
  });

  it('turns a splash chance into whole percents and back, with an empty or unreadable chance as none', () => {
    expect(splashChancePercent('0.3')).toBe(30);
    expect(splashChancePercent('0.05')).toBe(5);
    expect(splashChancePercent('')).toBeNull();
    expect(splashChancePercent('1.5')).toBeNull();
    expect(splashChancePercent('often')).toBeNull();
    expect(splashChanceFromPercent(7)).toBe('0.07');
    expect(splashChanceFromPercent(null)).toBe('');
  });
});
