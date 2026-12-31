import { Badge, Group, Image, Stack, Text, Tooltip } from '@mantine/core';
import { IconAnchor, IconLock } from '@tabler/icons-react';
import type { ReactNode } from 'react';
import type { NpcPlanVocabulary } from '../../api/vocabulary.ts';
import { splitList } from '../../shared/csv.ts';
import { fileUrl } from '../../shared/imagePaths.ts';
import {
  buildaroundName,
  buildaroundNodeConditions,
  buildaroundNodeEntries,
  buildaroundNodeName,
  buildaroundNodeTypeIds,
  buildaroundOfficerSkillIds,
  buildaroundWeaponRules,
  buildaroundWingEntries,
  parseBuildaroundWing,
  parseBuildaroundNode,
  weaponRuleText,
} from './model/buildarounds.ts';
import { BuildaroundGrants, type BuildaroundEdits } from './BuildaroundGrants.tsx';
import type { BuildPlanFacts } from './model/facts.ts';
import { capitalise, humanise, joinWords, tagNoun } from './model/planNames.ts';
import type { Buildaround } from './model/plans.ts';
import type { SlotBuildaroundFacts, SlotBuildaroundNode } from './model/sampleFleets.ts';
import { byWeight } from './model/slotText.ts';

const ICON_SIZE = 20;
const NOTE_WIDTH = 300;
const PERCENT = 100;

function ChipLine({ label, chips }: { label: string; chips: readonly string[] }) {
  if (chips.length === 0) {
    return null;
  }
  return (
    <Group gap={4} aria-label={label}>
      <Text size="xs" c="dimmed">
        {label}:
      </Text>
      {chips.map((chip) => (
        <Badge key={chip} size="sm" variant="light" color="gray" tt="none" fw={500}>
          {chip}
        </Badge>
      ))}
    </Group>
  );
}

function AnchorBadge({ node }: { node: SlotBuildaroundNode }) {
  if (node.volume === null) {
    return null;
  }
  const volumeName = humanise(node.volume);
  const note = node.anchor ? `Sits in the ${volumeName} volume, which opens with the ${humanise(node.anchor)}.` : `Sits in the ${volumeName} volume.`;
  return (
    <Tooltip label={note} multiline maw={NOTE_WIDTH}>
      <Badge size="sm" variant="outline" color="violet" tt="none" leftSection={<IconAnchor size={12} />} aria-label={`${node.id} anchor`}>
        {volumeName}
      </Badge>
    </Tooltip>
  );
}

function GateBadge({ node }: { node: SlotBuildaroundNode }) {
  if (node.gate === null) {
    return null;
  }
  return (
    <Tooltip label={`Waits for the ${humanise(node.gate)} gate.`}>
      <Badge size="sm" variant="filled" color="orange" tt="none" leftSection={<IconLock size={12} />} aria-label={`${node.id} gate`}>
        {humanise(node.gate)}
      </Badge>
    </Tooltip>
  );
}

interface NodeRowProps {
  entry: string;
  hullSizes: readonly string[];
  skillTypeNames: ReadonlyMap<string, string>;
  skillTypeIcons: ReadonlyMap<string, string>;
  helperNode: SlotBuildaroundNode | null;
}

function NodeRow({ entry, hullSizes, skillTypeNames, skillTypeIcons, helperNode }: NodeRowProps) {
  const node = parseBuildaroundNode(entry, hullSizes);
  if (!node) {
    return (
      <Text size="xs" c="orange">
        {entry}
      </Text>
    );
  }
  const icon = skillTypeIcons.get(node.typeId);
  return (
    <Stack gap={0} aria-label={`Required node ${node.typeId}`}>
      <Group gap={4} wrap="nowrap">
        {icon ? <Image src={fileUrl(icon)} w={ICON_SIZE} h={ICON_SIZE} radius="xl" alt="" /> : null}
        <Text size="xs" fw={600} title={buildaroundNodeTypeIds(node).join(' | ')}>
          {buildaroundNodeName(skillTypeNames, node)}
        </Text>
        {buildaroundNodeConditions(node).map((condition) => (
          <Badge key={condition} size="xs" variant="light" color={condition === 'integrated' ? 'grape' : 'gray'} tt="none">
            {condition}
          </Badge>
        ))}
        {helperNode ? <AnchorBadge node={helperNode} /> : null}
        {helperNode ? <GateBadge node={helperNode} /> : null}
      </Group>
      {helperNode?.problem ? (
        <Text size="xs" c="red" pl={ICON_SIZE + 4}>
          {helperNode.problem}
        </Text>
      ) : null}
    </Stack>
  );
}

