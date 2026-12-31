import type { Vocabulary } from '../../../api/vocabulary.ts';
import { LIST_SEPARATOR, parseCsvRecords, serializeCsvRecords, splitList, type CsvColumn, type CsvTable } from '../../../shared/csv.ts';
import { isNumberText } from '../../../shared/decimalText.ts';
import { uniqueSuffixedId } from '../../../shared/rowIds.ts';
import { themeTagIssues } from '../../../shared/themeTags.ts';
import { WORMHOLE_ANCHOR_TYPE } from './anchors.ts';
import { DOCTRINE_TYPE } from './doctrines.ts';
import { effectIssue, familyEffectNames, familyTagScope, unlockedItemType, type ItemFamily } from './itemFamily.ts';
import type { ModifierUsage } from './modifierUsage.ts';

export const TAGLESS = 'none';
const TAGS_COLUMN = 'tags';
export const MODIFIER_SLOTS = ['implicit', 'prefix', 'suffix', 'unique'] as const;
export type ModifierSlot = (typeof MODIFIER_SLOTS)[number];
export const MODIFIER_SLOT_LABELS: Record<ModifierSlot, string> = { implicit: 'Implicit', prefix: 'Prefix', suffix: 'Suffix', unique: 'Unique' };
export const HYBRID_ID_PREFIX = 'HYBRID_';
export const MODIFIER_REFERENCE_MARK = '@';
const HULL_SIZE_LABELS = ['Frigate', 'Destroyer', 'Cruiser', 'Capital'];
const WEAPON_SIZE_LABELS = ['Small', 'Medium', 'Large'];
export const STAR_CHART_TYPE = 'star_chart';
export const SUBROUTINE_TYPE = 'subroutine';
export const UNIQUE_SUBROUTINE_TYPE = 'unique_subroutine';
export const UNLOCKED_WEAPON_TYPE = 'unlocked_weapon';
export const UNLOCKED_LPC_TYPE = 'unlocked_lpc';
const SHIP_ITEM_TYPE = 'hull_item';
const UNIQUE_ITEM_TYPES = [SHIP_ITEM_TYPE, UNIQUE_SUBROUTINE_TYPE, UNLOCKED_WEAPON_TYPE, UNLOCKED_LPC_TYPE];
const MODIFIER_ID_PATTERN = /^[A-Za-z0-9_]+$/;
const TIER_GROUP_TEXT = /^([^=]*)=(-?[^-]*)(?:-(.*))?$/;
const TIER_GROUP_NUMBER = /^-?\d+(?:\.\d+)?$/;
const TIER_GROUP_VALUE_SEPARATOR = '=';
const WEAPON_SIZE_VALUE = /^(-?\d+(?:\.\d+)?)(?:-(-?\d+(?:\.\d+)?))?$/;

export interface TierGroupValue {
  group: string;
  min: string;
  max: string;
  unparsedText?: string;
}

export interface RolledValues {
  min: string;
  max: string;
  sizeValues?: string[];
  rangeBeforeSizeValues?: { min: string; max: string };
  tierGroups?: TierGroupValue[];
  rangeBeforeTierGroups?: { min: string; max: string };
  tierGroupsBeforeRange?: TierGroupValue[];
  switchedOffTierGroups?: TierGroupValue[];
}

export interface ModifierLine extends RolledValues {
  effect: string;
  extraField?: string;
}

export interface ItemModifier {
  cells: string[];
  id: string;
  slot: string;
  itemTypes: string[];
  lines: ModifierLine[];
  name: string;
  exclusiveGroups?: string[];
  tags?: string[];
  loadedId?: string;
}

export interface ModifiersModel {
  table: CsvTable;
  modifiers: ItemModifier[];
}

export function isTierGroupText(text: string | undefined): boolean {
  return String(text ?? '').includes(TIER_GROUP_VALUE_SEPARATOR);
}

export function parseTierGroups(text: string): TierGroupValue[] {
  return text
    .trim()
    .split('/')
    .map((groupText): TierGroupValue => {
      const match = TIER_GROUP_TEXT.exec(groupText.trim());
      return match && match[3] !== '' ? { group: match[1], min: match[2], max: match[3] ?? '' } : { group: '', min: '', max: '', unparsedText: groupText };
    });
}

