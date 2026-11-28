import {
  ANCHOR_RECTANGLE_ASPECT,
  PARAMETERISED_UNLOCK_CONDITIONS,
  tierOf,
  type ConnectorCurve,
  type EffectEntry,
  type HullSizeEffectEntry,
  type IntegratedEffects,
  type ItemCost,
  type NodePair,
  type OrbitAnchor,
  type SkillType,
  type TreeNode,
  type UnlockCondition,
} from './types.ts';

type JsonRecord = Record<string, unknown>;

export interface JsonField<TRecord> {
  key: keyof TRecord & string;
  keep?: (written: unknown, record: TRecord) => boolean;
  write?: (record: TRecord) => unknown;
  nested?: NestedFields;
}

export type AnyRecordFields = readonly JsonField<never>[];

export interface NestedFields {
  fields: AnyRecordFields;
  isList: boolean;
  name: string;
}

export function listOf<TEntry>(entryName: string, fields: readonly JsonField<TEntry>[]): NestedFields {
  return { fields, isList: true, name: entryName };
}

export function recordOf<TRecord>(recordName: string, fields: readonly JsonField<TRecord>[]): NestedFields {
  return { fields, isList: false, name: recordName };
}

export function always(): boolean {
  return true;
}

function hasContent(value: unknown): boolean {
  return Array.isArray(value) ? value.length > 0 : Boolean(value);
}

function writeNested(value: unknown, nested: NestedFields): unknown {
  if (value === undefined || value === null) {
    return value;
  }
  if (nested.isList) {
    return (value as never[]).map((entry) => writeFields(entry, nested.fields));
  }
  return writeFields(value as never, nested.fields);
}

function writtenValue<TRecord>(record: TRecord, field: JsonField<TRecord>): unknown {
  if (field.write) {
    return field.write(record);
  }
  const value = (record as JsonRecord)[field.key];
  return field.nested ? writeNested(value, field.nested) : value;
}

export function writeFields<TRecord>(record: TRecord, fields: readonly JsonField<TRecord>[]): JsonRecord {
  const out: JsonRecord = {};
  for (const field of fields) {
    const value = writtenValue(record, field);
    if ((field.keep ?? hasContent)(value, record)) {
      out[field.key] = value;
    }
  }
  return out;
}

function refuseUnknownNestedFields(value: unknown, nested: NestedFields, fileName: string, where: string): void {
  if (!nested.isList) {
    refuseUnknownFields(value, nested.fields, fileName, `${nested.name} of ${where}`);
  } else if (Array.isArray(value)) {
    value.forEach((entry, index) => refuseUnknownFields(entry, nested.fields, fileName, `${nested.name} ${index + 1} of ${where}`));
  }
}

export function refuseUnknownFields<TRecord>(json: unknown, fields: readonly JsonField<TRecord>[], fileName: string, where: string): void {
  const record = (json ?? {}) as JsonRecord;
  const known = new Set<string>(fields.map((field) => field.key));
  const unknown = Object.keys(record).filter((key) => !known.has(key));
  if (unknown.length > 0) {
    const listed = unknown.map((key) => `"${key}"`).join(', ');
    throw new Error(`${fileName} has unknown ${unknown.length > 1 ? 'fields' : 'field'} ${listed} in ${where}; the editor would drop ${unknown.length > 1 ? 'them' : 'it'} on save`);
  }
  for (const field of fields) {
    if (field.nested) {
      refuseUnknownNestedFields(record[field.key], field.nested, fileName, where);
    }
  }
}

export function serializeUnlockConditions(conditions: UnlockCondition[] | undefined): UnlockCondition[] {
  const out: UnlockCondition[] = [];
  for (const condition of conditions ?? []) {
    if (condition.type === 'characterStat' && condition.statId) {
      out.push({ type: 'characterStat', statId: condition.statId });
    } else if (condition.type === 'minShipLevel' && condition.level) {
      out.push({ type: 'minShipLevel', level: condition.level });
    } else if (condition.type === 'memoryFlag' && condition.key) {
      out.push({ type: 'memoryFlag', key: condition.key });
    } else if (condition.type === 'anchorFound' && condition.volume) {
      out.push({ type: 'anchorFound', volume: condition.volume });
    } else if (condition.type === 'blueprint' && condition.id) {
      out.push({ type: 'blueprint', category: condition.category || 'hullmod', id: condition.id });
    } else if (condition.type && !PARAMETERISED_UNLOCK_CONDITIONS.has(condition.type)) {
      out.push({ type: condition.type });
    }
  }
  return out;
}

