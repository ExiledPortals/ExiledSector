import { always, refuseUnknownFields, writeFields, type JsonField } from './fieldSchema.ts';
import { angleDegrees, normalizeDegrees, rotateAroundOrigin, type Point } from './geometry.ts';

export type DecorationKind = 'star' | 'image' | 'ringBelt' | 'threatUnit' | 'serpent' | 'shroudedMaw' | 'hypershunt';

interface DecorationBase {
  id: string;
  x: number;
  y: number;
  tags?: string[];
}

export interface StarDecoration extends DecorationBase {
  kind: 'star';
  radius: number;
  starType: string;
  color: string | null;
  overlayPath?: string;
  overlaySize?: number;
  overlayAlpha?: number;
  overlayColor?: string;
  noAurora?: boolean;
}

export interface ImageDecoration extends DecorationBase {
  kind: 'image';
  width: number;
  height: number;
  imagePath: string | null;
  rotation: number;
  rotationSpeed: number;
  behindStars?: boolean;
  parallax?: number;
}

export interface RingBeltDecoration extends DecorationBase {
  kind: 'ringBelt';
  innerRadius: number;
  outerRadius: number;
  ringArtPath: string;
  rotation: number;
  rotationSpeed: number;
}

export interface ThreatUnitDecoration extends DecorationBase {
  kind: 'threatUnit';
  unitType: string;
  length: number;
  rotation: number;
}

export interface OrbitFields {
  orbitRadius: number;
  orbitSeconds: number;
  clockwise: boolean;
  startAngle: number;
}

export interface SerpentDecoration extends DecorationBase, OrbitFields {
  kind: 'serpent';
  wobble: number;
  wobbleWaves: number;
  wobblePhase: number;
}

export interface ShroudedMawDecoration extends DecorationBase {
  kind: 'shroudedMaw';
  length: number;
  rotation: number;
}

export interface HypershuntDecoration extends DecorationBase, OrbitFields {
  kind: 'hypershunt';
  size: number;
}

export type Decoration =
  | StarDecoration
  | ImageDecoration
  | RingBeltDecoration
  | ThreatUnitDecoration
  | SerpentDecoration
  | ShroudedMawDecoration
  | HypershuntDecoration;

export type DecorationOfKind<TKind extends DecorationKind> = Extract<Decoration, { kind: TKind }>;

export interface DecorationHandle {
  name: string;
  x: number;
  y: number;
  rotates: boolean;
}

export interface NewDecorationContext {
  imagePath: string | null;
  region: string | undefined;
}

type JsonRecord = Record<string, unknown>;

export interface DecorationField<TDecoration> extends JsonField<TDecoration> {
  read: (value: unknown) => unknown;
}

export interface DecorationKindSpec<TKind extends DecorationKind> {
  kind: TKind;
  label: string;
  idPrefix: string;
  fields: readonly DecorationField<DecorationOfKind<TKind>>[];
  create: (id: string, at: Point, context: NewDecorationContext) => DecorationOfKind<TKind>;
  handles: (decoration: DecorationOfKind<TKind>) => DecorationHandle[];
  dragHandle: (decoration: DecorationOfKind<TKind>, handle: string, world: Point) => void;
  reach: (decoration: DecorationOfKind<TKind>) => number;
}

export const DEFAULT_STAR_COLOR = '#fff2c0';
export const DEFAULT_THREAT_UNIT_LENGTH = 600;
export const DEFAULT_SHROUDED_MAW_LENGTH = 620;
export const SHROUDED_MAW_SPRITE_PATH = 'graphics/ships/shroud/maw_base.png';
export const SHROUDED_MAW_HEIGHT_PER_LENGTH = 256 / 384;
export const HYPERSHUNT_SPRITE_PATH = 'graphics/stations/coronal_shunt2.png';
export const DEFAULT_HYPERSHUNT_SIZE = 300;
const MIN_DECORATION_SIZE = 20;

export function clampDecorationSize(size: number): number {
  return Math.max(MIN_DECORATION_SIZE, size);
}

