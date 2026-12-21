import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { parseBuildPlansCsv, parseWeights, planFactionIds, serializeBuildPlansCsv, themeFactionIds, themeFleetTypeIds } from './plans.ts';

const PLANS_PATH = 'data/config/exiledSector/npc_build_plans.csv';
const THEMES_PATH = 'data/config/exiledSector/npc_fleet_themes.csv';
const GAZE_FLEET_TYPES = ['patrolMedium', 'patrolLarge', 'taskForce'];
const SMALL_PLANS_CSV =
  'plan,slot,hulls,share,main,complement,range,role,job,pressure,spike,finisher,tree_focus,officer_skills,safety_overrides,converted_hangar,note\n' +
  'hegemony_default,line,cruiser; capital,0.3-0.5,ballistic,missile,long,artillery,anchor,ballistic,missile,ballistic,long_range:2,ballistic_mastery:2,,,"format, note"\n' +
  'hegemony_default,escort,frigate,rest,ballistic,,close,brawler,line,ballistic,ballistic,,,,0.5,,\n' +
  'pirates_default,raider,,rest,ballistic,,close,brawler,line,,,,,,,,\n';

describe('npc_build_plans.csv', () => {
  it('saves the unchanged file byte for byte', () => {
    const text = readRepositoryFile(PLANS_PATH, { stripByteOrderMark: true });
    expect(serializeBuildPlansCsv(parseBuildPlansCsv(text))).toBe(text);
  });

  it('groups consecutive rows into plans and writes each slot with its plan id', () => {
    const model = parseBuildPlansCsv(SMALL_PLANS_CSV);
    expect(model.plans.map((plan) => [plan.id, plan.slots.map((slot) => slot.slot)])).toEqual([
      ['hegemony_default', ['line', 'escort']],
      ['pirates_default', ['raider']],
    ]);
    expect(model.plans[0].slots[0]).toMatchObject({ hulls: 'cruiser; capital', share: '0.3-0.5', treeFocus: 'long_range:2', note: 'format, note' });
    model.plans[0].id = 'hegemony_siege_line';
    expect(serializeBuildPlansCsv(model).split('\n').slice(1, 3).map((line) => line.split(',')[0])).toEqual(['hegemony_siege_line', 'hegemony_siege_line']);
  });

  it('reads weighted lists, keeping entries without a weight', () => {
    const entries = parseWeights('long_range:2; ballistic ;range:1.5');
    expect(entries).toEqual([
      { id: 'long_range', weight: '2' },
      { id: 'ballistic', weight: '' },
      { id: 'range', weight: '1.5' },
    ]);
  });

  it('finds the factions of a theme plan and of a faction default plan', () => {
    const factionsByTheme = themeFactionIds(readRepositoryFile(THEMES_PATH, { stripByteOrderMark: true }));
    expect(planFactionIds('diktat_honor_guard', factionsByTheme, '_default')).toEqual(['sindrian_diktat', 'lions_guard']);
    expect(planFactionIds('persean_default', factionsByTheme, '_default')).toEqual(['persean']);
    expect(planFactionIds('_default', factionsByTheme, '_default')).toEqual([]);
    expect(planFactionIds('mystery', factionsByTheme, '_default')).toEqual([]);
    expect(themeFleetTypeIds(readRepositoryFile(THEMES_PATH, { stripByteOrderMark: true })).get('diktat_gaze_battery')).toEqual(GAZE_FLEET_TYPES);
  });
});
