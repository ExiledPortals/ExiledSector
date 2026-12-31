import { SERVER_HINT } from '../../api/client.ts';

export type SampleContent = 'vanilla' | 'modded';
export const DEFAULT_CONTENT: SampleContent = 'modded';
const NO_CONTENT_REASON = 'no weapons, hulls, hull mods or factions';

export interface ModdedFaction {
  id: string;
  name: string;
}

export interface ModdedContent {
  mods: { id: string; name: string }[];
  addedDependencies: string[];
  missing: string[];
  skipped: { id: string; reason: string }[];
  factions: ModdedFaction[];
}

export type SampleAnswer<TResult> = { result: TResult } | { note: string; pending: boolean };

export async function describeRequest<TResult>(body: unknown, isResult: (answer: Record<string, unknown>) => boolean): Promise<SampleAnswer<TResult>> {
  try {
    const response = await fetch('/api/describe', {
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'X-Skill-Tree-Editor': '1' },
      body: JSON.stringify(body),
    });
    const answer = (await response.json()) as Record<string, unknown> & { pending?: boolean; message?: string; error?: string };
    if (isResult(answer)) {
      return { result: answer as unknown as TResult };
    }
    return { note: answer.message || answer.error || 'Preparing the fleet builder...', pending: Boolean(answer.pending) };
  } catch {
    return { note: `Building fleets needs the editor server - ${SERVER_HINT}.`, pending: false };
  }
}

export function fetchModdedContent(): Promise<SampleAnswer<ModdedContent>> {
  return describeRequest({ sampleContent: { content: 'modded' } }, (answer) => 'factions' in answer);
}

export function moddedSummary(modded: ModdedContent): string[] {
  const libraries = modded.skipped.filter((skip) => skip.reason === NO_CONTENT_REASON).length;
  const otherSkips = modded.skipped.filter((skip) => skip.reason !== NO_CONTENT_REASON);
  return [
    `${modded.mods.length} mods with ships, weapons or factions loaded from the Starsector install${modded.addedDependencies.length > 0 ? `, ${modded.addedDependencies.length} of them as dependencies` : ''}.`,
    libraries > 0 ? `${libraries} enabled mods add none, so they are left out.` : '',
    ...otherSkips.map((skip) => `Left out ${skip.id}: ${skip.reason}.`),
    modded.missing.length > 0 ? `Enabled but not found: ${modded.missing.join(', ')}.` : '',
  ].filter((line) => line !== '');
}