export function setRingInnerRadius(belt: Pick<RingBeltDecoration, 'innerRadius' | 'outerRadius'>, radius: number): void {
  belt.innerRadius = Math.max(0, Math.min(radius, belt.outerRadius - MIN_DECORATION_SIZE));
}

export function setRingOuterRadius(belt: Pick<RingBeltDecoration, 'innerRadius' | 'outerRadius'>, radius: number): void {
  belt.outerRadius = Math.max(belt.innerRadius + MIN_DECORATION_SIZE, radius);
}
const ROTATE_HANDLE_GAP = 24;

export const VANILLA_STAR_TYPES = [
  'star_yellow',
  'star_white',
  'star_blue_giant',
  'star_blue_supergiant',
  'star_orange',
  'star_orange_giant',
  'star_red_dwarf',
  'star_red_giant',
  'star_red_supergiant',
  'star_browndwarf',
  'star_neutron',
  'black_hole',
];

export const RING_BELT_STYLES = [
  { value: 'asteroids', label: 'Asteroids' },
  { value: 'ice', label: 'Ice' },
  { value: 'dust', label: 'Dust' },
  { value: 'special', label: 'Special' },
];

export function ringBeltArtPath(style: string): string {
  return `graphics/planets/ring_band_${style}.png`;
}

export function ringBeltStyleOf(ringArtPath: string): string | null {
  return RING_BELT_STYLES.find((style) => ringBeltArtPath(style.value) === ringArtPath)?.value ?? null;
}

export type ThreatUnitType = 'fabricator' | 'hive';

export const THREAT_UNIT_TYPES: ThreatUnitType[] = ['fabricator', 'hive'];

export interface ThreatUnitSprite {
  label: string;
  spritePath: string;
  widthPerLength: number;
}

export const THREAT_UNIT_SPRITES: Record<ThreatUnitType, ThreatUnitSprite> = {
  fabricator: { label: 'Fabricator', spritePath: 'graphics/ships/threat/fabricator.png', widthPerLength: 380 / 370 },
  hive: { label: 'Hive', spritePath: 'graphics/ships/threat/threat_hive.png', widthPerLength: 212 / 280 },
};

export function threatUnitSprite(unitType: string): ThreatUnitSprite {
  return THREAT_UNIT_TYPES.includes(unitType as ThreatUnitType) ? THREAT_UNIT_SPRITES[unitType as ThreatUnitType] : THREAT_UNIT_SPRITES.fabricator;
}

function distance(decoration: Point, world: Point): number {
  return Math.hypot(world.x - decoration.x, world.y - decoration.y);
}

function rotationTowards(decoration: Point, world: Point): number {
  return Math.round(normalizeDegrees(angleDegrees(decoration.x, decoration.y, world.x, world.y) + 90));
}

function readOptionalNumber(value: unknown): number | undefined {
  return typeof value === 'number' && Number.isFinite(value) ? value : undefined;
}

function readNumber(fallback: number): (value: unknown) => number {
  return (value) => readOptionalNumber(value) ?? fallback;
}

function readOptionalText(value: unknown): string | undefined {
  return typeof value === 'string' && value !== '' ? value : undefined;
}

function readTextOrNull(value: unknown): string | null {
  return readOptionalText(value) ?? null;
}

function readText(fallback: string): (value: unknown) => string {
  return (value) => readOptionalText(value) ?? fallback;
}

function readFlag(value: unknown): true | undefined {
  return value === true || undefined;
}

function createBase<TKind extends DecorationKind>(kind: TKind, id: string, at: Point, context: NewDecorationContext): DecorationBase & { kind: TKind } {
  return { kind, id, x: at.x, y: at.y, tags: context.region ? [context.region] : undefined };
}

function rotatedHandles(center: Point, halfLength: number, rotation: number, resize: Point): DecorationHandle[] {
  const rotate = rotateAroundOrigin(0, -halfLength - ROTATE_HANDLE_GAP, rotation);
  return [
    { name: 'resize', x: center.x + resize.x, y: center.y + resize.y, rotates: false },
    { name: 'rotate', x: center.x + rotate.x, y: center.y + rotate.y, rotates: true },
  ];
}

