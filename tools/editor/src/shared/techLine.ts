export const TECH_MIN = 0;
export const TECH_MAX = 100;

export const TECH_LEVELS = [
  { id: 'low_tech', label: 'Low tech', position: TECH_MIN },
  { id: 'midline', label: 'Midline', position: (TECH_MIN + TECH_MAX) / 2 },
  { id: 'high_tech', label: 'High tech', position: TECH_MAX },
] as const;

export function parseTechPosition(text: string): number | null {
  const position = Number(text);
  return text.trim() === '' || !Number.isFinite(position) || position < TECH_MIN || position > TECH_MAX ? null : position;
}

export function techCell(position: number | null): string {
  return position === null ? '' : String(Math.round(clampTech(position)));
}

export function clampTech(position: number): number {
  return Math.max(TECH_MIN, Math.min(TECH_MAX, position));
}

export function formatTech(position: number): string {
  return String(Math.round(position));
}

export function withinReach(planPosition: number, factionPosition: number, reach: number): boolean {
  return Math.abs(planPosition - factionPosition) <= reach;
}
