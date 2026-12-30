import { useMemo } from 'react';
import { plainText, useLineDescriptions } from '../items/describedLines.ts';
import { HULL_ITEM_TYPE } from '../items/model/definitions.ts';
import type { ModifierLine } from '../items/model/modifiers.ts';
import { auraName, knownAuraIds, type AuraOption } from './model/auras.ts';
import type { PlanCheckContext } from './model/planChecks.ts';

export function useAuraOptions(context: PlanCheckContext, hullItemLines: ReadonlyMap<string, ModifierLine[]>): AuraOption[] {
  const auras = useMemo(
    () => knownAuraIds(context.elitePlans.values(), context.buildarounds.values()).map((id) => ({ id, lines: hullItemLines.get(id) ?? [] })),
    [context, hullItemLines],
  );
  const descriptions = useLineDescriptions(auras.flatMap((aura) => aura.lines.map((line) => ({ line, itemType: HULL_ITEM_TYPE }))));
  return auras.map(({ id, lines }) => ({
    id,
    name: auraName(id),
    tooltipLines: lines.map((line) => plainText(descriptions.markupOf(line, HULL_ITEM_TYPE))),
  }));
}