const EFFECT_ENTRY_FIELDS: readonly JsonField<EffectEntry>[] = [
  { key: 'effect', keep: always },
  { key: 'magnitude', keep: always },
];

const HULL_SIZE_EFFECT_FIELDS: readonly JsonField<HullSizeEffectEntry>[] = [
  { key: 'effect', keep: always },
  { key: 'frigate', keep: always },
  { key: 'destroyer', keep: always },
  { key: 'cruiser', keep: always },
  { key: 'capitalShip', keep: always },
];

const ITEM_COST_FIELDS: readonly JsonField<ItemCost>[] = [
  { key: 'itemId', keep: always },
  { key: 'quantity', write: (cost) => cost.quantity || 0, keep: always },
];

const EFFECT_ENTRIES = listOf('effect entry', EFFECT_ENTRY_FIELDS);
const HULL_SIZE_EFFECT_ENTRIES = listOf('hull-size effect entry', HULL_SIZE_EFFECT_FIELDS);

const INTEGRATED_EFFECTS_FIELDS: readonly JsonField<IntegratedEffects>[] = [
  { key: 'effects', nested: EFFECT_ENTRIES },
  { key: 'hullSizeEffects', nested: HULL_SIZE_EFFECT_ENTRIES },
  { key: 'effectText' },
];

export const SKILL_TYPE_FIELDS: readonly JsonField<SkillType>[] = [
  { key: 'id', keep: always },
  { key: 'name', keep: always },
  { key: 'icon', keep: always },
  { key: 'tier', write: tierOf, keep: (tier) => tier !== 'SMALL' },
  { key: 'effects', nested: EFFECT_ENTRIES },
  { key: 'hullSizeEffects', nested: HULL_SIZE_EFFECT_ENTRIES },
  { key: 'integrated', nested: recordOf('the integrated block', INTEGRATED_EFFECTS_FIELDS) },
  { key: 'vanillaHullMod' },
  { key: 'itemCost', nested: recordOf('the item cost', ITEM_COST_FIELDS), keep: (_cost, type) => Boolean(type.itemCost?.itemId) },
  { key: 'temporaryAfterDeploymentSeconds' },
  { key: 'requiredHullSizes' },
  { key: 'unlockConditions', write: (type) => serializeUnlockConditions(type.unlockConditions) },
  { key: 'exclusiveHullMods' },
  { key: 'phantomHullMods' },
  { key: 'exclusiveSkillTypes' },
  { key: 'options' },
  { key: 'flavour' },
  { key: 'flavourAutomated' },
  { key: 'effectText' },
  { key: 'todo' },
  { key: 'tags' },
  { key: 'moduleShare' },
];

export const TREE_NODE_FIELDS: readonly JsonField<TreeNode>[] = [
  { key: 'id', keep: always },
  { key: 'type', keep: always },
  { key: 'connectedTo', keep: always },
  { key: 'x', keep: always },
  { key: 'y', keep: always },
  { key: 'orbitAnchorId' },
  { key: 'orbitAngle', keep: (_angle, node) => Boolean(node.orbitAnchorId) },
  { key: 'ringBeltPath' },
  { key: 'ringBeltColor' },
  { key: 'ringBeltWidth' },
  { key: 'wormholeColor' },
  { key: 'pairedWith' },
  { key: 'tags' },
];

function hasShapeBesidesCircle(anchor: OrbitAnchor): boolean {
  return Boolean(anchor.shape) && anchor.shape !== 'circle';
}

export const ORBIT_ANCHOR_FIELDS: readonly JsonField<OrbitAnchor>[] = [
  { key: 'id', keep: always },
  { key: 'x', keep: always },
  { key: 'y', keep: always },
  { key: 'radius', keep: always },
  { key: 'shape', keep: (_shape, anchor) => hasShapeBesidesCircle(anchor) },
  { key: 'aspectRatio', write: (anchor) => anchor.aspectRatio || ANCHOR_RECTANGLE_ASPECT, keep: (_ratio, anchor) => anchor.shape === 'rectangle' },
  { key: 'rotation', keep: (rotation, anchor) => hasShapeBesidesCircle(anchor) && Boolean(rotation) },
];

export const CONNECTOR_CURVE_FIELDS: readonly JsonField<ConnectorCurve>[] = [
  { key: 'a', keep: always },
  { key: 'b', keep: always },
  { key: 'controlX', keep: always },
  { key: 'controlY', keep: always },
];

export const NODE_PAIR_FIELDS: readonly JsonField<NodePair>[] = [
  { key: 'a', keep: always },
  { key: 'b', keep: always },
];
