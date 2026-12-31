import { describe, expect, it } from 'vitest';
import { auraItemIds, aurasWithIds, aurasWithWeight, hullItemLinesOf, offeredAuraIds } from './auras.ts';
import { blankBuildaround } from './testSlots.ts';

const HULL_ITEMS_CSV =
  'id,lines\n' +
  'unique_vitality,@VITALITY\n' +
  'unique_grace,@GRACE_COST; @GRACE_UPKEEP\n' +
  'unique_supreme_ego,@EGO_EFFICIENCY; @EGO_EFFECT\n' +
  'unique_halo,@HALO_AREA\n' +
  'reactor_regulator,@VENTS; @VITALITY\n' +
  'plain_plate,\n';
const MODIFIERS_CSV =
  'id,affix,scopes,lines,name,tags\n' +
  'VITALITY,unique,hull_item,AURA_HULL_DAMAGE_TAKEN_MULT:5:5,,\n' +
  'GRACE_COST,unique,hull_item,AURA_PHASE_CLOAK_ACTIVATION_COST_PERCENT:5:5,,\n' +
  'GRACE_UPKEEP,unique,hull_item,AURA_PHASE_CLOAK_UPKEEP_COST_PERCENT:5:5,,\n' +
  'EGO_EFFICIENCY,unique,hull_item,FLUX_RESERVATION_EFFICIENCY_PERCENT:5:5,,\n' +
  'EGO_EFFECT,unique,hull_item,AURA_EFFECT_PERCENT:50:50,,\n' +
  'HALO_AREA,unique,hull_item,AURA_AREA_OF_EFFECT_PERCENT:50:50,,\n' +
  'VENTS,unique,hull_item,VENT_RATE_PERCENT:5:5,,\n';

describe('auras', () => {
  it('finds the hull items that carry an aura and nothing else', () => {
    expect(auraItemIds(hullItemLinesOf(HULL_ITEMS_CSV, MODIFIERS_CSV))).toEqual(['unique_vitality', 'unique_grace']);
  });

  it('offers every aura item whether or not a list uses it, plus the unknown ids lists use', () => {
    const buildaround = blankBuildaround({ auras: 'unique_vitality:2; unique_typo:1' });
    expect(offeredAuraIds(['unique_vitality', 'unique_grace'], [], [buildaround])).toEqual(['unique_grace', 'unique_typo', 'unique_vitality']);
  });

  it('keeps the weights of listed auras, gives a removed one its weight back and a new one a weight of 1', () => {
    const auras = 'unique_grace:3; unique_clarity:1.5';
    expect(aurasWithIds(auras, ['unique_clarity'], {})).toBe('unique_clarity:1.5');
    expect(aurasWithIds('unique_clarity:1.5', ['unique_clarity', 'unique_grace', 'unique_haste'], { unique_grace: '3' })).toBe(
      'unique_clarity:1.5; unique_grace:3; unique_haste:1',
    );
  });

  it('changes the weight of one aura', () => {
    expect(aurasWithWeight('unique_grace:3; unique_clarity:1.5', 'unique_clarity', '2')).toBe('unique_grace:3; unique_clarity:2');
  });
});
