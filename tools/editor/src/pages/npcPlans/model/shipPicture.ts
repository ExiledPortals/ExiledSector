import type { SampleContent } from '../../../shared/sampleContent/sampleContent.ts';

export const MARK_EMPTY_MOUNTS = true;

export const GAME_GRAPHICS_URL = '/api/game-graphics/';
const STARSCAPES = [1, 2, 3, 4, 5, 6].map((number) => `graphics/backgrounds/background${number}.jpg`);
const BOX_MARGIN_SHARE = 0.1;
const MAX_HULL_SCALE = 2;
const DEGREES_TO_RADIANS = Math.PI / 180;
const HARDPOINT_PIVOT_FROM_TOP = 0.75;
const TURRET_PIVOT_FROM_TOP = 0.5;
const HARDPOINT_ORDER = 0;
const TURRET_ORDER = 20;
const SIZE_ORDER_STEP = 2;
const ABOVE_ALL_WEAPONS_ORDER = 100000;
const SIDE_ORDER_DIVISOR = 10000;
const FORWARD_ORDER_DIVISOR = 10000000;
const MIN_MARKER_PIXELS = 2.5;
const UNDRAWN_SLOT_TYPES = ['DECORATIVE', 'SYSTEM', 'STATION_MODULE', 'LAUNCH_BAY'];
const UNFITTABLE_SLOT_TYPES = [...UNDRAWN_SLOT_TYPES, 'BUILT_IN'];
const WEAPON_SIZES = ['SMALL', 'MEDIUM', 'LARGE'];
const MARKER_RADIUS_BY_SIZE: Record<string, number> = { SMALL: 5, MEDIUM: 8, LARGE: 12 };
const MOUNT_COLOURS: Record<string, string> = {
  BALLISTIC: '#ffd200',
  ENERGY: '#4bb4ff',
  MISSILE: '#9bff00',
  HYBRID: '#ff8c1a',
  COMPOSITE: '#c8e632',
  SYNERGY: '#28e6be',
  UNIVERSAL: '#f0f0f0',
};
const UNKNOWN_MOUNT_COLOUR = '#b4b4b4';

export interface PictureHull {
  sprite: string;
  width: number;
  height: number;
  centerX: number;
  centerY: number;
}

export interface LoadedMissile {
  sprite: string;
  width: number;
  height: number;
  centerX: number;
  centerY: number;
}

export interface PictureWeapon {
  id: string;
  specClass: string;
  type: string;
  size: string;
  visualRecoil: number;
  renderHints: string[];
  renderBelowAllWeapons: boolean;
  renderAboveAllWeapons: boolean;
  turretSprite: string | null;
  turretUnderSprite: string | null;
  turretGunSprite: string | null;
  hardpointSprite: string | null;
  hardpointUnderSprite: string | null;
  hardpointGunSprite: string | null;
  turretOffsets: number[];
  turretAngleOffsets: number[];
  hardpointOffsets: number[];
  hardpointAngleOffsets: number[];
  loadedMissile: LoadedMissile | null;
}

export interface PictureSlot {
  id: string;
  x: number;
  y: number;
  angle: number;
  arc: number;
  type: string;
  size: string;
  mount: string;
  renderOrderMod: number;
  weapon: PictureWeapon | null;
}

export interface PictureWing {
  id: string;
  sprite: string;
  width: number;
  height: number;
}

export interface ShipPicture {
  hull: PictureHull;
  slots: PictureSlot[];
  wings: PictureWing[];
}

export interface BackgroundInstruction {
  kind: 'background';
  image: string;
  focusX: number;
  focusY: number;
}

export interface SpriteInstruction {
  kind: 'sprite';
  image: string;
  x: number;
  y: number;
  rotation: number;
  scale: number;
  pivotX: number;
  pivotY: number;
  width: number | null;
  height: number | null;
  additive: boolean;
}

export interface EmptyMountInstruction {
  kind: 'emptyMount';
  x: number;
  y: number;
  rotation: number;
  radius: number;
  hardpoint: boolean;
  colour: string;
}

export type DrawInstruction = BackgroundInstruction | SpriteInstruction | EmptyMountInstruction;

interface MountPoint {
  x: number;
  y: number;
  scale: number;
}

interface WeaponSprites {
  base: string | null;
  under: string | null;
  gun: string | null;
  offsets: number[];
  angleOffsets: number[];
}

export function graphicsUrl(gamePath: string, content: SampleContent = 'vanilla'): string {
  const url = GAME_GRAPHICS_URL + gamePath.split('/').map(encodeURIComponent).join('/');
  return content === 'modded' ? `${url}?content=modded` : url;
}

