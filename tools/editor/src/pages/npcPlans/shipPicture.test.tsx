import { cleanup, fireEvent, screen, within } from '@testing-library/react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { getLabelled, queryLabelled } from '../../test/labelledQueries.ts';
import { renderWithProviders } from '../../test/renderWithProviders.tsx';
import type { SampleShip } from './model/sampleFleets.ts';
import { testPicture, testSlot, testWeapon } from './model/testPictures.ts';
import { ShipCard } from './ShipCard.tsx';
import { ShipPicture } from './ShipPicture.tsx';

const requestedSources: string[] = [];

class RecordingImage {
  onload: (() => void) | null = null;
  onerror: (() => void) | null = null;

  set src(source: string) {
    requestedSources.push(source);
  }
}

const PICTURE = testPicture(
  [
    testSlot({ id: 'WS 001', mount: 'HARDPOINT', weapon: testWeapon({ hardpointSprite: 'graphics/weapons/mauler_hardpoint.png' }) }),
    testSlot({ id: 'WS 002', weapon: testWeapon({ turretSprite: 'graphics/weapons/flak_turret.png' }) }),
  ],
  {
    hull: { sprite: 'graphics/ships/eagle/eagle_base.png', width: 168, height: 218, centerX: 84, centerY: 86 },
    wings: [
      { id: 'broadsword_wing', sprite: 'graphics/ships/broadsword.png', width: 40, height: 40 },
      { id: 'broadsword_wing', sprite: 'graphics/ships/broadsword.png', width: 40, height: 40 },
    ],
  },
);

beforeEach(() => {
  requestedSources.length = 0;
  vi.stubGlobal('Image', RecordingImage);
});

afterEach(() => {
  cleanup();
  vi.unstubAllGlobals();
});

describe('ship picture', () => {
  it('requests the starscape, hull and weapon images through the game graphics route and shows a placeholder while they load', () => {
    renderWithProviders(<ShipPicture picture={PICTURE} content="vanilla" shipName="eagle#0" hullName="Eagle" wingNames={{ broadsword_wing: 'Broadsword' }} />);

    expect(requestedSources).toEqual(
      expect.arrayContaining([
        '/api/game-graphics/graphics/ships/eagle/eagle_base.png',
        '/api/game-graphics/graphics/weapons/mauler_hardpoint.png',
        '/api/game-graphics/graphics/weapons/flak_turret.png',
      ]),
    );
    expect(requestedSources.some((source) => /^\/api\/game-graphics\/graphics\/backgrounds\/background[1-6]\.jpg$/.test(source))).toBe(true);
    expect(getLabelled('Loading Picture of eagle#0')).toBeTruthy();
    expect(screen.getByAltText('Broadsword').getAttribute('src')).toBe('/api/game-graphics/graphics/ships/broadsword.png');
    expect(screen.getByText('×2')).toBeTruthy();
  });

  it('asks for the modded content images of a ship built from the enabled mods, so modded sprites resolve', () => {
    const modded = testPicture([testSlot({ weapon: testWeapon({ turretSprite: 'graphics/tahlan/weapons/lance_turret.png' }) })], {
      hull: { sprite: 'graphics/tahlan/ships/nelson.png', width: 100, height: 120, centerX: 50, centerY: 60 },
      wings: [{ id: 'tahlan_wing', sprite: 'graphics/tahlan/ships/fighter.png', width: 20, height: 20 }],
    });
    renderWithProviders(<ShipPicture picture={modded} content="modded" shipName="nelson#0" hullName="Nelson" wingNames={{ tahlan_wing: 'Wing' }} />);

    expect(requestedSources).toEqual(
      expect.arrayContaining([
        '/api/game-graphics/graphics/tahlan/ships/nelson.png?content=modded',
        '/api/game-graphics/graphics/tahlan/weapons/lance_turret.png?content=modded',
      ]),
    );
    expect(screen.getByAltText('Wing').getAttribute('src')).toBe('/api/game-graphics/graphics/tahlan/ships/fighter.png?content=modded');
  });

  it('asks for each image once however many ships show it', () => {
    const shared = testPicture([testSlot({ weapon: testWeapon({ turretSprite: 'graphics/weapons/shared_turret.png' }) })]);
    renderWithProviders(
      <>
        <ShipPicture picture={shared} content="vanilla" shipName="eagle#1" hullName="Eagle" wingNames={{}} />
        <ShipPicture picture={shared} content="vanilla" shipName="eagle#2" hullName="Eagle" wingNames={{}} />
      </>,
    );
    expect(requestedSources.filter((source) => source.endsWith('shared_turret.png'))).toHaveLength(1);
  });

  it('shows the picture on a sample ship card when the fleet builder sends one', () => {
    const ship: SampleShip = {
      name: 'eagle#4',
      hullId: 'eagle',
      hullName: 'Eagle',
      hullSize: 'CRUISER',
      dp: 22,
      officerLevel: 0,
      personality: null,
      role: null,
      job: null,
      build: null,
      buildaround: null,
      safetyOverrides: false,
      convertedHangar: false,
      weapons: [],
      wings: [{ id: 'broadsword_wing', name: 'Broadsword' }],
      nodes: [],
      officerSkills: [],
      mainGroup: null,
      dedication: null,
      withComplement: null,
      statAmplification: null,
      tagAmplification: null,
      statSpill: null,
      tagSpill: null,
      rangeCoherence: null,
      officerFit: null,
      slot: 'line_holder',
      slotScore: 1,
      matchesSlot: true,
    };
    renderWithProviders(<ShipCard ship={ship} seed={1} content="vanilla" wantedMain={null} slotNames={new Map()} />);
    expect(queryLabelled('Picture of eagle#4')).toBeNull();
    cleanup();

    renderWithProviders(<ShipCard ship={{ ...ship, picture: PICTURE }} seed={1} content="vanilla" wantedMain={null} slotNames={new Map()} />);
    expect(within(getLabelled('Ship eagle#4')).getByAltText('Broadsword')).toBeTruthy();
    expect(getLabelled('Picture of eagle#4')).toBeTruthy();
  });

  it('opens a larger view of the picture on click', () => {
    renderWithProviders(<ShipPicture picture={PICTURE} content="vanilla" shipName="eagle#3" hullName="Eagle" wingNames={{}} />);
    fireEvent.click(getLabelled('Enlarge picture of eagle#3'));
    expect(getLabelled('Enlarged picture of eagle#3')).toBeTruthy();
  });
});