interface LengthAndRotation extends Point {
  length: number;
  rotation: number;
}

function lengthAndRotationHandles(decoration: LengthAndRotation, lengthDirection: Point, halfHeight: number): DecorationHandle[] {
  const halfLength = decoration.length / 2;
  const resize = rotateAroundOrigin(lengthDirection.x * halfLength, lengthDirection.y * halfLength, decoration.rotation || 0);
  return rotatedHandles(decoration, halfHeight, decoration.rotation || 0, resize);
}

function dragLengthOrRotation(decoration: LengthAndRotation, handle: string, world: Point): void {
  if (handle === 'rotate') {
    decoration.rotation = rotationTowards(decoration, world);
  } else {
    decoration.length = clampDecorationSize(Math.round(distance(decoration, world) * 2));
  }
}

type CentredOrbit = Point & OrbitFields;

export function pointOnCircle(center: Point, radius: number, angleInDegrees: number): Point {
  const angle = (angleInDegrees * Math.PI) / 180;
  return { x: center.x + radius * Math.cos(angle), y: center.y + radius * Math.sin(angle) };
}

function orbitFields(clockwiseWhenMissing: boolean, keepClockwise: (clockwise: unknown) => boolean): readonly DecorationField<OrbitFields>[] {
  return [
    { key: 'orbitRadius', read: readNumber(0), keep: always },
    { key: 'orbitSeconds', read: readNumber(0), keep: always },
    { key: 'clockwise', read: (clockwise) => (typeof clockwise === 'boolean' ? clockwise : clockwiseWhenMissing), keep: keepClockwise },
    { key: 'startAngle', read: readNumber(0) },
  ];
}

function orbitHandles(orbit: CentredOrbit, startPoint: Point): DecorationHandle[] {
  const radius = pointOnCircle(orbit, orbit.orbitRadius, orbit.startAngle + 180);
  return [
    { name: 'radius', x: radius.x, y: radius.y, rotates: false },
    { name: 'start', x: startPoint.x, y: startPoint.y, rotates: true },
  ];
}

function dragOrbitHandle(orbit: CentredOrbit, handle: string, world: Point): void {
  if (handle === 'start') {
    orbit.startAngle = Math.round(normalizeDegrees(angleDegrees(orbit.x, orbit.y, world.x, world.y)));
  } else {
    orbit.orbitRadius = clampDecorationSize(Math.round(distance(orbit, world)));
  }
}

const STAR: DecorationKindSpec<'star'> = {
  kind: 'star',
  label: 'Star',
  idPrefix: 'star',
  fields: [
    { key: 'radius', read: readNumber(0), keep: always },
    { key: 'starType', read: readText('star_yellow'), write: (star) => star.starType || 'star_yellow', keep: always },
    { key: 'color', read: readTextOrNull },
    { key: 'overlayPath', read: readOptionalText },
    { key: 'overlaySize', read: readOptionalNumber, keep: (size, star) => Boolean(star.overlayPath) && size !== undefined },
    { key: 'overlayAlpha', read: readOptionalNumber, keep: (alpha, star) => Boolean(star.overlayPath) && alpha !== undefined },
    { key: 'overlayColor', read: readOptionalText, keep: (color, star) => Boolean(star.overlayPath) && Boolean(color) },
    { key: 'noAurora', read: readFlag },
  ],
  create: (id, at, context) => ({ ...createBase('star', id, at, context), radius: 850, starType: 'star_yellow', color: null }),
  handles: (star) => [{ name: 'radius', x: star.x + star.radius, y: star.y, rotates: false }],
  dragHandle: (star, _handle, world) => {
    star.radius = clampDecorationSize(Math.round(distance(star, world)));
  },
  reach: (star) => star.radius,
};

const NO_PARALLAX = 1;

