import { describe, expect, it } from 'vitest';
import { parseItemDefinitions, type ItemDefinition } from './definitions.ts';
import { parseImplicitsCsv, type ImplicitRow } from './implicits.ts';
import { definitionReferences, implicitRowReferences } from './modifierReferences.ts';
import { modifierUsage, referenceIssues, renameModifierReferences } from './modifierUsage.ts';
import {
  formatModifierLines,
  freeSuggestedModifierId,
  modifierById,
  newModifier,
  parseModifierLines,
  parseModifiersCsv,
  serializeModifiersCsv,
  shipItemTypes,
  sizeLabels,
  suggestedModifierId,
  TAGLESS,
  togglePerSize,
  untaggedModifierIssues,
  validateModifiers,
  weaponSizeRange,
} from './modifiers.ts';
import { testVocabulary } from '../../../test/testVocabulary.ts';

const vocabulary = testVocabulary({
  effects: [
    { name: 'HULL_MULT', statMode: 'MULT', lowerIsBetter: false },
    { name: 'ARMOR_FLAT', statMode: 'FLAT', lowerIsBetter: false },
    { name: 'ARMOR_PERCENT', statMode: 'PERCENT', lowerIsBetter: false },
  ],
  itemTypes: ['subroutine', 'hull_item'],
  hullItemTypes: [
    { id: 'subroutine', section: false },
    { id: 'armor_plating', section: true },
  ],
  subroutineKinds: ['MODSPEC_CACHE', 'DOCTRINE', 'BYPASS', 'UNIQUE'],
});

const SUBROUTINES_CSV = 'id,name,icon,rarity,unique,kind,description,unlock\ncache,Cache,,10,,MODSPEC_CACHE,,\n';
const HULL_ITEMS_CSV =
  'id,section,name,rarity,unique,prefixes,suffixes\n' +
  'chip,armor_plating,Chip,10,,@HULL_MULT:5,@ARMOR_FLAT\n' +
  'relic,armor_plating,Relic,1,true,@UNNAMED_PERCENT,\n' +
  'plate,armor_plating,Plate,10,,@HULL_MULT,\n';
const IMPLICITS_CSV = 'section,implicits\narmor_plating,@HYBRID_ARMOR_HULL\n';

function definitions() {
  return parseItemDefinitions(SUBROUTINES_CSV, HULL_ITEMS_CSV).definitions;
}

function hullReferences(items: ItemDefinition[], implicitRows: ImplicitRow[]) {
  return [...definitionReferences(items), ...implicitRowReferences(implicitRows, 'hull_item', 'hull_item_implicits.csv')];
}

