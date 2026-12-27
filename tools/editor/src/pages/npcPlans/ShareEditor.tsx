import { ActionIcon, Checkbox, Group, NumberInput } from '@mantine/core';
import { IconX } from '@tabler/icons-react';
import { confirmAction } from '../../shared/dialogs.tsx';
import { clearRest, makeRest, removePlacement, setShare, shareFromPercents, sharePercents, type PlacementEdit, type SharePercents } from './model/placements.ts';
import { parseShare, type ShareWords } from './model/planChecks.ts';
import { slotName } from './model/planNames.ts';
import type { BuildPlan } from './model/plans.ts';

const SHARE_INPUT_WIDTH = 72;
const PERCENT = 100;

function percentValue(value: number | string): number {
  const number = typeof value === 'number' ? value : Number(value);
  return Number.isFinite(number) && value !== '' ? Math.round(number) : 0;
}

function restMessage(slotName: string, targetPercent: number, formerRestName: string | null): string {
  const losing = `${slotName} takes what the other slots leave and loses its ${targetPercent}% target.`;
  return formerRestName === null ? losing : `${losing}\n${formerRestName} stops taking the rest and gets the ${targetPercent}% target instead.`;
}

interface ShareEditorProps {
  plan: BuildPlan;
  slotIndex: number;
  words: ShareWords;
  onEdit: PlacementEdit;
}

export function ShareEditor({ plan, slotIndex, words, onEdit }: ShareEditorProps) {
  const slot = plan.slots[slotIndex];
  const label = `${plan.id} ${slot.slot}`;
  const name = slotName(slot, slotIndex);
  const formerRestIndex = plan.slots.findIndex((other, otherIndex) => otherIndex !== slotIndex && parseShare(other.share, words)?.rest);
  const formerRestName = formerRestIndex < 0 ? null : slotName(plan.slots[formerRestIndex], formerRestIndex);
  const percents: SharePercents = sharePercents(slot.share, words) ?? { rest: false, target: 0, optional: false };
  const writeShare = (next: SharePercents) => onEdit((draft) => setShare(draft, plan.id, slotIndex, shareFromPercents(next, words)));
  const toggleRest = async (rest: boolean) => {
    if (!rest) {
      onEdit((draft) => clearRest(draft, plan.id, slotIndex, words));
      return;
    }
    const confirmed = await confirmAction({
      title: `Make ${name} the rest slot?`,
      message: restMessage(name, percents.target, formerRestName),
      confirmLabel: 'Make it the rest slot',
    });
    if (confirmed) {
      onEdit((draft) => makeRest(draft, plan.id, slotIndex, words));
    }
  };
  return (
    <Group gap="xs" wrap="nowrap">
      <Checkbox size="xs" label="Rest" aria-label={`${label} rest`} checked={percents.rest} onChange={(event) => void toggleRest(event.currentTarget.checked)} />
      {percents.rest ? null : (
        <>
          <NumberInput
            size="xs"
            w={SHARE_INPUT_WIDTH}
            aria-label={`${label} target share`}
            suffix="%"
            min={0}
            max={PERCENT}
            value={percents.target}
            onChange={(value) => writeShare({ ...percents, target: percentValue(value) })}
          />
          <Checkbox
            size="xs"
            label="Optional"
            aria-label={`${label} optional`}
            checked={percents.optional}
            onChange={(event) => writeShare({ ...percents, optional: event.currentTarget.checked })}
          />
        </>
      )}
      <ActionIcon
        size="sm"
        variant="subtle"
        color="gray"
        aria-label={`Remove ${slot.slot} from ${plan.id}`}
        onClick={() => onEdit((draft) => removePlacement(draft, plan.id, slotIndex))}
      >
        <IconX size={14} />
      </ActionIcon>
    </Group>
  );
}