function readParallax(value: unknown): number | undefined {
  const parallax = readOptionalNumber(value);
  return parallax === NO_PARALLAX ? undefined : parallax;
}

const IMAGE: DecorationKindSpec<'image'> = {
  kind: 'image',
  label: 'Image',
  idPrefix: 'image',
  fields: [
    { key: 'width', read: readNumber(0), keep: always },
    { key: 'height', read: readNumber(0), keep: always },
    { key: 'imagePath', read: readTextOrNull, write: (image) => image.imagePath || '', keep: always },
    { key: 'rotation', read: readNumber(0) },
    { key: 'rotationSpeed', read: readNumber(0) },
    { key: 'behindStars', read: readFlag },
    { key: 'parallax', read: readParallax, keep: (parallax) => parallax !== undefined && parallax !== NO_PARALLAX },
  ],
  create: (id, at, context) => ({
    ...createBase('image', id, at, context),
    width: 800,
    height: 800,
    imagePath: context.imagePath,
    rotation: 0,
    rotationSpeed: 0,
  }),
  handles: (image) => rotatedHandles(image, image.height / 2, image.rotation || 0, rotateAroundOrigin(image.width / 2, image.height / 2, image.rotation || 0)),
  dragHandle: (image, handle, world) => {
    if (handle === 'rotate') {
      image.rotation = rotationTowards(image, world);
      return;
    }
    const local = rotateAroundOrigin(world.x - image.x, world.y - image.y, -(image.rotation || 0));
    image.width = clampDecorationSize(Math.round(Math.abs(local.x) * 2));
    image.height = clampDecorationSize(Math.round(Math.abs(local.y) * 2));
  },
  reach: (image) => Math.hypot(image.width, image.height) / 2,
};

const RING_BELT: DecorationKindSpec<'ringBelt'> = {
  kind: 'ringBelt',
  label: 'Ring belt',
  idPrefix: 'ring_belt',
  fields: [
    { key: 'innerRadius', read: readNumber(0), keep: always },
    { key: 'outerRadius', read: readNumber(0), keep: always },
    { key: 'ringArtPath', read: readText(ringBeltArtPath('asteroids')), keep: always },
    { key: 'rotation', read: readNumber(0) },
    { key: 'rotationSpeed', read: readNumber(0) },
  ],
  create: (id, at, context) => ({
    ...createBase('ringBelt', id, at, context),
    innerRadius: 1400,
    outerRadius: 1700,
    ringArtPath: ringBeltArtPath('asteroids'),
    rotation: 0,
    rotationSpeed: 0,
  }),
  handles: (belt) => [
    { name: 'inner', x: belt.x + belt.innerRadius, y: belt.y, rotates: false },
    { name: 'outer', x: belt.x + belt.outerRadius, y: belt.y, rotates: false },
  ],
  dragHandle: (belt, handle, world) => {
    const radius = Math.round(distance(belt, world));
    if (handle === 'inner') {
      setRingInnerRadius(belt, radius);
    } else {
      setRingOuterRadius(belt, radius);
    }
  },
  reach: (belt) => belt.outerRadius,
};

const THREAT_UNIT: DecorationKindSpec<'threatUnit'> = {
  kind: 'threatUnit',
  label: 'Threat unit',
  idPrefix: 'threat_unit',
  fields: [
    { key: 'unitType', read: readText('fabricator'), write: (unit) => unit.unitType || 'fabricator', keep: always },
    { key: 'length', read: readNumber(DEFAULT_THREAT_UNIT_LENGTH), keep: always },
    { key: 'rotation', read: readNumber(0) },
  ],
  create: (id, at, context) => ({ ...createBase('threatUnit', id, at, context), unitType: 'fabricator', length: DEFAULT_THREAT_UNIT_LENGTH, rotation: 0 }),
  handles: (unit) => lengthAndRotationHandles(unit, { x: 0, y: 1 }, unit.length / 2),
  dragHandle: dragLengthOrRotation,
  reach: (unit) => (unit.length * Math.max(1, threatUnitSprite(unit.unitType).widthPerLength)) / 2,
};