export function formatTierGroup(groupValue: TierGroupValue): string {
  return groupValue.unparsedText ?? `${groupValue.group}${TIER_GROUP_VALUE_SEPARATOR}${groupValue.min}${groupValue.max === '' ? '' : `-${groupValue.max}`}`;
}

export function formatTierGroups(groupValues: TierGroupValue[]): string {
  return groupValues.map(formatTierGroup).join('/');
}

export function tierGroupIds(vocabulary: Vocabulary): string[] {
  return vocabulary.chartTierGroups.map((group) => group.id);
}

export function isReadableTierGroup(groupValue: TierGroupValue, groupIds: readonly string[]): boolean {
  return groupValue.unparsedText === undefined && groupIds.includes(groupValue.group);
}

export function parseModifierLine(text: string): ModifierLine {
  const parts = text.split(':').map((part) => part.trim());
  if (isTierGroupText(parts[1])) {
    const line: ModifierLine = { effect: parts[0] ?? '', min: '', max: '', tierGroups: parseTierGroups(parts[1]) };
    if (parts.length > 2) {
      line.extraField = parts.slice(2).join(':');
    }
    return line;
  }
  if ((parts[1] ?? '').includes('/')) {
    const line: ModifierLine = { effect: parts[0] ?? '', min: '', max: '', sizeValues: parts[1].split('/').map((value) => value.trim()) };
    if (parts.length > 2) {
      line.extraField = parts.slice(2).join(':');
    }
    return line;
  }
  const line: ModifierLine = { effect: parts[0] ?? '', min: parts[1] ?? '', max: parts[2] ?? '' };
  if (parts.length > 3) {
    line.extraField = parts.slice(3).join(':');
  }
  return line;
}

export function parseModifierLines(text: string): ModifierLine[] {
  return splitList(text).map(parseModifierLine);
}

function lineValuesText(line: ModifierLine): string {
  if (line.tierGroups) {
    return formatTierGroups(line.tierGroups);
  }
  return line.sizeValues ? line.sizeValues.join('/') : `${line.min}:${line.max}`;
}

export function formatModifierLines(lines: ModifierLine[]): string {
  return lines.map((line) => `${line.effect}:${lineValuesText(line)}${line.extraField === undefined ? '' : `:${line.extraField}`}`).join('; ');
}

const MODIFIER_COLUMNS: readonly CsvColumn<ItemModifier>[] = [
  { column: 'id', field: 'id' },
  { column: 'affix', field: 'slot' },
  { column: 'scopes', field: 'itemTypes', read: splitList, write: (modifier) => modifier.itemTypes.join(LIST_SEPARATOR) },
  { column: 'lines', field: 'lines', read: parseModifierLines, write: (modifier) => formatModifierLines(modifier.lines) },
  { column: 'name', field: 'name' },
  { column: 'exclusive_groups', field: 'exclusiveGroups', read: splitList, write: (modifier) => (modifier.exclusiveGroups ?? []).join(LIST_SEPARATOR), optional: true },
  { column: TAGS_COLUMN, field: 'tags', read: splitList, write: (modifier) => (modifier.tags ?? []).join(LIST_SEPARATOR), optional: true },
];

export function parseModifiersCsv(text: string): ModifiersModel {
  const { table, records } = parseCsvRecords(text, MODIFIER_COLUMNS);
  return { table, modifiers: records };
}

export function serializeModifiersCsv(model: ModifiersModel): string {
  return serializeCsvRecords(model.table, model.modifiers, MODIFIER_COLUMNS);
}

export function modifierById(modifiers: ItemModifier[]): Map<string, ItemModifier> {
  return new Map(modifiers.map((modifier) => [modifier.id, modifier]));
}

export function isHybrid(modifier: Pick<ItemModifier, 'lines'>): boolean {
  return modifier.lines.length > 1;
}

function rangeSummary(min: string, max: string): string {
  return max === '' || min === max ? min : `${min} to ${max}`;
}

export function lineSummary(line: ModifierLine): string {
  if (line.tierGroups) {
    return `${line.effect} ${line.tierGroups.map((groupValue) => groupValue.unparsedText ?? `${groupValue.group} ${rangeSummary(groupValue.min, groupValue.max)}`).join(', ')}`;
  }
  const values = line.sizeValues ? line.sizeValues.join(' / ') : line.min === line.max ? line.min : `${line.min} to ${line.max}`;
  return `${line.effect} ${values}`;
}

