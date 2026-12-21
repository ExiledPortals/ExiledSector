import { describe, expect, it } from 'vitest';
import { graphicsUrl, instructionImages, MARK_EMPTY_MOUNTS, shipDrawInstructions, type DrawInstruction, type SpriteInstruction } from './shipPicture.ts';
import { testPicture, testSlot, testWeapon } from './testPictures.ts';

const BOX_SIZE = 200;
const SHIP_X = 100;
const SHIP_Y = 116;
const HULL_SCALE = 0.8;

function sprites(instructions: DrawInstruction[]): SpriteInstruction[] {
  return instructions.filter((instruction): instruction is SpriteInstruction => instruction.kind === 'sprite');
}

function weaponImages(instructions: DrawInstruction[]): string[] {
  return sprites(instructions)
    .slice(1)
    .map((instruction) => instruction.image);
}

describe('ship draw instructions', () => {
  it('starts with a starscape, then the hull facing up and scaled to fit with its center on the ship point', () => {
    const instructions = shipDrawInstructions(testPicture([]), BOX_SIZE, 'eagle#0');
    expect(instructions[0]).toMatchObject({ kind: 'background' });
    expect(instructionImages(instructions)[0]).toMatch(/^graphics\/backgrounds\/background[1-6]\.jpg$/);
    expect(shipDrawInstructions(testPicture([]), BOX_SIZE, 'eagle#0')[0]).toEqual(instructions[0]);
    expect(instructions[1]).toEqual({
      kind: 'sprite',
      image: 'graphics/ships/test_hull.png',
      x: SHIP_X,
      y: SHIP_Y,
      rotation: 0,
      scale: HULL_SCALE,
      pivotX: 0.5,
      pivotY: 0.6,
      width: 100,
      height: 200,
      additive: false,
    });
  });

  it('puts a turret at its slot, forward up and positive sideways to the left, turned counter-clockwise by the slot angle about its centre', () => {
    const turret = testSlot({ x: 30, y: 10, angle: 90, weapon: testWeapon() });
    const [, , weapon] = shipDrawInstructions(testPicture([turret]), BOX_SIZE, 'ship');
    expect(weapon).toMatchObject({ image: 'graphics/weapons/gun_turret_base.png', pivotX: 0.5, pivotY: 0.5, scale: HULL_SCALE, width: null, height: null });
    const sprite = weapon as SpriteInstruction;
    expect(sprite.x).toBeCloseTo(SHIP_X - 10 * HULL_SCALE);
    expect(sprite.y).toBeCloseTo(SHIP_Y - 30 * HULL_SCALE);
    expect(sprite.rotation).toBeCloseTo(-Math.PI / 2);
  });

  it('draws a hardpoint from its hardpoint sprite pivoting a quarter of its height above the bottom', () => {
    const hardpoint = testSlot({ mount: 'HARDPOINT', weapon: testWeapon() });
    const [, , weapon] = shipDrawInstructions(testPicture([hardpoint]), BOX_SIZE, 'ship');
    expect(weapon).toMatchObject({ image: 'graphics/weapons/gun_hardpoint_base.png', pivotX: 0.5, pivotY: 0.75, rotation: -0 });
  });

  it('orders hardpoints under turrets, small under large, off-centre under centreline and every under sprite before any weapon', () => {
    const named = (name: string, overrides: Parameters<typeof testWeapon>[0] = {}) =>
      testWeapon({ turretSprite: `${name}_turret.png`, hardpointSprite: `${name}_hardpoint.png`, ...overrides });
    const slots = [
      testSlot({ id: 'WS 001', size: 'LARGE', weapon: named('large', { size: 'LARGE', turretUnderSprite: 'large_under.png' }) }),
      testSlot({ id: 'WS 002', y: 40, weapon: named('side') }),
      testSlot({ id: 'WS 003', weapon: named('centre') }),
      testSlot({ id: 'WS 004', mount: 'HARDPOINT', size: 'LARGE', weapon: named('hardpoint', { size: 'LARGE' }) }),
      testSlot({ id: 'WS 005', weapon: named('below', { renderBelowAllWeapons: true }) }),
    ];
    expect(weaponImages(shipDrawInstructions(testPicture(slots), BOX_SIZE, 'ship'))).toEqual([
      'large_under.png',
      'below_turret.png',
      'hardpoint_hardpoint.png',
      'side_turret.png',
      'centre_turret.png',
      'large_turret.png',
    ]);
  });

  it('draws a recoiling barrel over the base, or under it with RENDER_BARREL_BELOW, and never for beams or still guns', () => {
    const barrelled = (overrides: Parameters<typeof testWeapon>[0]) => testWeapon({ turretGunSprite: 'barrel.png', visualRecoil: 8, ...overrides });
    const imagesOf = (overrides: Parameters<typeof testWeapon>[0]) =>
      weaponImages(shipDrawInstructions(testPicture([testSlot({ weapon: barrelled(overrides) })]), BOX_SIZE, 'ship'));
    expect(imagesOf({})).toEqual(['graphics/weapons/gun_turret_base.png', 'barrel.png']);
    expect(imagesOf({ renderHints: ['RENDER_BARREL_BELOW'] })).toEqual(['barrel.png', 'graphics/weapons/gun_turret_base.png']);
    expect(imagesOf({ specClass: 'beam' })).toEqual(['graphics/weapons/gun_turret_base.png']);
    expect(imagesOf({ visualRecoil: 0 })).toEqual(['graphics/weapons/gun_turret_base.png']);
  });

  it('places loaded missiles at the fire offsets ahead and to the left of the mount, pivoting on the missile centre', () => {
    const rack = testWeapon({
      type: 'MISSILE',
      renderHints: ['RENDER_LOADED_MISSILES'],
      turretOffsets: [8, -6, 8, 6],
      turretAngleOffsets: [0, 10],
      loadedMissile: { sprite: 'missile.png', width: 10, height: 22, centerX: 5, centerY: 12 },
    });
    const instructions = sprites(shipDrawInstructions(testPicture([testSlot({ weapon: rack })]), BOX_SIZE, 'ship'));
    const [base, right, left] = instructions.slice(1);
    expect(base.image).toBe('graphics/weapons/gun_turret_base.png');
    expect(right).toMatchObject({ image: 'missile.png', width: 10, height: 22, pivotX: 0.5 });
    expect(right.pivotY).toBeCloseTo(10 / 22);
    expect(right.x).toBeCloseTo(SHIP_X + 6 * HULL_SCALE);
    expect(right.y).toBeCloseTo(SHIP_Y - 8 * HULL_SCALE);
    expect(left.x).toBeCloseTo(SHIP_X - 6 * HULL_SCALE);
    expect(left.rotation).toBeCloseTo((-10 * Math.PI) / 180);
  });

  it('skips hidden, decorative and system slots and marks empty fittable mounts in their type colour', () => {
    const slots = [
      testSlot({ id: 'WS 001', mount: 'HIDDEN', weapon: testWeapon({ turretSprite: 'hidden.png', hardpointSprite: 'hidden.png' }) }),
      testSlot({ id: 'WS 002', type: 'DECORATIVE', weapon: testWeapon({ turretSprite: 'decor.png' }) }),
      testSlot({ id: 'WS 003', type: 'SYSTEM' }),
      testSlot({ id: 'WS 004', type: 'BUILT_IN' }),
      testSlot({ id: 'WS 005', type: 'LAUNCH_BAY', mount: 'HIDDEN' }),
      testSlot({ id: 'WS 006', type: 'ENERGY', size: 'LARGE', mount: 'HARDPOINT', x: 10, angle: 30 }),
    ];
    const instructions = shipDrawInstructions(testPicture(slots), BOX_SIZE, 'ship');
    expect(instructionImages(instructions)).not.toContain('hidden.png');
    expect(instructionImages(instructions)).not.toContain('decor.png');
    const markers = instructions.filter((instruction) => instruction.kind === 'emptyMount');
    expect(markers).toHaveLength(MARK_EMPTY_MOUNTS ? 1 : 0);
    if (MARK_EMPTY_MOUNTS) {
      expect(markers[0]).toMatchObject({ x: SHIP_X, y: SHIP_Y - 10 * HULL_SCALE, hardpoint: true, colour: '#4bb4ff', radius: 12 * HULL_SCALE });
    }
  });

  it('serves game images through the game graphics route', () => {
    expect(graphicsUrl('graphics/ships/eagle/eagle base.png')).toBe('/api/game-graphics/graphics/ships/eagle/eagle%20base.png');
  });
});
