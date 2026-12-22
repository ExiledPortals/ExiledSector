import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { namedFactionIds, parseBuildPlansCsv, parseElitePlansCsv, parseWeights, rollsForAnyFaction, serializeBuildPlansCsv } from './plans.ts';

const PLANS_PATH = 'data/config/exiledSector/npc_build_plans.csv';
const ELITE_PLANS_PATH = 'data/config/exiledSector/npc_elite_plans.csv';
const SMALL_PLANS_CSV =
  'plan,slot,hulls,share,main,complement,range,role,job,pressure,spike,finisher,tree_focus,officer_skills,safety_overrides,converted_hangar,note\n' +
  'hegemony_siege_line,line,cruiser; capital,0.3-0.5,ballistic,missile,long,artillery,anchor,ballistic,missile,ballistic,long_range:2,ballistic_mastery:2,,,"format, note"\n' +
  'hegemony_siege_line,escort,frigate,rest,ballistic,,close,brawler,line,ballistic,ballistic,,,,0.5,,\n' +
  'pirate_raider_pack,raider,,rest,ballistic,,close,brawler,line,,,,,,,,\n';

describe('npc_build_plans.csv', () => {
  it('saves the unchanged file byte for byte', () => {
    const text = readRepositoryFile(PLANS_PATH, { stripByteOrderMark: true });
    expect(serializeBuildPlansCsv(parseBuildPlansCsv(text))).toBe(text);
  });

  it('groups consecutive rows into plans and writes each slot with its plan id', () => {
    const model = parseBuildPlansCsv(SMALL_PLANS_CSV);
    expect(model.plans.map((plan) => [plan.id, plan.slots.map((slot) => slot.slot)])).toEqual([
      ['hegemony_siege_line', ['line', 'escort']],
      ['pirate_raider_pack', ['raider']],
    ]);
    expect(model.plans[0].slots[0]).toMatchObject({ hulls: 'cruiser; capital', share: '0.3-0.5', treeFocus: 'long_range:2', note: 'format, note' });
    model.plans[0].id = 'hegemony_breacher_gunline';
    expect(serializeBuildPlansCsv(model).split('\n').slice(1, 3).map((line) => line.split(',')[0])).toEqual(['hegemony_breacher_gunline', 'hegemony_breacher_gunline']);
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
    expect(parseElitePlansCsv('plan,factions,weapon_weights\n,hegemony:1,\nkeepers,any:1,lightmg:0\n')).toMatchObject([
      { id: 'keepers', weaponWeights: [{ id: 'lightmg', weight: '0' }] },
    ]);
  });
});