function effectStem(effect: string): string {
  return effect.replace(/_(PERCENT|MULT|FLAT)$/, '');
}

export function suggestedModifierId(lines: ModifierLine[], qualifier = ''): string {
  const base = lines.length > 1 ? HYBRID_ID_PREFIX + lines.map((line) => effectStem(line.effect)).join('_') : (lines[0]?.effect ?? 'MODIFIER');
  return qualifier ? `${base}_${qualifier.toUpperCase()}` : base;
}

export function uniqueModifierId(modifiers: ItemModifier[], base: string, takenIds: ReadonlySet<string> = new Set()): string {
  return uniqueSuffixedId(base, (id) => takenIds.has(id) || modifiers.some((modifier) => modifier.id === id));
}

export function freeSuggestedModifierId(modifier: Pick<ItemModifier, 'lines' | 'slot'>, otherModifiers: ItemModifier[], takenIds: ReadonlySet<string>): string {
  const isTaken = (id: string) => takenIds.has(id) || otherModifiers.some((other) => other.id === id);
  const suggestedId = suggestedModifierId(modifier.lines);
  return isTaken(suggestedId) ? uniqueSuffixedId(suggestedModifierId(modifier.lines, modifier.slot), isTaken) : suggestedId;
}

export function shipItemTypes(vocabulary: Vocabulary): string[] {
  return vocabulary.modifierScopes.filter((itemType) => itemType !== STAR_CHART_TYPE && itemType !== SUBROUTINE_TYPE && itemType !== WORMHOLE_ANCHOR_TYPE);
}

export function familyItemTypes(family: ItemFamily, vocabulary: Vocabulary): string[] {
  return family === 'chart' ? [STAR_CHART_TYPE] : shipItemTypes(vocabulary);
}

export function newModifierLine(family: ItemFamily, vocabulary: Vocabulary, slot: string, itemTypes: readonly string[]): ModifierLine {
  const effect = familyEffectNames(family, vocabulary, itemTypes)[0] ?? '';
  if (family === 'chart' && slot !== 'implicit') {
    return { effect, min: '', max: '', tierGroups: tierGroupIds(vocabulary).map((group) => ({ group, min: '1', max: '2' })) };
  }
  return { effect, min: '1', max: '2' };
}

export function newModifier(
  modifiers: ItemModifier[],
  slot: ModifierSlot,
  vocabulary: Vocabulary,
  family: ItemFamily = 'ship',
  takenIds: ReadonlySet<string> = new Set(),
): ItemModifier {
  const itemTypes = family === 'chart' ? [STAR_CHART_TYPE] : [SHIP_ITEM_TYPE];
  const lines = [newModifierLine(family, vocabulary, slot, itemTypes)];
  return { cells: [], id: uniqueModifierId(modifiers, suggestedModifierId(lines, 'NEW'), takenIds), slot, itemTypes, lines, name: '' };
}

export function idConventionIssue(modifier: Pick<ItemModifier, 'id' | 'lines'>): string | null {
  if (modifier.lines.length === 1) {
    const effect = modifier.lines[0].effect;
    return modifier.id === effect || modifier.id.startsWith(`${effect}_`) ? null : `has one effect, so its id must be ${effect} or ${effect}_<QUALIFIER>`;
  }
  return modifier.lines.length > 1 && !modifier.id.startsWith(HYBRID_ID_PREFIX) ? `has several effects, so its id must start with ${HYBRID_ID_PREFIX}` : null;
}

function tierGroupListText(groups: readonly string[]): string {
  return `[${groups.join(', ')}]`;
}

function validTierGroupListsText(groupIds: readonly string[]): string {
  const lists = groupIds.map((_, index) => tierGroupListText(groupIds.slice(index)));
  return lists.length > 1 ? `${lists.slice(0, -1).join(', ')} or ${lists[lists.length - 1]}` : (lists[0] ?? '');
}

