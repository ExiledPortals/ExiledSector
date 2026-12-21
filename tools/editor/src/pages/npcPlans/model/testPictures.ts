import type { PictureSlot, PictureWeapon, ShipPicture } from './shipPicture.ts';

export function testWeapon(overrides: Partial<PictureWeapon> = {}): PictureWeapon {
  return {
    id: 'lightmg',
    specClass: 'projectile',
    type: 'BALLISTIC',
    size: 'SMALL',
    visualRecoil: 0,
    renderHints: [],
    renderBelowAllWeapons: false,
    renderAboveAllWeapons: false,
    turretSprite: 'graphics/weapons/gun_turret_base.png',
    turretUnderSprite: null,
    turretGunSprite: null,
    hardpointSprite: 'graphics/weapons/gun_hardpoint_base.png',
    hardpointUnderSprite: null,
    hardpointGunSprite: null,
    turretOffsets: [],
    turretAngleOffsets: [],
    hardpointOffsets: [],
    hardpointAngleOffsets: [],
    loadedMissile: null,
    ...overrides,
  };
}

export function testSlot(overrides: Partial<PictureSlot> = {}): PictureSlot {
  return {
    id: 'WS 001',
    x: 0,
    y: 0,
    angle: 0,
    arc: 90,
    type: 'BALLISTIC',
    size: 'SMALL',
    mount: 'TURRET',
    renderOrderMod: 0,
    weapon: null,
    ...overrides,
  };
}

export function testPicture(slots: PictureSlot[], overrides: Partial<ShipPicture> = {}): ShipPicture {
  return {
    hull: { sprite: 'graphics/ships/test_hull.png', width: 100, height: 200, centerX: 50, centerY: 80 },
    slots,
    wings: [],
    ...overrides,
  };
}