export function serpentPathPoint(serpent: SerpentDecoration, angleInDegrees: number): Point {
  const angle = (angleInDegrees * Math.PI) / 180;
  const radius = serpent.orbitRadius * (1 + serpent.wobble * Math.sin(serpent.wobbleWaves * angle + (serpent.wobblePhase * Math.PI) / 180));
  return pointOnCircle(serpent, radius, angleInDegrees);
}

const SERPENT: DecorationKindSpec<'serpent'> = {
  kind: 'serpent',
  label: 'Serpent',
  idPrefix: 'serpent',
  fields: [
    ...orbitFields(true, always),
    { key: 'wobble', read: readNumber(0) },
    { key: 'wobbleWaves', read: readNumber(0) },
    { key: 'wobblePhase', read: readNumber(0) },
  ],
  create: (id, at, context) => ({
    ...createBase('serpent', id, at, context),
    orbitRadius: 1500,
    orbitSeconds: 150,
    clockwise: true,
    startAngle: 0,
    wobble: 0.12,
    wobbleWaves: 9,
    wobblePhase: 0,
  }),
  handles: (serpent) => orbitHandles(serpent, serpentPathPoint(serpent, serpent.startAngle)),
  dragHandle: dragOrbitHandle,
  reach: (serpent) => serpent.orbitRadius * (1 + Math.abs(serpent.wobble)),
};

const SHROUDED_MAW: DecorationKindSpec<'shroudedMaw'> = {
  kind: 'shroudedMaw',
  label: 'Shrouded Maw',
  idPrefix: 'shrouded_maw',
  fields: [
    { key: 'length', read: readNumber(DEFAULT_SHROUDED_MAW_LENGTH), keep: always },
    { key: 'rotation', read: readNumber(0) },
  ],
  create: (id, at, context) => ({ ...createBase('shroudedMaw', id, at, context), length: DEFAULT_SHROUDED_MAW_LENGTH, rotation: 0 }),
  handles: (maw) => lengthAndRotationHandles(maw, { x: 1, y: 0 }, (maw.length * SHROUDED_MAW_HEIGHT_PER_LENGTH) / 2),
  dragHandle: dragLengthOrRotation,
  reach: (maw) => maw.length / 2,
};

export function hypershuntPosition(hypershunt: HypershuntDecoration): Point {
  return pointOnCircle(hypershunt, hypershunt.orbitRadius, hypershunt.startAngle);
}

const HYPERSHUNT: DecorationKindSpec<'hypershunt'> = {
  kind: 'hypershunt',
  label: 'Coronal hypershunt',
  idPrefix: 'hypershunt',
  fields: [...orbitFields(false, (clockwise) => clockwise === true), { key: 'size', read: readNumber(DEFAULT_HYPERSHUNT_SIZE), keep: always }],
  create: (id, at, context) => ({
    ...createBase('hypershunt', id, at, context),
    orbitRadius: 1100,
    orbitSeconds: 550,
    clockwise: false,
    startAngle: 0,
    size: DEFAULT_HYPERSHUNT_SIZE,
  }),
  handles: (hypershunt) => {
    const shunt = hypershuntPosition(hypershunt);
    const size = pointOnCircle(hypershunt, hypershunt.orbitRadius + hypershunt.size / 2, hypershunt.startAngle);
    return [...orbitHandles(hypershunt, shunt), { name: 'size', x: size.x, y: size.y, rotates: false }];
  },
  dragHandle: (hypershunt, handle, world) => {
    if (handle === 'size') {
      hypershunt.size = clampDecorationSize(Math.round(distance(hypershuntPosition(hypershunt), world) * 2));
    } else {
      dragOrbitHandle(hypershunt, handle, world);
    }
  },
  reach: (hypershunt) => hypershunt.orbitRadius + hypershunt.size / 2,
};

