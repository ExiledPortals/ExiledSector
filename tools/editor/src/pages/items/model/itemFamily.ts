import type { ThemeTagScope, Vocabulary } from '../../../api/vocabulary.ts';

export type ItemFamily = 'ship' | 'chart';

export const MODIFIER_FILE_NAMES: Record<ItemFamily, string> = { ship: 'item_modifiers.csv', chart: 'star_chart_modifiers.csv' };

export interface SeparateEffects {
  names: string[];
  kindLabel: string;
}

export function unlockedItemType(itemTypes: readonly string[], vocabulary: Vocabulary): string | undefined {
  return itemTypes.find((itemType) => vocabulary.unlockedItemEffectNames.has(itemType));
}

export function separateEffects(family: ItemFamily, vocabulary: Vocabulary, itemTypes: readonly string[]): SeparateEffects | null {
  if (family === 'chart') {
    return { names: vocabulary.chartEffectNames, kindLabel: 'star chart effect' };
  }
  const unlockedType = unlockedItemType(itemTypes, vocabulary);
  const unlockedNames = unlockedType === undefined ? undefined : vocabulary.unlockedItemEffectNames.get(unlockedType);
  return unlockedNames ? { names: unlockedNames, kindLabel: `${unlockedType} effect` } : null;
}

export function familyEffectNames(family: ItemFamily, vocabulary: Vocabulary, itemTypes: readonly string[]): string[] {
  return separateEffects(family, vocabulary, itemTypes)?.names ?? vocabulary.effectNames;
}

export function familyTagScope(family: ItemFamily): ThemeTagScope {
  return family === 'chart' ? 'star_chart' : 'ship';
}

export function effectIssue(family: ItemFamily, vocabulary: Vocabulary, itemTypes: readonly string[], effectName: string): string | null {
  const separate = separateEffects(family, vocabulary, itemTypes);
  const known = separate ? separate.names.includes(effectName) : vocabulary.effectInfo.has(effectName);
  return known ? null : `unknown ${separate?.kindLabel ?? 'effect'} ${effectName || '(none)'}`;
}
