import type { Buildaround, PlanSlot, ShipBuild } from './plans.ts';

const BLANK_SLOT: PlanSlot = {
  slot: 'test',
  share: '',
  defined: true,
  builds: '',
  treeFocus: '',
  officerSkills: '',
  buildaround: '',
  prefersSpeed: '',
  note: '',
};

const BLANK_SHIP_BUILD: ShipBuild = {
  cells: [],
  id: 'test_build',
  hulls: '',
  main: 'ballistic',
  complement: '',
  range: 'mid',
  role: '',
  job: '',
  pressure: '',
  spike: '',
  finisher: '',
  treeFocus: '',
  officerSkills: '',
  note: '',
};

const BLANK_BUILDAROUND: Buildaround = {
  cells: [],
  id: 'test_buildaround',
  nodes: '',
  wings: '',
  personality: '',
  weapons: '',
  lean: '',
  treeFocus: '',
  officerSkills: '',
  affinity: '',
  hulls: '',
  root: '',
  wingRole: '',
  dMods: '',
  preferredHullMods: '',
  criticalStrikeChance: '',
  auraCount: '',
  auraShips: '',
  auras: '',
  note: '',
};

export function blankSlot(fields: Partial<PlanSlot>): PlanSlot {
  return { ...BLANK_SLOT, ...fields };
}

export function blankShipBuild(fields: Partial<ShipBuild>): ShipBuild {
  return { ...BLANK_SHIP_BUILD, ...fields };
}

export function blankBuildaround(fields: Partial<Buildaround>): Buildaround {
  return { ...BLANK_BUILDAROUND, ...fields };
}