function tierGroupIssues(label: string, groupValues: TierGroupValue[], vocabulary: Vocabulary): string[] {
  const issues: string[] = [];
  const groupIds = tierGroupIds(vocabulary);
  for (const groupValue of groupValues) {
    if (!isReadableTierGroup(groupValue, groupIds)) {
      issues.push(`${label} has the tier group "${formatTierGroup(groupValue).trim()}"; write each group as ${groupIds.join(', ')} followed by =value or =min-max`);
    } else if (!TIER_GROUP_NUMBER.test(groupValue.min) || (groupValue.max !== '' && !TIER_GROUP_NUMBER.test(groupValue.max))) {
      issues.push(`${label} has a ${groupValue.group} value that is not a plain number`);
    } else if (groupValue.max !== '' && Number.parseFloat(groupValue.min) > Number.parseFloat(groupValue.max)) {
      issues.push(`${label} has a ${groupValue.group} min above its max`);
    }
  }
  if (groupValues.length === 0) {
    issues.push(`${label} needs at least one tier group`);
  } else if (groupValues.every((groupValue) => isReadableTierGroup(groupValue, groupIds))) {
    const listed = groupValues.map((groupValue) => groupValue.group);
    if (tierGroupListText(listed) !== tierGroupListText(groupIds.slice(groupIds.indexOf(listed[0])))) {
      issues.push(`${label} has the tier groups ${tierGroupListText(listed)}; list them in order without gaps up to ${groupIds[groupIds.length - 1]}, as ${validTierGroupListsText(groupIds)}`);
    }
  }
  return issues;
}

function readableTierGroupList(line: ModifierLine, groupIds: readonly string[]): string | null {
  return line.tierGroups && line.tierGroups.every((groupValue) => isReadableTierGroup(groupValue, groupIds))
    ? tierGroupListText(line.tierGroups.map((groupValue) => groupValue.group))
    : null;
}

function mismatchedTierGroupIssues(label: string, lines: ModifierLine[], vocabulary: Vocabulary): string[] {
  const groupIds = tierGroupIds(vocabulary);
  const grouped = lines.flatMap((line) => {
    const groups = readableTierGroupList(line, groupIds);
    return groups === null ? [] : [{ effect: line.effect, groups }];
  });
  const firstGroups = grouped[0]?.groups;
  return grouped
    .slice(1)
    .filter((line) => line.groups !== firstGroups)
    .map((line) => `${label}: it gives ${line.effect} the tier groups ${line.groups}, but its other lines use ${firstGroups}; every line of a modifier needs the same groups`);
}

export function valuesPerWeaponSize(itemTypes: readonly string[]): boolean {
  return itemTypes.includes(UNLOCKED_WEAPON_TYPE);
}

export function sizeLabels(itemTypes: readonly string[]): readonly string[] {
  return valuesPerWeaponSize(itemTypes) ? WEAPON_SIZE_LABELS : HULL_SIZE_LABELS;
}

export function sizeValuesIssue(slot: string, itemTypes: readonly string[]): string | null {
  if (itemTypes.includes(UNLOCKED_LPC_TYPE)) {
    return 'has size values, but an LPC modifier is one range for every wing';
  }
  return slot === 'implicit' && !valuesPerWeaponSize(itemTypes) ? 'is on an implicit, so it must roll a min-max range' : null;
}

export function weaponSizeRange(valueText: string): { min: number; max: number } | null {
  const match = WEAPON_SIZE_VALUE.exec(valueText.trim());
  return match ? { min: Number(match[1]), max: Number(match[2] ?? match[1]) } : null;
}

function weaponSizeIssues(label: string, sizeValues: string[]): string[] {
  const issues: string[] = [];
  if (sizeValues.length !== WEAPON_SIZE_LABELS.length) {
    issues.push(`${label} needs exactly three weapon size values`);
  }
  if (sizeValues.some((value) => weaponSizeRange(value) === null)) {
    issues.push(`${label} has a weapon size value that is not a number or min-max`);
  }
  return issues;
}