function textHash(text: string): number {
  let hash = 0;
  for (const character of text) {
    hash = (hash * 31 + character.charCodeAt(0)) >>> 0;
  }
  return hash;
}

export function starscapeFor(seedText: string): BackgroundInstruction {
  const hash = textHash(seedText);
  return { kind: 'background', image: STARSCAPES[hash % STARSCAPES.length], focusX: ((hash >>> 8) % 101) / 100, focusY: ((hash >>> 16) % 101) / 100 };
}

function isHardpoint(slot: PictureSlot): boolean {
  return slot.mount === 'HARDPOINT';
}

function isDrawnSlot(slot: PictureSlot): boolean {
  return slot.mount !== 'HIDDEN' && !UNDRAWN_SLOT_TYPES.includes(slot.type);
}

function isEmptyFittableSlot(slot: PictureSlot): boolean {
  return slot.weapon === null && slot.mount !== 'HIDDEN' && !UNFITTABLE_SLOT_TYPES.includes(slot.type);
}

function rendersLoadedMissiles(weapon: PictureWeapon): boolean {
  return weapon.loadedMissile !== null && weapon.renderHints.some((hint) => hint === 'RENDER_LOADED_MISSILES' || hint === 'RENDER_LOADED_MISSILES_UNLESS_HIDDEN');
}

function drawsBarrel(weapon: PictureWeapon): boolean {
  return weapon.specClass === 'projectile' && weapon.visualRecoil !== 0;
}

function weaponRenderOrder(slot: PictureSlot, weapon: PictureWeapon): number {
  const offCentre = Math.abs(slot.y) / SIDE_ORDER_DIVISOR + Math.abs(slot.x) / FORWARD_ORDER_DIVISOR;
  if (weapon.renderBelowAllWeapons) {
    return -offCentre + slot.renderOrderMod;
  }
  if (weapon.renderAboveAllWeapons) {
    return ABOVE_ALL_WEAPONS_ORDER - offCentre + slot.renderOrderMod;
  }
  const sizeOrder = Math.max(0, WEAPON_SIZES.indexOf(weapon.size)) * SIZE_ORDER_STEP;
  const mountOrder = isHardpoint(slot) ? HARDPOINT_ORDER : TURRET_ORDER;
  const missileOrder = weapon.type === 'MISSILE' && rendersLoadedMissiles(weapon) ? 1 : 0;
  return sizeOrder + mountOrder - missileOrder - offCentre + slot.renderOrderMod;
}

function spritesFor(slot: PictureSlot, weapon: PictureWeapon): WeaponSprites {
  return isHardpoint(slot)
    ? { base: weapon.hardpointSprite, under: weapon.hardpointUnderSprite, gun: weapon.hardpointGunSprite, offsets: weapon.hardpointOffsets, angleOffsets: weapon.hardpointAngleOffsets }
    : { base: weapon.turretSprite, under: weapon.turretUnderSprite, gun: weapon.turretGunSprite, offsets: weapon.turretOffsets, angleOffsets: weapon.turretAngleOffsets };
}

function canvasRotation(gameAngle: number): number {
  return -gameAngle * DEGREES_TO_RADIANS;
}

function weaponLayer(slot: PictureSlot, point: MountPoint, image: string, additive: boolean): SpriteInstruction {
  return {
    kind: 'sprite',
    image,
    x: point.x,
    y: point.y,
    rotation: canvasRotation(slot.angle),
    scale: point.scale,
    pivotX: 0.5,
    pivotY: isHardpoint(slot) ? HARDPOINT_PIVOT_FROM_TOP : TURRET_PIVOT_FROM_TOP,
    width: null,
    height: null,
    additive,
  };
}

function loadedMissiles(slot: PictureSlot, point: MountPoint, missile: LoadedMissile, sprites: WeaponSprites, additive: boolean): SpriteInstruction[] {
  const facing = slot.angle * DEGREES_TO_RADIANS;
  const forward = { x: -Math.sin(facing), y: -Math.cos(facing) };
  const left = { x: -Math.cos(facing), y: Math.sin(facing) };
  const instructions: SpriteInstruction[] = [];
  for (let index = 0; index + 1 < sprites.offsets.length; index += 2) {
    const ahead = sprites.offsets[index];
    const aside = sprites.offsets[index + 1];
    instructions.push({
      kind: 'sprite',
      image: missile.sprite,
      x: point.x + point.scale * (ahead * forward.x + aside * left.x),
      y: point.y + point.scale * (ahead * forward.y + aside * left.y),
      rotation: canvasRotation(slot.angle + (sprites.angleOffsets[index / 2] ?? 0)),
      scale: point.scale,
      pivotX: missile.centerX / missile.width,
      pivotY: 1 - missile.centerY / missile.height,
      width: missile.width,
      height: missile.height,
      additive,
    });
  }
  return instructions;
}

