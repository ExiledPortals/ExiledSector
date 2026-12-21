import type { PlanSlot } from './plans.ts';

const BLANK_SLOT: PlanSlot = {
  cells: [],
  slot: 'test',
  hulls: '',
  share: '',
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
  safetyOverrides: '',
  convertedHangar: '',
  note: '',
};

export function blankSlot(fields: Partial<PlanSlot>): PlanSlot {
  return { ...BLANK_SLOT, ...fields };
}