export function rolledValuesIssues(label: string, values: RolledValues, vocabulary?: Vocabulary, itemTypes: readonly string[] = []): string[] {
  if (values.tierGroups) {
    return vocabulary ? tierGroupIssues(label, values.tierGroups, vocabulary) : [];
  }
  if (values.sizeValues && valuesPerWeaponSize(itemTypes)) {
    return weaponSizeIssues(label, values.sizeValues);
  }
  if (values.sizeValues) {
    const issues: string[] = [];
    if (values.sizeValues.length !== HULL_SIZE_LABELS.length) {
      issues.push(`${label} needs exactly four hull size values`);
    }
    if (!values.sizeValues.every(isNumberText)) {
      issues.push(`${label} has a hull size value that is not a number`);
    }
    return issues;
  }
  if (!isNumberText(values.min) || !isNumberText(values.max)) {
    return [`${label} needs a number for both min and max`];
  }
  return Number.parseFloat(values.min) > Number.parseFloat(values.max) ? [`${label} has a min above its max`] : [];
}

export function familySlots(family: ItemFamily): readonly ModifierSlot[] {
  return family === 'chart' ? MODIFIER_SLOTS.filter((slot) => slot !== 'unique') : MODIFIER_SLOTS;
}

function itemTypeIssues(label: string, modifier: ItemModifier, vocabulary: Vocabulary, family: ItemFamily): string[] {
  if (family === 'chart') {
    if (modifier.slot === 'unique') {
      return [`${label}: star charts have no unique modifiers`];
    }
    return modifier.itemTypes.length === 1 && modifier.itemTypes[0] === STAR_CHART_TYPE
      ? []
      : [`${label}: star chart modifiers must list only ${STAR_CHART_TYPE} as their item type`];
  }
  const issues: string[] = [];
  for (const itemType of modifier.itemTypes) {
    if (itemType === STAR_CHART_TYPE) {
      issues.push(`${label}: star chart modifiers belong in star_chart_modifiers.csv, not item_modifiers.csv`);
    } else if (itemType === SUBROUTINE_TYPE && modifier.slot !== 'implicit') {
      issues.push(`${label}: subroutines only roll corrupted implicits, so remove ${SUBROUTINE_TYPE} from its item types or make it an implicit`);
    } else if (itemType === WORMHOLE_ANCHOR_TYPE) {
      issues.push(`${label}: wormhole anchors do not roll modifiers, so remove ${WORMHOLE_ANCHOR_TYPE} from its item types`);
    } else if (!vocabulary.modifierScopes.includes(itemType)) {
      issues.push(`${label}: unknown item type ${itemType}`);
    }
  }
  const unlockedType = unlockedItemType(modifier.itemTypes, vocabulary);
  if (unlockedType && modifier.itemTypes.length > 1) {
    issues.push(`${label}: ${unlockedType} has its own effects, so a modifier for it must list no other item type`);
  }
  if (modifier.itemTypes.includes(UNIQUE_SUBROUTINE_TYPE) && modifier.slot !== 'unique') {
    issues.push(`${label}: unique subroutine lines are unique modifiers, so a modifier for ${UNIQUE_SUBROUTINE_TYPE} must be unique`);
  }
  if (modifier.slot === 'unique' && modifier.itemTypes.some((itemType) => !UNIQUE_ITEM_TYPES.includes(itemType))) {
    issues.push(`${label}: a unique modifier only rolls on ${UNIQUE_ITEM_TYPES.join(' or ')}`);
  }
  if (modifier.itemTypes.includes(DOCTRINE_TYPE) && modifier.slot !== 'prefix') {
    issues.push(`${label}: doctrine lines are prefixes, so a modifier for ${DOCTRINE_TYPE} must be a prefix`);
  }
  return issues;
}