function weaponBody(slot: PictureSlot, weapon: PictureWeapon, point: MountPoint): SpriteInstruction[] {
  const sprites = spritesFor(slot, weapon);
  const additive = weapon.renderHints.includes('RENDER_ADDITIVE');
  const missiles = weapon.loadedMissile !== null && rendersLoadedMissiles(weapon) ? loadedMissiles(slot, point, weapon.loadedMissile, sprites, additive) : [];
  const missilesBelow = weapon.renderHints.includes('RENDER_MISSILES_BELOW');
  const barrel = sprites.gun !== null && drawsBarrel(weapon) ? [weaponLayer(slot, point, sprites.gun, false)] : [];
  const barrelBelow = weapon.renderHints.includes('RENDER_BARREL_BELOW');
  const base = sprites.base === null ? [] : [weaponLayer(slot, point, sprites.base, additive)];
  return [...(missilesBelow ? missiles : []), ...(barrelBelow ? barrel : []), ...base, ...(barrelBelow ? [] : barrel), ...(missilesBelow ? [] : missiles)];
}

function emptyMountMarker(slot: PictureSlot, point: MountPoint): EmptyMountInstruction {
  return {
    kind: 'emptyMount',
    x: point.x,
    y: point.y,
    rotation: canvasRotation(slot.angle),
    radius: Math.max(MIN_MARKER_PIXELS, (MARKER_RADIUS_BY_SIZE[slot.size] ?? MARKER_RADIUS_BY_SIZE.SMALL) * point.scale),
    hardpoint: isHardpoint(slot),
    colour: MOUNT_COLOURS[slot.type] ?? UNKNOWN_MOUNT_COLOUR,
  };
}

export function hullScale(hull: PictureHull, boxSize: number): number {
  const room = boxSize * (1 - 2 * BOX_MARGIN_SHARE);
  return Math.min(room / Math.max(1, hull.width), room / Math.max(1, hull.height), MAX_HULL_SCALE);
}

export function shipDrawInstructions(picture: ShipPicture, boxSize: number, seedText: string): DrawInstruction[] {
  const { hull } = picture;
  const scale = hullScale(hull, boxSize);
  const shipX = (boxSize - hull.width * scale) / 2 + hull.centerX * scale;
  const shipY = (boxSize - hull.height * scale) / 2 + (hull.height - hull.centerY) * scale;
  const pointOf = (slot: PictureSlot): MountPoint => ({ x: shipX - slot.y * scale, y: shipY - slot.x * scale, scale });
  const hullSprite: SpriteInstruction = {
    kind: 'sprite',
    image: hull.sprite,
    x: shipX,
    y: shipY,
    rotation: 0,
    scale,
    pivotX: hull.centerX / Math.max(1, hull.width),
    pivotY: 1 - hull.centerY / Math.max(1, hull.height),
    width: hull.width,
    height: hull.height,
    additive: false,
  };
  const fitted = picture.slots
    .filter((slot): slot is PictureSlot & { weapon: PictureWeapon } => slot.weapon !== null && isDrawnSlot(slot))
    .sort((first, second) => weaponRenderOrder(first, first.weapon) - weaponRenderOrder(second, second.weapon) || first.id.localeCompare(second.id));
  const unders = fitted.flatMap((slot) => {
    const under = spritesFor(slot, slot.weapon).under;
    return under === null ? [] : [weaponLayer(slot, pointOf(slot), under, slot.weapon.renderHints.includes('RENDER_ADDITIVE'))];
  });
  const bodies = fitted.flatMap((slot) => weaponBody(slot, slot.weapon, pointOf(slot)));
  const markers = MARK_EMPTY_MOUNTS ? picture.slots.filter(isEmptyFittableSlot).map((slot) => emptyMountMarker(slot, pointOf(slot))) : [];
  return [starscapeFor(seedText), hullSprite, ...unders, ...bodies, ...markers];
}

export function instructionImages(instructions: readonly DrawInstruction[]): string[] {
  const images = new Set<string>();
  for (const instruction of instructions) {
    if (instruction.kind !== 'emptyMount') {
      images.add(instruction.image);
    }
  }
  return [...images];
}