function LockBadge({ slotId, helperFacts }: { slotId: string; helperFacts: SlotBuildaroundFacts | null }): ReactNode {
  if (!helperFacts) {
    return null;
  }
  const gates = [...new Set(helperFacts.nodes.flatMap((node) => (node.gate === null ? [] : [humanise(node.gate)])))];
  if (gates.length > 0) {
    return (
      <Tooltip label={`Waits for the ${joinWords(gates)} gate${gates.length > 1 ? 's' : ''}.`} multiline maw={NOTE_WIDTH}>
        <Badge size="sm" color="orange" tt="none" leftSection={<IconLock size={12} />} aria-label={`${slotId} buildaround locked`}>
          locked
        </Badge>
      </Tooltip>
    );
  }
  return helperFacts.usable ? null : (
    <Tooltip label={helperFacts.unusableReason ?? ''} multiline maw={NOTE_WIDTH}>
      <Badge size="sm" color="red" tt="none" aria-label={`${slotId} buildaround unusable`}>
        unusable
      </Badge>
    </Tooltip>
  );
}

interface SlotBuildaroundProps {
  slotId: string;
  buildaroundId: string;
  weightShare: number | null;
  otherSlotIds: readonly string[];
  buildaround: Buildaround | null;
  npcPlans: NpcPlanVocabulary;
  skillTypeNames: ReadonlyMap<string, string>;
  skillTypeIcons: ReadonlyMap<string, string>;
  facts: BuildPlanFacts | null;
  helperFacts: SlotBuildaroundFacts | null;
  edits: BuildaroundEdits;
}

function wingText(entry: string, facts: BuildPlanFacts | null): string {
  const wing = parseBuildaroundWing(entry);
  if (!wing) {
    return entry;
  }
  const name = facts?.wings[wing.wingId]?.name ?? humanise(wing.wingId);
  return wing.everyBay ? `${name} in every bay` : name;
}

export function SlotBuildaround(props: SlotBuildaroundProps) {
  const { slotId, buildaroundId, weightShare, otherSlotIds, buildaround, npcPlans, skillTypeNames, skillTypeIcons, facts, helperFacts, edits } = props;
  const { hullSizes } = npcPlans;
  const helperNodes = new Map((helperFacts?.nodes ?? []).map((node) => [node.id, node]));
  return (
    <Stack gap={4} aria-label={`${slotId} buildaround`} p={6} style={{ border: '1px solid var(--mantine-color-default-border)', borderRadius: 'var(--mantine-radius-sm)' }}>
      <Group gap={6}>
        <Text size="xs" c="dimmed">
          Buildaround:
        </Text>
        <Text size="xs" fw={700} title={buildaroundId}>
          {buildaroundName(buildaroundId)}
        </Text>
        {weightShare === null ? null : (
          <Text size="xs" c="dimmed" aria-label={`${slotId} ${buildaroundId} weight`}>
            {`${Math.round(weightShare * PERCENT)}% of rolls`}
          </Text>
        )}
        <LockBadge slotId={slotId} helperFacts={helperFacts} />
      </Group>
      {otherSlotIds.length === 0 ? null : (
        <Text size="xs" aria-label={`${slotId} ${buildaroundId} other slots`}>
          Also in {otherSlotIds.map(humanise).join(', ')}
        </Text>
      )}
      {buildaround ? (
        <>
          {buildaroundNodeEntries(buildaround).map((entry) => {
            const typeId = parseBuildaroundNode(entry, hullSizes)?.typeId ?? entry;
            return (
              <NodeRow key={entry} entry={entry} hullSizes={hullSizes} skillTypeNames={skillTypeNames} skillTypeIcons={skillTypeIcons} helperNode={helperNodes.get(typeId) ?? null} />
            );
          })}
          <ChipLine label="Weapon rules" chips={buildaroundWeaponRules(buildaround).map(weaponRuleText)} />
          <ChipLine label="Weapon lean" chips={byWeight(buildaround.lean).map(tagNoun)} />
          <ChipLine label="Wings" chips={buildaroundWingEntries(buildaround).map((entry) => wingText(entry, facts))} />
          <ChipLine label="Personality" chips={buildaround.personality === '' ? [] : [capitalise(buildaround.personality)]} />
          <ChipLine label="Tree focus" chips={byWeight(buildaround.treeFocus).map(tagNoun)} />
          <ChipLine label="Officer skills" chips={buildaroundOfficerSkillIds(buildaround).map(humanise)} />
          <ChipLine label="Affinity" chips={buildaround.affinity === '' ? [] : [humanise(buildaround.affinity)]} />
          <ChipLine label="Hulls" chips={splitList(buildaround.hulls).map(capitalise)} />
          <ChipLine label="Root" chips={buildaround.root === '' ? [] : [humanise(buildaround.root)]} />
          <ChipLine label="Wing role" chips={buildaround.wingRole === '' ? [] : [capitalise(buildaround.wingRole)]} />
          <ChipLine label="D-mods" chips={buildaround.dMods === '' ? [] : [buildaround.dMods]} />
          <ChipLine label="Preferred hull mods" chips={splitList(buildaround.preferredHullMods).map(humanise)} />
          <BuildaroundGrants slotId={slotId} buildaround={buildaround} maxAuras={npcPlans.maxAuras} edits={edits} />
        </>
      ) : null}
    </Stack>
  );
}