export function validateModifiers(
  modifiers: ItemModifier[],
  vocabulary: Vocabulary,
  usage: Map<string, ModifierUsage>,
  family: ItemFamily = 'ship',
  otherFiles: ReadonlyMap<string, string> = new Map(),
): string[] {
  const issues: string[] = [];
  const seenIds = new Set<string>();
  modifiers.forEach((modifier, index) => {
    const label = modifier.id || `row ${index + 1}`;
    if (!MODIFIER_ID_PATTERN.test(modifier.id)) {
      issues.push(`${label}: id must use only letters, digits and underscores`);
    }
    if (seenIds.has(modifier.id)) {
      issues.push(`${label}: id is used more than once`);
    }
    seenIds.add(modifier.id);
    const otherFile = otherFiles.get(modifier.id);
    if (otherFile) {
      issues.push(`${label}: ${otherFile} already has this id, and ids must be unique across every modifier file`);
    }
    if (!(MODIFIER_SLOTS as readonly string[]).includes(modifier.slot)) {
      issues.push(`${label}: slot must be one of ${MODIFIER_SLOTS.join(', ')}`);
    }
    if (modifier.lines.length === 0) {
      issues.push(`${label}: it has no lines`);
    }
    const seenEffects = new Set<string>();
    for (const line of modifier.lines) {
      const unknownEffect = effectIssue(family, vocabulary, modifier.itemTypes, line.effect);
      if (unknownEffect) {
        issues.push(`${label}: ${unknownEffect}`);
      }
      if (seenEffects.has(line.effect)) {
        issues.push(`${label}: ${line.effect} is listed more than once`);
      }
      seenEffects.add(line.effect);
      if (line.extraField !== undefined && !/^:*$/.test(line.extraField)) {
        issues.push(`${label}: ${line.effect} has a weight; weights belong on the pool entry`);
      }
      const misplacedSizes = line.sizeValues ? sizeValuesIssue(modifier.slot, modifier.itemTypes) : null;
      if (misplacedSizes) {
        issues.push(`${label}: ${line.effect} ${misplacedSizes}`);
      }
      if (family === 'chart' && line.sizeValues) {
        issues.push(`${label}: ${line.effect} has hull size values, but star charts have no hull size; use tier groups or a min-max range`);
      }
      if (family === 'ship' && line.tierGroups) {
        issues.push(`${label}: ${line.effect} has tier groups, but only star charts have a tier`);
      }
      if (!misplacedSizes) {
        issues.push(...rolledValuesIssues(`${label}: ${line.effect}`, line, vocabulary, modifier.itemTypes));
      }
    }
    issues.push(...mismatchedTierGroupIssues(label, modifier.lines, vocabulary));
    const conventionIssue = idConventionIssue(modifier);
    if (conventionIssue) {
      issues.push(`${label}: ${conventionIssue}`);
    }
    if (modifier.itemTypes.length === 0) {
      issues.push(`${label}: pick at least one item type it rolls on`);
    } else {
      issues.push(...itemTypeIssues(label, modifier, vocabulary, family));
    }
    for (const group of modifier.exclusiveGroups ?? []) {
      if (!MODIFIER_ID_PATTERN.test(group)) {
        issues.push(`${label}: exclusive group "${group}" must be letters, digits and underscores`);
      }
    }
    const tags = modifier.tags ?? [];
    if (tags.length > 1 && tags.includes(TAGLESS)) {
      issues.push(`${label}: ${TAGLESS} marks a modifier with no tags, so it cannot sit beside other tags`);
    }
    for (const tag of tags) {
      if (!MODIFIER_ID_PATTERN.test(tag)) {
        issues.push(`${label}: tag "${tag}" must be letters, digits and underscores`);
      }
    }
    if (!tags.includes(TAGLESS)) {
      const wellFormedTags = tags.filter((tag) => MODIFIER_ID_PATTERN.test(tag));
      issues.push(...themeTagIssues(vocabulary, familyTagScope(family), wellFormedTags).map((issue) => `${label}: ${issue}`));
    }
    const commonlyNamedItems = usage.get(modifier.id)?.commonlyNamedItems ?? [];
    if (commonlyNamedItems.length > 0 && !modifier.name.trim()) {
      issues.push(`${label}: ${commonlyNamedItems.join(', ')} can roll it, so it needs a name for their common names`);
    }
  });
  return issues;
}

export function missingTagsIssue(model: ModifiersModel, modifier: ItemModifier): string | null {
  const isTagged = (other: ItemModifier) => (other.tags ?? []).length > 0;
  const tagsWritten = model.table.header.includes(TAGS_COLUMN) || model.modifiers.some(isTagged);
  return tagsWritten && !isTagged(modifier) ? `has no tags; list its theme tags, or ${TAGLESS} for a modifier without any` : null;
}

export function untaggedModifierIssues(model: ModifiersModel): string[] {
  return model.modifiers.flatMap((modifier) => {
    const issue = missingTagsIssue(model, modifier);
    return issue ? [`${modifier.id}: ${issue}`] : [];
  });
}

