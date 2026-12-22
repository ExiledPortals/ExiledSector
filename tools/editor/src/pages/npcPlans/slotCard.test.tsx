import { cleanup, fireEvent, screen } from '@testing-library/react';
import { afterEach, describe, expect, it } from 'vitest';
import { getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import { repositoryVocabulary } from '../../test/testVocabulary.ts';
import type { BuildPlanFacts } from './model/facts.ts';
import type { Buildaround, PlanSlot, ShipBuild } from './model/plans.ts';
import { blankBuildaround, blankShipBuild, blankSlot } from './model/testSlots.ts';
import { SlotCard } from './SlotCard.tsx';

const LONG_NOTE = 'Keeps the line while the beam anchors cook shields from range, and falls back to cover them once their flux runs high.';
const SETTINGS = { content: 'vanilla', faction: 'sindrian_diktat', fleetType: 'patrolMedium', level: null, seed: 1 } as const;
const BEAM_ARTILLERY = blankShipBuild({
  id: 'beam_artillery',
  hulls: 'cruiser; capital',
  main: 'beam',
  complement: 'missile',
  range: 'long',
  role: 'artillery',
  job: 'anchor',
  pressure: 'beam',
  spike: 'missile',
  finisher: 'missile',
});
const BALLISTIC_LINE = blankShipBuild({ id: 'ballistic_line', main: 'ballistic', role: 'bastion', job: 'line', pressure: 'ballistic', spike: 'ballistic', finisher: 'ballistic' });
const LIONS_GAZE_BATTERY = blankBuildaround({ id: 'lions_gaze_battery', nodes: 'lions_gaze; additional_beam_splits', weapons: 'beam>=0.5; missile<=0.15' });
const PD_ESCORT_CARRIER = blankBuildaround({
  id: 'pd_escort_carrier',
  nodes: 'defensive_targeting_array; escort_package ( If  Eligible ); rift_harmonics (integrated); heavy_armor (destroyer, Cruiser)',
  wings: 'xyphos_wing',
  personality: 'reckless',
  weapons: 'point_defense>=0.3; non_beam + (kinetic|energy_damage)>=0.6',
  lean: 'burst:1; disable:4',
  treeFocus: 'ballistic:2; damage:1',
});
const SKILL_TYPE_NAMES = new Map([
  ['lions_gaze', "Lion's Gaze"],
  ['defensive_targeting_array', 'Defensive Targeting Array'],
  ['escort_package', 'Escort Package'],
  ['rift_harmonics', 'Rift Harmonics'],
  ['heavy_armor', 'Heavy Armour'],
]);

afterEach(() => {
  cleanup();
});

interface CardOptions {
  slot: PlanSlot;
  builds?: ShipBuild[];
  buildaround?: Buildaround | null;
  facts?: BuildPlanFacts | null;
}

function renderCard({ slot, builds = [], buildaround = null, facts = null }: CardOptions) {
  renderWithProviders(
    <SlotCard
      planId="diktat_gaze_battery"
      slot={slot}
      slotIndex={0}
      showNote
      npcPlans={repositoryVocabulary().npcPlans}
      problems={[]}
      builds={builds}
      buildaround={buildaround}
      skillTypeNames={SKILL_TYPE_NAMES}
      facts={facts}
      factsStatus="Checking hulls and weapons..."
      settings={SETTINGS}
      onSettings={() => undefined}
    />,
  );
}

describe('slot card', () => {
  it('collapses a slot note to one line and shows all of it on hover', async () => {
    renderCard({ slot: blankSlot({ slot: 'line_holder', share: 'rest', note: LONG_NOTE }) });

    const note = getLabelled('Slot note');
    expect(note.className).toContain('mantine-Text-root');
    expect(note.getAttribute('data-line-clamp')).toBe('true');
    fireEvent.mouseEnter(note);
    expect(await screen.findAllByText(LONG_NOTE)).toHaveLength(2);
  });

  it('shows each Ship Build of the slot with its hulls, weapons, range, role and job, and what the slot adds', () => {
    renderCard({
      slot: blankSlot({ slot: 'beam_anchor', share: '0.3-0.5', builds: 'beam_artillery; ballistic_line', treeFocus: 'missile:1.5', officerSkills: 'missile_specialization:2' }),
      builds: [BEAM_ARTILLERY, BALLISTIC_LINE],
    });

    expect(getLabelled('beam_anchor Ship Build beam_artillery').textContent).toContain(
      'Ship Build: beam_artillery, cruisers and capitals, long range, beams with missiles',
    );
    expect(getLabelled('beam_anchor beam_artillery summary').textContent).toBe(
      'Damage: Beams for pressure; missiles for spike and armour cracking.Tree: Artillery role, anchor job',
    );
    expect(getLabelled('beam_anchor Ship Build ballistic_line').textContent).toContain('Ship Build: ballistic_line, any hull, mid range, ballistics');
    expect(getLabelled('beam_anchor ballistic_line summary').textContent).toContain('Tree: Bastion role, line job');
    expect(getLabelled('beam_anchor slot additions').textContent).toBe('Slot adds tree focus: MissilesSlot adds officer skills: Missile Specialization');
    expect(queryLabelled('beam_anchor buildaround')).toBeNull();
  });

  it("shows the slot's buildaround with its required nodes by name and its weapon rules in words", () => {
    renderCard({
      slot: blankSlot({ slot: 'beam_anchor', share: '0.3-0.5', builds: 'beam_artillery', buildaround: 'lions_gaze_battery' }),
      builds: [BEAM_ARTILLERY],
      buildaround: LIONS_GAZE_BATTERY,
    });

    expect(getLabelled('beam_anchor buildaround').textContent).toBe(
      "Buildaround: Lions gaze batteryRequired nodes: Lion's Gaze, additional_beam_splitsWeapon rules: beam at least 50%; missile at most 15%",
    );
  });

  it('shows node conditions, wings, personality, combined weapon rules, weapon lean and tree focus of a buildaround', () => {
    renderCard({
      slot: blankSlot({ slot: 'carrier', share: 'rest', builds: 'ballistic_line', buildaround: 'pd_escort_carrier' }),
      builds: [BALLISTIC_LINE],
      buildaround: PD_ESCORT_CARRIER,
    });

    expect(getLabelled('carrier buildaround').textContent).toBe(
      [
        'Buildaround: PD escort carrier',
        'Required nodes: Defensive Targeting Array, Escort Package (if eligible), Rift Harmonics (integrated), Heavy Armour (destroyer, cruiser)',
        'Wings: Xyphos wing',
        'Personality: Reckless',
        'Weapon rules: point defense at least 30%; non-beam + (kinetic or energy damage) at least 60%',
        'Weapon lean: Disable and burst',
        'Tree focus: Ballistics and damage',
      ].join(''),
    );
  });


  it('lists the hulls each Ship Build fits with its main group share once the facts arrive', () => {
    const facts: BuildPlanFacts = {
      factions: ['sindrian_diktat'],
      hulls: {
        paragon: {
          name: 'Paragon',
          size: 'CAPITAL_SHIP',
          bays: 0,
          shield: 'FRONT',
          phase: false,
          slots: [],
          builtInWeapons: [],
          builtInWings: [],
          groupShares: { beam: 0.9, ballistic: 0.4 },
        },
      },
      weapons: {},
      wings: {},
      factionNames: {},
      skillNames: {},
      plans: {
        diktat_gaze_battery: {
          knownHulls: ['paragon'],
          builds: {
            beam_artillery: { hulls: ['paragon'], groups: { beam: [], missile: [] } },
            ballistic_line: { hulls: [], groups: { ballistic: [] } },
          },
        },
      },
    };
    renderCard({ slot: blankSlot({ slot: 'beam_anchor', builds: 'beam_artillery; ballistic_line' }), builds: [BEAM_ARTILLERY, BALLISTIC_LINE], facts });

    expect(getLabelled('beam_anchor beam_artillery fitting hulls').textContent).toBe('Paragon · capital · 90% beams');
    expect(getLabelled('beam_anchor ballistic_line fitting hulls').textContent).toBe('No hull fits');
    expect(getLabelled('beam_anchor beam_artillery known gear').textContent).toBe('Beam: none knownMissile: none known');
  });
});
