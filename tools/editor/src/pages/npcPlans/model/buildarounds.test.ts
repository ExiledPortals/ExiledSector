import { describe, expect, it } from 'vitest';
import { buildaroundNodeConditions, nodeTypeName, parseBuildaroundNode, parseWeaponRule, weaponPropertyParts, weaponRuleProperties, weaponRuleCheckText, weaponRuleShare, weaponRuleText } from './buildarounds.ts';

const HULL_SIZES = ['frigate', 'destroyer', 'cruiser', 'capital'];
const SKILL_TYPE_NAMES = new Map([
  ['escort_package', 'Escort Package'],
  ['rift_harmonics', 'Rift Harmonics'],
  ['heavy_armor', 'Heavy Armour'],
]);

describe('buildaround nodes', () => {
  it('reads a node type alone or with bracketed hull sizes, if eligible and integrated in any case and spacing', () => {
    expect(parseBuildaroundNode(' converted_hangar ', HULL_SIZES)).toEqual({ typeId: 'converted_hangar', hullSizes: [], ifEligible: false, integrated: false, arcTarget: null });
    expect(parseBuildaroundNode('escort_package (if eligible)', HULL_SIZES)).toEqual({ typeId: 'escort_package', hullSizes: [], ifEligible: true, integrated: false, arcTarget: null });
    expect(parseBuildaroundNode('rift_harmonics(Integrated)', HULL_SIZES)).toEqual({ typeId: 'rift_harmonics', hullSizes: [], ifEligible: false, integrated: true, arcTarget: null });
    expect(parseBuildaroundNode('heavy_armor ( Destroyer ,cruiser, IF   eligible, cruiser )', HULL_SIZES)).toEqual({
      typeId: 'heavy_armor',
      hullSizes: ['destroyer', 'cruiser'],
      ifEligible: true,
      integrated: false,
      arcTarget: null,
    });
  });

  it('reads an arc condition as the shield arc the node is repeated up to', () => {
    expect(parseBuildaroundNode('shield_arc (arc  300)', HULL_SIZES)).toEqual({ typeId: 'shield_arc', hullSizes: [], ifEligible: false, integrated: false, arcTarget: 300 });
    expect(buildaroundNodeConditions({ typeId: 'shield_arc', hullSizes: [], ifEligible: false, integrated: false, arcTarget: 300 })).toEqual(['shield arc to 300°']);
    expect(parseBuildaroundNode('shield_arc (arc 400)', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('shield_arc (arc wide)', HULL_SIZES)).toBeNull();
  });

  it('turns away unclosed brackets, unknown conditions, empty conditions and a missing node type', () => {
    expect(parseBuildaroundNode('escort_package (if eligible', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('escort_package (capital_ship)', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('escort_package ()', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('escort_package (cruiser,,integrated)', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('(integrated)', HULL_SIZES)).toBeNull();
  });

  it('lists the conditions of a node with hull sizes first and names it by its skill type', () => {
    const conditions = (entry: string) => {
      const node = parseBuildaroundNode(entry, HULL_SIZES);
      return node && buildaroundNodeConditions(node);
    };
    expect(conditions('rift_harmonics (integrated)')).toEqual(['integrated']);
    expect(conditions('escort_package (if eligible)')).toEqual(['if eligible']);
    expect(conditions('heavy_armor (destroyer, cruiser)')).toEqual(['destroyer', 'cruiser']);
    expect(conditions('heavy_armor (integrated, capital, if eligible)')).toEqual(['capital', 'if eligible', 'integrated']);
    expect(conditions('made_up_node')).toEqual([]);
    expect(nodeTypeName(SKILL_TYPE_NAMES, 'heavy_armor')).toBe('Heavy Armour');
    expect(nodeTypeName(SKILL_TYPE_NAMES, 'made_up_node')).toBe('made_up_node');
  });
});

describe('buildaround weapon rules', () => {
  it('reads weapon rules as a property, a bound and a share from 0 to 1', () => {
    expect(parseWeaponRule(' beam >= 0.5 ')).toEqual({ property: 'beam', comparison: '>=', shareText: '0.5' });
    expect(parseWeaponRule('missile<=0.15')).toEqual({ property: 'missile', comparison: '<=', shareText: '0.15' });
    expect(parseWeaponRule('beam>0.5')).toBeNull();
    expect(parseWeaponRule('beam=0.5')).toBeNull();
    const overOne = parseWeaponRule('beam>=1.5');
    expect(overOne && weaponRuleShare(overOne)).toBeNull();
    const whole = parseWeaponRule('missile<=1');
    expect(whole && weaponRuleShare(whole)).toBe(1);
  });

  it('knows weapon groups, range bands, damage types and weapon axes as properties', () => {
    expect(weaponRuleProperties(['close', 'mid', 'long'])).toEqual([
      'ballistic',
      'energy',
      'non_beam_energy',
      'beam',
      'missile',
      'non_beam',
      'close',
      'mid',
      'long',
      'kinetic',
      'high_explosive',
      'fragmentation',
      'energy_damage',
      'burst',
      'sustain',
      'shield_pressure',
      'armour_cracking',
      'disable',
      'point_defense',
      'range',
      'strike',
    ]);
  });

  it('splits a property into parts that must all match, each a list of alternatives', () => {
    expect(weaponPropertyParts('beam')).toEqual([['beam']]);
    expect(weaponPropertyParts('missile + high_explosive')).toEqual([['missile'], ['high_explosive']]);
    expect(weaponPropertyParts('non_beam+( kinetic | energy_damage )')).toEqual([['non_beam'], ['kinetic', 'energy_damage']]);
    expect(weaponPropertyParts('kinetic|energy_damage')).toEqual([['kinetic|energy_damage']]);
    expect(weaponPropertyParts('missile++kinetic')).toBeNull();
    expect(weaponPropertyParts('(kinetic|)')).toBeNull();
    expect(weaponPropertyParts('')).toBeNull();
  });

  it('describes a rule in words and keeps one it cannot read as written', () => {
    expect(weaponRuleText('beam>=0.5')).toBe('beam at least 50%');
    expect(weaponRuleText('missile+high_explosive<=0.15')).toBe('missile + high explosive at most 15%');
    expect(weaponRuleText('non_beam+(kinetic|energy_damage)>=0.6')).toBe('non-beam + (kinetic or energy damage) at least 60%');
    expect(weaponRuleText('close>=0.5')).toBe('close range at least 50%');
    expect(weaponRuleText('beam>0.5')).toBe('beam>0.5');
    expect(weaponRuleText('beam>=lots')).toBe('beam>=lots');
  });

  it("checks a rule against a ship's share in short words", () => {
    expect(weaponRuleCheckText('beam>=0.6', 0.64)).toBe('beam 64% ≥ 60%');
    expect(weaponRuleCheckText('non_beam+(kinetic|energy_damage)<=0.2', 0.1)).toBe('non-beam + (kinetic or energy damage) 10% ≤ 20%');
    expect(weaponRuleCheckText('beam>lots', 0.5)).toBe('beam>lots (50%)');
  });
});