export function togglePerSize(values: RolledValues, perSize: boolean, labels: readonly string[]): void {
  if (perSize) {
    delete values.tierGroups;
    values.rangeBeforeSizeValues = { min: values.min, max: values.max };
    values.sizeValues = labels.map(() => values.min || '0');
  } else {
    const range = values.rangeBeforeSizeValues ?? { min: values.sizeValues?.[0] ?? '', max: values.sizeValues?.[0] ?? '' };
    values.min = range.min;
    values.max = range.max;
    delete values.sizeValues;
    delete values.rangeBeforeSizeValues;
  }
}

export function togglePerTierGroup(values: RolledValues, perTierGroup: boolean, groupIds: readonly string[]): void {
  if (perTierGroup) {
    const firstSizeValue = values.sizeValues?.[0];
    delete values.sizeValues;
    delete values.rangeBeforeSizeValues;
    const min = values.min || firstSizeValue || '0';
    const max = values.max === values.min ? '' : values.max;
    values.rangeBeforeTierGroups = { min: values.min, max: values.max };
    values.tierGroups = values.tierGroupsBeforeRange ?? groupIds.map((group) => ({ group, min, max }));
    delete values.tierGroupsBeforeRange;
  } else {
    values.tierGroupsBeforeRange = values.tierGroups;
    const firstGroup = values.tierGroups?.[0];
    const range = values.rangeBeforeTierGroups ?? { min: firstGroup?.min ?? '', max: firstGroup?.max || firstGroup?.min || '' };
    values.min = range.min;
    values.max = range.max;
    delete values.tierGroups;
    delete values.rangeBeforeTierGroups;
  }
}

export function tierGroupValue(values: RolledValues, group: string): TierGroupValue | undefined {
  return values.tierGroups?.find((groupValue) => groupValue.unparsedText === undefined && groupValue.group === group);
}

export function setTierGroupEnabled(values: RolledValues, groupIds: readonly string[], group: string, enabled: boolean): void {
  const groupIndex = groupIds.indexOf(group);
  if (!values.tierGroups || groupIndex < 0) {
    return;
  }
  const listed = values.tierGroups.filter((groupValue) => isReadableTierGroup(groupValue, groupIds));
  const unreadable = values.tierGroups.filter((groupValue) => !isReadableTierGroup(groupValue, groupIds));
  const listedIndexes = listed.map((groupValue) => groupIds.indexOf(groupValue.group));
  const lowestIndex = listedIndexes.length > 0 ? Math.min(...listedIndexes) : groupIds.length - 1;
  const newLowestIndex = enabled ? Math.min(lowestIndex, groupIndex) : Math.min(Math.max(lowestIndex, groupIndex + 1), groupIds.length - 1);
  const switchedOff = values.switchedOffTierGroups ?? [];
  const nearest = listed.find((groupValue) => groupValue.group === groupIds[lowestIndex]) ?? listed[0];
  const enabledGroups = groupIds.slice(newLowestIndex).map(
    (id): TierGroupValue =>
      listed.find((groupValue) => groupValue.group === id) ??
      switchedOff.find((groupValue) => groupValue.group === id) ?? { group: id, min: nearest?.min ?? '1', max: nearest?.max ?? '' },
  );
  const isEnabled = (groupValue: TierGroupValue) => enabledGroups.some((enabledGroup) => enabledGroup.group === groupValue.group);
  const turnedOff = listed.filter((groupValue) => !isEnabled(groupValue));
  const remembered = [...turnedOff, ...switchedOff.filter((groupValue) => !isEnabled(groupValue) && !turnedOff.some((off) => off.group === groupValue.group))];
  values.tierGroups = [...enabledGroups, ...unreadable];
  if (remembered.length > 0) {
    values.switchedOffTierGroups = remembered;
  } else {
    delete values.switchedOffTierGroups;
  }
}

export function setSizeValue(values: RolledValues, sizeIndex: number, value: string, labels: readonly string[]): void {
  if (!values.sizeValues) {
    return;
  }
  values.sizeValues[sizeIndex] = value;
  while (values.sizeValues.length > labels.length && values.sizeValues[values.sizeValues.length - 1] === '') {
    values.sizeValues.pop();
  }
}