export const DECORATION_KINDS: { [TKind in DecorationKind]: DecorationKindSpec<TKind> } = {
  star: STAR,
  image: IMAGE,
  ringBelt: RING_BELT,
  threatUnit: THREAT_UNIT,
  serpent: SERPENT,
  shroudedMaw: SHROUDED_MAW,
  hypershunt: HYPERSHUNT,
};

export const DECORATION_KIND_ORDER: DecorationKind[] = ['star', 'image', 'ringBelt', 'threatUnit', 'serpent', 'shroudedMaw', 'hypershunt'];

export function decorationSpec<TKind extends DecorationKind>(kind: TKind): DecorationKindSpec<TKind> {
  return DECORATION_KINDS[kind];
}

function isDecorationKind(value: unknown): value is DecorationKind {
  return typeof value === 'string' && value in DECORATION_KINDS;
}

export const RETIRED_DECORATION_LISTS = ['stars', 'staticImages', 'ringBelts', 'threatUnits'];

const LEADING_FIELDS: readonly DecorationField<Decoration>[] = [
  { key: 'kind', read: (kind) => kind, keep: always },
  { key: 'id', read: (id) => (typeof id === 'string' ? id : ''), keep: always },
  { key: 'x', read: readNumber(0), keep: always },
  { key: 'y', read: readNumber(0), keep: always },
];

const TAGS_FIELD: DecorationField<Decoration> = { key: 'tags', read: (tags) => (Array.isArray(tags) ? (tags as string[]).slice() : undefined) };

function fieldsOfKind(kind: DecorationKind): readonly DecorationField<never>[] {
  return [...LEADING_FIELDS, ...DECORATION_KINDS[kind].fields, TAGS_FIELD];
}

function readFields(json: JsonRecord, fields: readonly DecorationField<never>[]): JsonRecord {
  return Object.fromEntries(fields.map((field) => [field.key, field.read(json[field.key])]));
}

export function parseDecorations(entries: unknown, fileName: string): Decoration[] {
  if (!Array.isArray(entries)) {
    return [];
  }
  return entries.map((entry): Decoration => {
    const json = (entry ?? {}) as JsonRecord;
    if (!isDecorationKind(json.kind)) {
      throw new Error(`${fileName} has decoration "${String(json.id)}" of unknown kind "${String(json.kind)}"; the editor would drop it on save`);
    }
    const fields = fieldsOfKind(json.kind);
    refuseUnknownFields(json, fields, fileName, `${DECORATION_KINDS[json.kind].label.toLowerCase()} decoration "${String(json.id)}"`);
    return readFields(json, fields) as unknown as Decoration;
  });
}

export function serializeDecoration(decoration: Decoration): JsonRecord {
  return writeFields(decoration as never, fieldsOfKind(decoration.kind));
}

export function decorationHandles(decoration: Decoration): DecorationHandle[] {
  return (DECORATION_KINDS[decoration.kind] as DecorationKindSpec<DecorationKind>).handles(decoration as never);
}

export function dragDecorationHandle(decoration: Decoration, handle: string, world: Point): void {
  (DECORATION_KINDS[decoration.kind] as DecorationKindSpec<DecorationKind>).dragHandle(decoration as never, handle, world);
}

export function decorationReach(decoration: Decoration): number {
  return (DECORATION_KINDS[decoration.kind] as DecorationKindSpec<DecorationKind>).reach(decoration as never);
}

export function decorationById(document: { decorations: Decoration[] }, decorationId: string): Decoration | undefined {
  return document.decorations.find((decoration) => decoration.id === decorationId);
}

export function decorationsOfKind<TKind extends DecorationKind>(decorations: readonly Decoration[], kind: TKind): DecorationOfKind<TKind>[] {
  return decorations.filter((decoration): decoration is DecorationOfKind<TKind> => decoration.kind === kind);
}

export function sortDecorationsByKind(decorations: readonly Decoration[]): Decoration[] {
  return DECORATION_KIND_ORDER.flatMap((kind) => decorations.filter((decoration) => decoration.kind === kind));
}
