import { cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { getLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { repositoryVocabulary } from '../../test/testVocabulary.ts';
import { blankSlot } from './model/testSlots.ts';
import { SlotCard } from './SlotCard.tsx';

const LONG_NOTE = 'Keeps the line while the beam anchors cook shields from range, and falls back to cover them once their flux runs high.';

afterEach(() => {
  cleanup();
});

describe('slot card', () => {
  it('collapses a slot note to one line and shows all of it on hover', async () => {
    renderWithProviders(
      <SlotCard
        planId="diktat_gaze_battery"
        slot={blankSlot({ slot: 'line_holder', share: 'rest', note: LONG_NOTE })}
        slotIndex={3}
        showNote
        npcPlans={repositoryVocabulary().npcPlans}
        problems={[]}
        slotFacts={null}
        facts={null}
        factsStatus="Checking hulls and weapons..."
        settings={{ content: 'vanilla', faction: 'sindrian_diktat', fleetType: 'patrolMedium', quality: 'FACTION', level: null, seed: 1 }}
        onSettings={() => undefined}
      />,
    );

    const note = getLabelled('Slot note');
    expect(note.className).toContain('mantine-Text-root');
    expect(note.getAttribute('data-line-clamp')).toBe('true');
    fireEvent.mouseEnter(note);
    expect(await screen.findAllByText(LONG_NOTE)).toHaveLength(2);
  });
});
