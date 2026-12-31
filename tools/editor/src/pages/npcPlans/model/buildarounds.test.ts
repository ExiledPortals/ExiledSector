import { describe, expect, it } from 'vitest';
import { repositoryVocabulary } from '../../../test/testVocabulary.ts';
import { buildaroundNodeConditions, buildaroundNodeName, nodeTypeName, parseBuildaroundNode, parseBuildaroundWing, parseWeaponRule, weaponPropertyParts, isWeaponRuleProperty, weaponRuleCheckText, weaponRuleShare, weaponRuleText } from './buildarounds.ts';

const HULL_SIZES = ['frigate', 'destroyer', 'cruiser', 'capital'];
const SKILL_TYPE_NAMES = new Map([
  ['escort_package', 'Escort Package'],
  ['rift_harmonics', 'Rift Harmonics'],
  ['heavy_armor', 'Heavy Armour'],
]);

describe('buildaround nodes', () => {
  it('reads a node type alone or with bracketed hull sizes, if eligible and integrated in any case and spacing', () => {
    expect(parseBuildaroundNode(' converted_hangar ', HULL_SIZES)).toEqual({ typeId: 'converted_hangar', alternativeTypeIds: [], hullSizes: [], ifEligible: false, integrated: false, arcTarget: null, chance: null, optional: false, shipFact: null, hullLayer: null });
    expect(parseBuildaroundNode('escort_package (if eligible)', HULL_SIZES)).toEqual({ typeId: 'escort_package', alternativeTypeIds: [], hullSizes: [], ifEligible: true, integrated: false, arcTarget: null, chance: null, optional: false, shipFact: null, hullLayer: null });
    expect(parseBuildaroundNode('rift_harmonics(Integrated)', HULL_SIZES)).toEqual({ typeId: 'rift_harmonics', alternativeTypeIds: [], hullSizes: [], ifEligible: false, integrated: true, arcTarget: null, chance: null, optional: false, shipFact: null, hullLayer: null });
    expect(parseBuildaroundNode('heavy_armor ( Destroyer ,cruiser, IF   eligible, cruiser )', HULL_SIZES)).toEqual({
      typeId: 'heavy_armor',
      alternativeTypeIds: [],
      hullSizes: ['destroyer', 'cruiser'],
      ifEligible: true,
      integrated: false,
      arcTarget: null,
      chance: null,
      optional: false,
      shipFact: null, hullLayer: null,
    });
  });

  it('reads node types joined by | as alternatives, named with or, and a chance as the share of ships taking the node', () => {
    const node = parseBuildaroundNode('integrated_targeting_unit | dedicated_targeting_core|integrated_targeting_unit (capital)', HULL_SIZES);
    expect(node).toEqual({
      typeId: 'integrated_targeting_unit',
      alternativeTypeIds: ['dedicated_targeting_core'],
      hullSizes: ['capital'],
      ifEligible: false,
      integrated: false,
      arcTarget: null,
      chance: null,
      optional: false,
      shipFact: null, hullLayer: null,
    });
    expect(node && buildaroundNodeName(new Map([['integrated_targeting_unit', 'Integrated Targeting Unit']]), node)).toBe('Integrated Targeting Unit or dedicated_targeting_core');
    expect(parseBuildaroundNode('heavy_armor|', HULL_SIZES)).toBeNull();
    const sometimes = parseBuildaroundNode('nav_relay (chance 0.5)', HULL_SIZES);
    expect(sometimes?.chance).toBe(0.5);
    expect(sometimes && buildaroundNodeConditions(sometimes)).toEqual(['50% of ships']);
    expect(parseBuildaroundNode('nav_relay (chance 0)', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('nav_relay (chance often)', HULL_SIZES)).toBeNull();
    expect(parseBuildaroundNode('|heavy_armor (capital)', HULL_SIZES)).toBeNull();
  });

  it('reads an optional condition as a node taken only once the others are held', () => {
    const optional = parseBuildaroundNode('restriction_breeds_creativity (Optional)', HULL_SIZES);
    expect(optional?.optional).toBe(true);
    expect(optional && buildaroundNodeConditions(optional)).toEqual(['once the others are held']);
    expect(parseBuildaroundNode('restriction_breeds_creativity', HULL_SIZES)?.optional).toBe(false);
  });

  it('reads an if condition as the ship fact that decides whether the node is taken', () => {
    const conditional = parseBuildaroundNode('weapon_inhibitor (if  Ballistic_Half)', HULL_SIZES);
    expect(conditional?.shipFact).toBe('ballistic_half');
    expect(conditional && buildaroundNodeConditions(conditional)).toEqual(['if ballistic half']);
    expect(parseBuildaroundNode('escort_package (if eligible)', HULL_SIZES)?.shipFact).toBeNull();
    expect(parseBuildaroundNode('weapon_inhibitor (if half of it)', HULL_SIZES)).toBeNull();
  });

  it('reads an arc condition as the shield arc the node is repeated up to', () => {
    expect(parseBuildaroundNode('shield_arc (arc  300)', HULL_SIZES)).toEqual({ typeId: 'shield_arc', alternativeTypeIds: [], hullSizes: [], ifEligible: false, integrated: false, arcTarget: 300, chance: null, optional: false, shipFact: null, hullLayer: null });
    expect(buildaroundNodeConditions({ typeId: 'shield_arc', alternativeTypeIds: [], hullSizes: [], ifEligible: false, integrated: false, arcTarget: 300, chance: null, optional: false, shipFact: null, hullLayer: null })).toEqual(['shield arc to 300°']);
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

  it('turns away brackets that do not close or open, two ship facts, two hull layers and an arc on an optional node', () => {
    const readable = (entry: string) => parseBuildaroundNode(entry, HULL_SIZES) !== null;
    expect(
      [
        'heavy_armor)',
        'heavy_armor (capital))',
        'heavy_armor ((capital)',
        'heavy_armor (capital) (integrated)',
        'heavy_armor (capital) integrated',
        'nav_relay (if ballistic_half, if beam_third)',
        'nav_relay (if shield_hull, if phase_hull)',
        'shield_arc (arc 300, optional)',
      ].filter(readable),
    ).toEqual([]);
    expect(
      ['nav_relay (integrated, optional)', 'nav_relay (integrated, chance 0.5)', 'nav_relay (integrated, if beam_third)', 'shield_arc (arc 300, chance 0.5)', 'shield_arc (arc 300, if beam_third)'].filter(
        (entry) => !readable(entry),
      ),
    ).toEqual([]);
    const layered = parseBuildaroundNode('nav_relay (if beam_third, if shield_hull)', HULL_SIZES);
    expect(layered).toMatchObject({ shipFact: 'beam_third', hullLayer: 'shield_hull' });
    expect(layered && buildaroundNodeConditions(layered)).toEqual(['if shield hull', 'if beam third']);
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

  it('knows the properties of the vocabulary and any range threshold', () => {
    const { weaponRuleProperties } = repositoryVocabulary().npcPlans;
    const known = (propertyId: string) => isWeaponRuleProperty(propertyId, weaponRuleProperties);
    expect(['ballistic', 'non_beam', 'close', 'emp', 'torpedo', 'good_tracking', 'shield_spike', 'strike', 'over_700'].filter((propertyId) => !known(propertyId))).toEqual([]);
    expect(['lasers', 'over_far', 'over_0'].filter(known)).toEqual([]);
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
    expect(weaponRuleText('beam+over_700>=0.5')).toBe('beam + range over 700 at least 50%');
    expect(weaponRuleText('close>=0.5')).toBe('close range at least 50%');
    expect(weaponRuleText('beam>0.5')).toBe('beam>0.5');
    expect(weaponRuleText('beam>=lots')).toBe('beam>=lots');
  });

  it('reads a wing with or without its every bay condition', () => {
    expect(parseBuildaroundWing('xyphos_wing')).toEqual({ wingId: 'xyphos_wing', everyBay: false });
    expect(parseBuildaroundWing('dagger_wing (every bay)')).toEqual({ wingId: 'dagger_wing', everyBay: true });
    expect(parseBuildaroundWing('dagger_wing (two bays)')).toBeNull();
  });

  it("checks a rule against a ship's share in short words", () => {
    expect(weaponRuleCheckText('beam>=0.6', 0.64)).toBe('beam 64% ≥ 60%');
    expect(weaponRuleCheckText('non_beam+(kinetic|energy_damage)<=0.2', 0.1)).toBe('non-beam + (kinetic or energy damage) 10% ≤ 20%');
    expect(weaponRuleCheckText('beam>lots', 0.5)).toBe('beam>lots (50%)');
  });
});