describe('item modifiers', () => {
  it('parses single, per-hull-size and hybrid lines and formats them back', () => {
    const lines = parseModifierLines('ARMOR_PERCENT:5:10; ARMOR_FLAT:10/15/20/30');
    expect(lines).toEqual([
      { effect: 'ARMOR_PERCENT', min: '5', max: '10' },
      { effect: 'ARMOR_FLAT', min: '', max: '', sizeValues: ['10', '15', '20', '30'] },
    ]);
    expect(formatModifierLines(lines)).toBe('ARMOR_PERCENT:5:10; ARMOR_FLAT:10/15/20/30');
    expect(formatModifierLines(parseModifierLines('HULL_MULT:1:2:50'))).toBe('HULL_MULT:1:2:50');
  });

  it('round-trips a file with its item types and keeps unknown columns', () => {
    const text = 'id,affix,scopes,lines,name,notes\nHULL_MULT,prefix,subroutine;hull_item,HULL_MULT:4:6,Reinforced,keep me\n';
    const model = parseModifiersCsv(text);

    expect(model.modifiers[0].itemTypes).toEqual(['subroutine', 'hull_item']);
    expect(serializeModifiersCsv(model)).toBe(text);
  });

  it('reads and writes exclusive groups, adding the column only once a modifier has one', () => {
    const text = 'id,affix,scopes,lines,name,exclusive_groups\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced,crippled;other\nARMOR_PERCENT,prefix,hull_item,ARMOR_PERCENT:4:6,Plated,\n';
    const model = parseModifiersCsv(text);
    const ungrouped = parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced\n');

    expect(model.modifiers.map((modifier) => modifier.exclusiveGroups)).toEqual([['crippled', 'other'], []]);
    expect(serializeModifiersCsv(model)).toBe(text);
    expect(serializeModifiersCsv(ungrouped)).toBe('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced\n');
    ungrouped.modifiers[0].exclusiveGroups = ['bad group'];
    expect(serializeModifiersCsv(ungrouped)).toBe('id,affix,scopes,lines,name,exclusive_groups\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced,bad group\n');
    expect(validateModifiers(ungrouped.modifiers, vocabulary, modifierUsage(definitionReferences(definitions())))).toContain(
      'HULL_MULT: exclusive group "bad group" must be letters, digits and underscores',
    );
  });

  it('reads and writes tags, keeping none and blank apart and adding the column only once a modifier has tags', () => {
    const text =
      'id,affix,scopes,lines,name,tags\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced,hull;defence\nARMOR_PERCENT,prefix,hull_item,ARMOR_PERCENT:4:6,Plated,none\nHULL_PERCENT,prefix,hull_item,HULL_PERCENT:4:6,Sturdy,\n';
    const model = parseModifiersCsv(text);
    const untagged = parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced\n');

    expect(model.modifiers.map((modifier) => modifier.tags)).toEqual([['hull', 'defence'], [TAGLESS], []]);
    expect(serializeModifiersCsv(model)).toBe(text);
    expect(serializeModifiersCsv(untagged)).toBe('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced\n');
    untagged.modifiers[0].tags = ['hull'];
    expect(serializeModifiersCsv(untagged)).toBe('id,affix,scopes,lines,name,tags\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced,hull\n');
    untagged.modifiers[0].tags = [TAGLESS, 'low hull'];
    expect(validateModifiers(untagged.modifiers, vocabulary, modifierUsage(definitionReferences(definitions())))).toEqual(
      expect.arrayContaining([
        'HULL_MULT: none marks a modifier with no tags, so it cannot sit beside other tags',
        'HULL_MULT: tag "low hull" must be letters, digits and underscores',
      ]),
    );
  });

  it('keeps star chart modifier tags beside their exclusive groups', () => {
    const text =
      'id,affix,scopes,lines,name,exclusive_groups,tags\nCHART_EXTRA_FLEETS,prefix,star_chart,CHART_EXTRA_FLEETS:low=1/mid=2/high=3,Crowded,fleets,enemy;fleet_size\n';
    const model = parseModifiersCsv(text);

    expect(model.modifiers[0]).toMatchObject({ exclusiveGroups: ['fleets'], tags: ['enemy', 'fleet_size'] });
    expect(serializeModifiersCsv(model)).toBe(text);
  });

  it('suggests ids that follow the naming convention', () => {
    expect(suggestedModifierId(parseModifierLines('HULL_MULT:1:2'))).toBe('HULL_MULT');
    expect(suggestedModifierId(parseModifierLines('HULL_MULT:1:2'), 'reactor')).toBe('HULL_MULT_REACTOR');
    expect(suggestedModifierId(parseModifierLines('ARMOR_PERCENT:1:2; HULL_MULT:1:2'))).toBe('HYBRID_ARMOR_HULL');
  });

  it('suggests a qualified id when another modifier file already has the bare effect name', () => {
    const lines = parseModifierLines('HULL_MULT:1:2');
    const suggest = (...takenIds: string[]) => freeSuggestedModifierId({ lines, slot: 'implicit' }, [], new Set(takenIds));

    expect(suggest()).toBe('HULL_MULT');
    expect(suggest('HULL_MULT')).toBe('HULL_MULT_IMPLICIT');
    expect(suggest('HULL_MULT', 'HULL_MULT_IMPLICIT')).toMatch(/^HULL_MULT_IMPLICIT_\d+$/);
  });

  it('names the file that already has an id', () => {
    const modifiers = parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced\n').modifiers;

    expect(validateModifiers(modifiers, vocabulary, new Map(), 'ship', new Map([['HULL_MULT', 'weapon_modifiers.csv']]))).toEqual([
      'HULL_MULT: weapon_modifiers.csv already has this id, and ids must be unique across every modifier file',
    ]);
  });

  it('flags modifiers without tags once the file has a tags column', () => {
    const rows = (tags: string) => `HULL_MULT,prefix,hull_item,HULL_MULT:4:6,Reinforced${tags}\n`;

    expect(untaggedModifierIssues(parseModifiersCsv(`id,affix,scopes,lines,name\n${rows('')}`))).toEqual([]);
    expect(untaggedModifierIssues(parseModifiersCsv(`id,affix,scopes,lines,name,tags\n${rows(',none')}`))).toEqual([]);
    expect(untaggedModifierIssues(parseModifiersCsv(`id,affix,scopes,lines,name,tags\n${rows(',')}`))).toEqual([
      'HULL_MULT: has no tags; list its theme tags, or none for a modifier without any',
    ]);
  });

  it('reads weapon size values as a number or a min-max range on either side of zero', () => {
    expect(weaponSizeRange('40')).toEqual({ min: 40, max: 40 });
    expect(weaponSizeRange('40-60')).toEqual({ min: 40, max: 60 });
    expect(weaponSizeRange('-2--1.5')).toEqual({ min: -2, max: -1.5 });
    expect(weaponSizeRange('4-')).toBeNull();
    expect(weaponSizeRange('')).toBeNull();
  });

  it('switches a line to per-hull-size values and back to the original range', () => {
    const [line] = parseModifierLines('HULL_MULT:4:6');
    togglePerSize(line, true, sizeLabels(['hull_item']));
    expect(line.sizeValues).toEqual(['4', '4', '4', '4']);
    togglePerSize(line, false, sizeLabels(['hull_item']));
    expect(line).toEqual({ effect: 'HULL_MULT', min: '4', max: '6' });
  });

  it('reports every rule the game would reject', () => {
    const modifiers = parseModifiersCsv(
      'id,affix,scopes,lines,name\n' +
        'HULL_MULT,prefix,subroutine,HULL_MULT:4:6,Reinforced\n' +
        'HULL_MULT,prefix,subroutine,HULL_MULT:1:2,Again\n' +
        'bad id,sideways,,,\n' +
        'STURDY,suffix,hull_item;star_map,HULL_MULT:6:4:5,Sturdy\n' +
        'ARMOR_AND_HULL,implicit,hull_item,ARMOR_FLAT:1/2/3/4; ARMOR_FLAT:1:2,\n' +
        'ARMOR_FLAT,suffix,hull_item,ARMOR_FLAT:1/2/3,\n' +
        'UNNAMED_PERCENT,prefix,hull_item,UNNAMED_PERCENT:1:2,\n',
    ).modifiers;
    const usage = modifierUsage(definitionReferences(definitions()));

    expect(validateModifiers(modifiers, vocabulary, usage)).toEqual([
      'HULL_MULT: subroutines only roll corrupted implicits, so remove subroutine from its item types or make it an implicit',
      'HULL_MULT: id is used more than once',
      'HULL_MULT: subroutines only roll corrupted implicits, so remove subroutine from its item types or make it an implicit',
      'bad id: id must use only letters, digits and underscores',
      'bad id: slot must be one of implicit, prefix, suffix, unique',
      'bad id: it has no lines',
      'bad id: pick at least one item type it rolls on',
      'STURDY: HULL_MULT has a weight; weights belong on the pool entry',
      'STURDY: HULL_MULT has a min above its max',
      'STURDY: has one effect, so its id must be HULL_MULT or HULL_MULT_<QUALIFIER>',
      'STURDY: unknown item type star_map',
      'ARMOR_AND_HULL: ARMOR_FLAT is on an implicit, so it must roll a min-max range',
      'ARMOR_AND_HULL: ARMOR_FLAT is listed more than once',
      'ARMOR_AND_HULL: has several effects, so its id must start with HYBRID_',
      'ARMOR_FLAT: ARMOR_FLAT needs exactly four hull size values',
      'ARMOR_FLAT: chip can roll it, so it needs a name for their common names',
      'UNNAMED_PERCENT: unknown effect UNNAMED_PERCENT',
    ]);
  });

  it('lets subroutines roll corrupted implicits', () => {
    const modifiers = parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT_SUBROUTINE_IMPLICIT,implicit,subroutine,HULL_MULT:4:6,\n').modifiers;

    expect(validateModifiers(modifiers, vocabulary, modifierUsage(definitionReferences(definitions())))).toEqual([]);
  });

  it('checks unlocked weapon and LPC modifiers against their own effects', () => {
    const withUnlocked = testVocabulary({
      effects: [{ name: 'HULL_MULT', statMode: 'MULT', lowerIsBetter: false }],
      itemTypes: ['hull_item', 'unlocked_weapon', 'unlocked_lpc'],
      unlockedItemEffects: { unlocked_weapon: ['UNLOCKED_WEAPON_DAMAGE_PERCENT'], unlocked_lpc: ['UNLOCKED_LPC_HULL_PERCENT'] },
    });
    const modifiers = parseModifiersCsv(
      'id,affix,scopes,lines,name\n' +
        'UNLOCKED_WEAPON_DAMAGE_PERCENT,implicit,unlocked_weapon,UNLOCKED_WEAPON_DAMAGE_PERCENT:4:6,\n' +
        'UNLOCKED_LPC_HULL_PERCENT,implicit,unlocked_lpc,UNLOCKED_LPC_HULL_PERCENT:4:6,\n' +
        'HULL_MULT,implicit,unlocked_weapon,HULL_MULT:4:6,\n' +
        'UNLOCKED_LPC_HULL_PERCENT_HULL_ITEM,implicit,hull_item,UNLOCKED_LPC_HULL_PERCENT:4:6,\n' +
        'UNLOCKED_LPC_HULL_PERCENT_SHARED,implicit,unlocked_lpc;hull_item,UNLOCKED_LPC_HULL_PERCENT:4:6,\n',
    ).modifiers;

    expect(validateModifiers(modifiers, withUnlocked, new Map())).toEqual([
      'HULL_MULT: unknown unlocked_weapon effect HULL_MULT',
      'UNLOCKED_LPC_HULL_PERCENT_HULL_ITEM: unknown effect UNLOCKED_LPC_HULL_PERCENT',
      'UNLOCKED_LPC_HULL_PERCENT_SHARED: unlocked_lpc has its own effects, so a modifier for it must list no other item type',
    ]);
  });

  it('takes small, medium and large values on unlocked weapons and one range on unlocked LPCs', () => {
    const withUnlocked = testVocabulary({
      effects: [],
      itemTypes: ['unlocked_weapon', 'unlocked_lpc'],
      unlockedItemEffects: { unlocked_weapon: ['UNLOCKED_WEAPON_RANGE_FLAT'], unlocked_lpc: ['UNLOCKED_LPC_BURN_DRIVE'] },
    });
    const issuesOf = (row: string) => validateModifiers(parseModifiersCsv(`id,affix,scopes,lines,name\n${row}\n`).modifiers, withUnlocked, new Map());

    expect(issuesOf('UNLOCKED_WEAPON_RANGE_FLAT,implicit,unlocked_weapon,UNLOCKED_WEAPON_RANGE_FLAT:1/2/3,')).toEqual([]);
    expect(issuesOf('UNLOCKED_WEAPON_RANGE_FLAT,prefix,unlocked_weapon,UNLOCKED_WEAPON_RANGE_FLAT:40-60/80-120/120-180,')).toEqual([]);
    expect(issuesOf('UNLOCKED_WEAPON_RANGE_FLAT,prefix,unlocked_weapon,UNLOCKED_WEAPON_RANGE_FLAT:1/2/3/x,')).toEqual([
      'UNLOCKED_WEAPON_RANGE_FLAT: UNLOCKED_WEAPON_RANGE_FLAT needs exactly three weapon size values',
      'UNLOCKED_WEAPON_RANGE_FLAT: UNLOCKED_WEAPON_RANGE_FLAT has a weapon size value that is not a number or min-max',
    ]);
    expect(issuesOf('UNLOCKED_LPC_BURN_DRIVE,unique,unlocked_lpc,UNLOCKED_LPC_BURN_DRIVE:1:1,')).toEqual([]);
    expect(issuesOf('UNLOCKED_LPC_BURN_DRIVE,prefix,unlocked_lpc,UNLOCKED_LPC_BURN_DRIVE:1/2/3/4,')).toEqual([
      'UNLOCKED_LPC_BURN_DRIVE: UNLOCKED_LPC_BURN_DRIVE has size values, but an LPC modifier is one range for every wing',
    ]);
  });

  it('keeps star chart modifiers out of item_modifiers.csv', () => {
    const withCharts = testVocabulary({
      effects: [{ name: 'HULL_MULT', statMode: 'MULT', lowerIsBetter: false }],
      itemTypes: ['subroutine', 'hull_item', 'star_chart'],
      hullItemTypes: [{ id: 'subroutine', section: false }],
    });
    expect(shipItemTypes(withCharts)).toEqual(['hull_item']);
    expect(newModifier([], 'prefix', withCharts).itemTypes).toEqual(['hull_item']);
    const modifiers = parseModifiersCsv('id,affix,scopes,lines,name\nHULL_MULT,prefix,hull_item;star_chart,HULL_MULT:4:6,Reinforced\n').modifiers;

    expect(validateModifiers(modifiers, withCharts, new Map())).toEqual([
      'HULL_MULT: star chart modifiers belong in star_chart_modifiers.csv, not item_modifiers.csv',
    ]);
  });

  it('finds every use and renames references in pools and implicits', () => {
    const items = definitions();
    const implicitRows = parseImplicitsCsv(IMPLICITS_CSV, vocabulary).rows;
    const usage = modifierUsage(hullReferences(items, implicitRows));

    expect(usage.get('HULL_MULT')).toEqual({ ownersByKind: { item: ['chip', 'plate'] }, commonlyNamedItems: ['chip', 'plate'] });
    expect(usage.get('UNNAMED_PERCENT')).toEqual({ ownersByKind: { item: ['relic'] }, commonlyNamedItems: [] });
    expect(usage.get('HYBRID_ARMOR_HULL')).toEqual({ ownersByKind: { implicit: ['armor_plating'] }, commonlyNamedItems: [] });

    expect(renameModifierReferences(hullReferences(items, implicitRows), 'HYBRID_ARMOR_HULL', 'HYBRID_ARMOR_HULL_PLATING')).toBe(1);
    expect(renameModifierReferences(hullReferences(items, implicitRows), 'HULL_MULT', 'HULL_MULT_CHIP')).toBe(2);
    expect(items.find((item) => item.id === 'chip')?.prefixes).toEqual([{ modifierId: 'HULL_MULT_CHIP', weight: '5' }]);
    expect(implicitRows[0].implicits).toEqual([{ modifierId: 'HYBRID_ARMOR_HULL_PLATING' }]);
  });

  it('counts unique subroutine lines as unique_subroutine uses, renames them and checks their scope', () => {
    const withUniques = testVocabulary({
      effects: [{ name: 'HULL_MULT', statMode: 'MULT', lowerIsBetter: false }],
      itemTypes: ['subroutine', 'hull_item', 'star_chart'],
      hullItemTypes: [{ id: 'subroutine', section: false }],
      modifierScopes: ['subroutine', 'unique_subroutine', 'hull_item', 'star_chart'],
    });
    const items = parseItemDefinitions(
      'id,name,icon,rarity,unique,kind,description,lines,source,unlock\nlattice,Lattice,,10,true,UNIQUE,,@HULL_MULT_RELIC; HULL_MULT:1:1,site:wreck,\n',
      'id,section,name,rarity,unique,prefixes,suffixes\n',
    ).definitions;
    const usage = modifierUsage(definitionReferences(items));
    const modifiers = parseModifiersCsv(
      'id,affix,scopes,lines,name\n' +
        'HULL_MULT_RELIC,suffix,hull_item,HULL_MULT:4:6,\n' +
        'HULL_MULT_SUFFIX,suffix,unique_subroutine,HULL_MULT:4:6,\n',
    ).modifiers;

    expect(shipItemTypes(withUniques)).toEqual(['unique_subroutine', 'hull_item']);
    expect(usage.get('HULL_MULT_RELIC')).toEqual({ ownersByKind: { item: ['lattice'] }, commonlyNamedItems: [] });
    expect(validateModifiers(modifiers, withUniques, usage)).toEqual([
      'HULL_MULT_SUFFIX: unique subroutine lines are unique modifiers, so a modifier for unique_subroutine must be unique',
    ]);
    expect(referenceIssues(definitionReferences(items), modifierById(modifiers))).toEqual(['lattice lists HULL_MULT_RELIC as a unique, but it is a suffix']);
    modifiers[0].slot = 'unique';
    expect(referenceIssues(definitionReferences(items), modifierById(modifiers))).toEqual([
      'lattice lists HULL_MULT_RELIC, which does not list unique_subroutine in its item types',
    ]);
    expect(renameModifierReferences(definitionReferences(items), 'HULL_MULT_RELIC', 'HULL_MULT_SALVAGED')).toBe(1);
    expect(items[0].lines).toEqual([{ modifierId: 'HULL_MULT_SALVAGED', weight: '' }, { modifierId: '', weight: '', inlineText: 'HULL_MULT:1:1' }]);
  });

  it('flags references that a modifier edit breaks', () => {
    const implicitRows = parseImplicitsCsv(IMPLICITS_CSV, vocabulary).rows;
    const catalogue = modifierById(
      parseModifiersCsv(
        'id,affix,scopes,lines,name\nHULL_MULT,suffix,hull_item,HULL_MULT:4:6,Reinforced\nARMOR_FLAT,suffix,hull_item,ARMOR_FLAT:1:2,Plating\n',
      ).modifiers,
    );

    expect(referenceIssues(hullReferences(definitions(), implicitRows), catalogue)).toEqual([
      'chip lists HULL_MULT as a prefix, but it is a suffix',
      'relic lists UNNAMED_PERCENT, which is not a modifier',
      'plate lists HULL_MULT as a prefix, but it is a suffix',
      'armor_plating implicits list HYBRID_ARMOR_HULL, which is not a modifier',
    ]);
  });
});
