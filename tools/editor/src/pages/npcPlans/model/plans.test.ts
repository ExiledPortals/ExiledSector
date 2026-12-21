import { describe, expect, it } from 'vitest';
import { readRepositoryFile } from '../../../test/testServer.ts';
import {
  addPlan,
  addSlot,
  copyPlan,
  copySlot,
  formatWeights,
  movePlan,
  parseBuildPlansCsv,
  parseWeights,
  planFactionIds,
  removeSlot,
  serializeBuildPlansCsv,
  themeFactionIds,
} from './plans.ts';

const PLANS_PATH = 'data/config/exiledSector/npc_build_plans.csv';
const THEMES_PATH = 'data/config/exiledSector/npc_fleet_themes.csv';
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

  it('copies, adds, moves and removes plans and slots without clashing ids', () => {
    const model = parseBuildPlansCsv(SMALL_PLANS_CSV);
    expect(copyPlan(model.plans, 0)).toBe(1);
    expect(model.plans[1].id).toBe('hegemony_default_copy');
    expect(model.plans[1].slots.map((slot) => [slot.slot, slot.note])).toEqual([
      ['line', ''],
      ['escort', ''],
    ]);
    expect(addPlan(model.plans, 'pirates_default')).toBe(3);
    expect(model.plans[3].id).toBe('pirates_default_2');
    movePlan(model.plans, 3, 0);
    expect(model.plans.map((plan) => plan.id)).toEqual(['pirates_default_2', 'hegemony_default', 'hegemony_default_copy', 'pirates_default']);
    const plan = model.plans[1];
    expect(copySlot(plan, 0)).toBe(1);
    expect(addSlot(plan)).toBe(3);
    expect(plan.slots.map((slot) => slot.slot)).toEqual(['line', 'line_copy', 'escort', 'slot']);
    removeSlot(plan, 1);
    expect(plan.slots.map((slot) => slot.slot)).toEqual(['line', 'escort', 'slot']);
    const reloaded = parseBuildPlansCsv(serializeBuildPlansCsv(model));
    expect(reloaded.plans.map((reloadedPlan) => reloadedPlan.slots.length)).toEqual([1, 3, 2, 1]);
  });

  it('reads and writes weighted lists, keeping entries without a weight', () => {
    const entries = parseWeights('long_range:2; ballistic ;range:1.5');
    expect(entries).toEqual([
      { id: 'long_range', weight: '2' },
      { id: 'ballistic', weight: '' },
      { id: 'range', weight: '1.5' },
    ]);
    expect(formatWeights([...entries, { id: ' ', weight: '3' }])).toBe('long_range:2; ballistic; range:1.5');
  });

  it('finds the factions of a theme plan and of a faction default plan', () => {
    const factionsByTheme = themeFactionIds(readRepositoryFile(THEMES_PATH, { stripByteOrderMark: true }));
    expect(planFactionIds('diktat_honor_guard', factionsByTheme, '_default')).toEqual(['sindrian_diktat', 'lions_guard']);
    expect(planFactionIds('persean_default', factionsByTheme, '_default')).toEqual(['persean']);
    expect(planFactionIds('_default', factionsByTheme, '_default')).toEqual([]);
    expect(planFactionIds('mystery', factionsByTheme, '_default')).toEqual([]);
  });
});
