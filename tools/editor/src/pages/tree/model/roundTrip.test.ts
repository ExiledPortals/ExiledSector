import { describe, expect, it } from 'vitest';
import { lineEndingOf, withLineEnding } from '../../../shared/lineEndings.ts';
import { readRepositoryFile } from '../../../test/testServer.ts';
import { parseTreeDocument, serializeTreeFiles, serializeType } from './serialization.ts';
import { SHIP_TREE_FILES } from './treeFiles.ts';

function readProjectFile(relativePath: string): string {
  return readRepositoryFile(relativePath, { stripByteOrderMark: true });
}

describe('tree files round-trip', () => {
  it('serialises skill_types.json and ship_skill_tree.json back to the same bytes', () => {
    const typesText = readProjectFile('data/skilltrees/skill_types.json');
    const treeText = readProjectFile('data/skilltrees/ship_skill_tree.json');
    const document = parseTreeDocument(SHIP_TREE_FILES, typesText, treeText);
    const texts = serializeTreeFiles(SHIP_TREE_FILES, document, { types: lineEndingOf(typesText), tree: lineEndingOf(treeText) });
    expect(texts.types).toBe(typesText);
    expect(texts.tree).toBe(treeText);
  });

  it('round-trips the tree file with and without decorations', () => {
    const typesText = readProjectFile('data/skilltrees/skill_types.json');
    const treeText = readProjectFile('data/skilltrees/ship_skill_tree.json');
    const lineEnding = lineEndingOf(treeText);
    const treeJson = JSON.parse(treeText) as Record<string, unknown>;
    const withoutDecorations = Object.fromEntries(Object.entries(treeJson).filter(([key]) => key !== 'decorations'));
    for (const json of [treeJson, withoutDecorations]) {
      const text = withLineEnding(JSON.stringify(json, null, '\t'), lineEnding);
      const texts = serializeTreeFiles(SHIP_TREE_FILES, parseTreeDocument(SHIP_TREE_FILES, typesText, text), { types: lineEndingOf(typesText), tree: lineEnding });
      expect(texts.tree).toBe(text);
    }
  });
});

describe('integrated effects serialisation', () => {
  it('writes the integrated block after the hull-size effects, keeping an empty one', () => {
    const base = { id: 'a', name: 'A', icon: '', tags: ['armor'], hullSizeEffects: [{ effect: 'ARMOR_FLAT', frigate: 1, destroyer: 2, cruiser: 3, capitalShip: 4 }] };
    const integrated = serializeType({ ...base, integrated: { effects: [{ effect: 'HULL_PERCENT', magnitude: 10 }], hullSizeEffects: [] } });
    expect(Object.keys(integrated)).toEqual(['id', 'name', 'icon', 'hullSizeEffects', 'integrated', 'tags']);
    expect(integrated.integrated).toEqual({ effects: [{ effect: 'HULL_PERCENT', magnitude: 10 }] });
    expect(serializeType({ ...base, integrated: {} }).integrated).toEqual({});
    expect(serializeType(base)).not.toHaveProperty('integrated');
  });

  it('writes the integrated effect text after the integrated effects and leaves an empty list out', () => {
    const base = { id: 'a', name: 'A', icon: '', tags: ['armor'], effectText: ['Smells of the sea.'] };
    const integrated = serializeType({ ...base, integrated: { effects: [{ effect: 'HULL_PERCENT', magnitude: 10 }], effectText: ["The crabs eat what the crew won't."] } });
    expect(integrated.integrated).toEqual({ effects: [{ effect: 'HULL_PERCENT', magnitude: 10 }], effectText: ["The crabs eat what the crew won't."] });
    expect(Object.keys(integrated.integrated as Record<string, unknown>)).toEqual(['effects', 'effectText']);
    expect(integrated.effectText).toEqual(['Smells of the sea.']);
    expect(serializeType({ ...base, integrated: { effectText: [] } }).integrated).toEqual({});
  });
});

describe('module share serialisation', () => {
  it('writes moduleShare last and leaves it out when the type has none', () => {
    const base = { id: 'a', name: 'A', icon: '', tags: ['armor'] };
    expect(Object.keys(serializeType({ ...base, moduleShare: 'all' }))).toEqual(['id', 'name', 'icon', 'tags', 'moduleShare']);
    expect(serializeType({ ...base, moduleShare: 'none' }).moduleShare).toBe('none');
    expect(serializeType(base)).not.toHaveProperty('moduleShare');
  });
});

describe('text serialisation', () => {
  it('writes the effect text after the flavour and leaves an empty list out', () => {
    const base = { id: 'a', name: 'A', icon: '', flavour: 'Old steel.', tags: ['armor'] };
    expect(Object.keys(serializeType({ ...base, effectText: ['Holds one subroutine.'] }))).toEqual(['id', 'name', 'icon', 'flavour', 'effectText', 'tags']);
    expect(serializeType({ ...base, effectText: [] })).not.toHaveProperty('effectText');
  });

  it('writes the automated flavour after the flavour and leaves an empty one out', () => {
    const base = { id: 'a', name: 'A', icon: '', flavour: 'Old steel.', tags: ['armor'] };
    const automated = serializeType({ ...base, flavourAutomated: 'The core logs old steel.', effectText: ['Holds one subroutine.'] });
    expect(Object.keys(automated)).toEqual(['id', 'name', 'icon', 'flavour', 'flavourAutomated', 'effectText', 'tags']);
    expect(automated.flavourAutomated).toBe('The core logs old steel.');
    expect(serializeType({ ...base, flavourAutomated: '' })).not.toHaveProperty('flavourAutomated');
  });
});

describe('decoration serialisation', () => {
  const typesText = JSON.stringify({ skillTypes: [{ id: 'small', name: 'Small', icon: '' }] });
  const nodes = [{ id: 'a', type: 'small', connectedTo: [], x: 0, y: 0 }];

  function serializedDecorations(decorations: Record<string, unknown>[]): Record<string, unknown>[] {
    const document = parseTreeDocument(SHIP_TREE_FILES, typesText, JSON.stringify({ nodes, decorations }));
    const tree = JSON.parse(serializeTreeFiles(SHIP_TREE_FILES, document, { types: '\n', tree: '\n' }).tree) as Record<string, unknown>;
    return (tree.decorations ?? []) as Record<string, unknown>[];
  }

  it('writes every kind into one decorations list grouped by kind, kind first and keys in loader order', () => {
    const out = serializedDecorations([
      { kind: 'threatUnit', tags: ['threat'], rotation: 90, length: 700, unitType: 'hive', y: 2, x: 1, id: 'threat_unit_1' },
      { kind: 'serpent', id: 'worm', x: 0, y: 0, orbitRadius: 1663, orbitSeconds: 190, clockwise: false, startAngle: 180, wobble: 0.15, wobbleWaves: 7, wobblePhase: 74.5, tags: ['abyss'] },
      { kind: 'ringBelt', id: 'belt', x: 0, y: 0, innerRadius: 2900, outerRadius: 3250, ringArtPath: 'graphics/exiledSector/scenery/rings/ring_band_dust.png', rotationSpeed: 0.6 },
      { kind: 'shroudedMaw', tags: ['shrouded'], rotation: 15, length: 620, y: 6, x: 5, id: 'shrouded_maw' },
      { kind: 'hypershunt', tags: ['omega'], size: 300, startAngle: 40, clockwise: true, orbitSeconds: 550, orbitRadius: 1100, y: 8, x: 7, id: 'shunt' },
      { kind: 'star', id: 'star_1', x: 0, y: 0, radius: 400, starType: 'star_yellow' },
    ]);
    expect(out.map((decoration) => decoration.kind)).toEqual(['star', 'ringBelt', 'threatUnit', 'serpent', 'shroudedMaw', 'hypershunt']);
    expect(Object.keys(out[5])).toEqual(['kind', 'id', 'x', 'y', 'orbitRadius', 'orbitSeconds', 'clockwise', 'startAngle', 'size', 'tags']);
    expect(Object.keys(out[4])).toEqual(['kind', 'id', 'x', 'y', 'length', 'rotation', 'tags']);
    expect(Object.keys(out[2])).toEqual(['kind', 'id', 'x', 'y', 'unitType', 'length', 'rotation', 'tags']);
    expect(Object.keys(out[1])).toEqual(['kind', 'id', 'x', 'y', 'innerRadius', 'outerRadius', 'ringArtPath', 'rotationSpeed']);
    expect(Object.keys(out[3])).toEqual(['kind', 'id', 'x', 'y', 'orbitRadius', 'orbitSeconds', 'clockwise', 'startAngle', 'wobble', 'wobbleWaves', 'wobblePhase', 'tags']);
  });

  it('leaves out zero rotations, empty tags, plain serpent orbits and the list itself when there is nothing in it', () => {
    const out = serializedDecorations([
      { kind: 'threatUnit', id: 'threat_unit_2', x: 3, y: 4, unitType: 'fabricator', length: 600, rotation: 0, tags: [] },
      { kind: 'serpent', id: 'plain', x: 0, y: 0, orbitRadius: 500, orbitSeconds: 100, clockwise: true, startAngle: 0, wobble: 0 },
      { kind: 'hypershunt', id: 'still', x: 0, y: 0, orbitRadius: 1100, orbitSeconds: 550, clockwise: false, startAngle: 0, size: 300 },
    ]);
    expect(out[0]).toEqual({ kind: 'threatUnit', id: 'threat_unit_2', x: 3, y: 4, unitType: 'fabricator', length: 600 });
    expect(out[1]).toEqual({ kind: 'serpent', id: 'plain', x: 0, y: 0, orbitRadius: 500, orbitSeconds: 100, clockwise: true });
    expect(out[2]).toEqual({ kind: 'hypershunt', id: 'still', x: 0, y: 0, orbitRadius: 1100, orbitSeconds: 550, size: 300 });
    const empty = JSON.parse(serializeTreeFiles(SHIP_TREE_FILES, parseTreeDocument(SHIP_TREE_FILES, typesText, JSON.stringify({ nodes })), { types: '\n', tree: '\n' }).tree) as Record<string, unknown>;
    expect(empty).not.toHaveProperty('decorations');
  });

  it('writes behindStars and a parallax only on images that need them', () => {
    const out = serializedDecorations([
      { kind: 'image', id: 'haze', x: 0, y: 0, width: 6400, height: 6400, imagePath: 'a.png', behindStars: true, parallax: 0.8, tags: ['tania'] },
      { kind: 'image', id: 'cloud', x: 1, y: 1, width: 100, height: 100, imagePath: 'b.png', parallax: 1 },
    ]);
    expect(Object.keys(out[0])).toEqual(['kind', 'id', 'x', 'y', 'width', 'height', 'imagePath', 'behindStars', 'parallax', 'tags']);
    expect(out[1]).toEqual({ kind: 'image', id: 'cloud', x: 1, y: 1, width: 100, height: 100, imagePath: 'b.png' });
  });

  it('keeps a star overlay after the colour and leaves it out of stars without one', () => {
    const out = serializedDecorations([
      { kind: 'star', id: 'crest_star', x: 0, y: 0, radius: 400, starType: 'star_orange', color: '#f08a3c', overlayPath: 'graphics/fx/crest.png', overlaySize: 0.95, overlayAlpha: 0.45, overlayColor: '#ffffff', tags: ['tania'] },
      { kind: 'star', id: 'plain_star', x: 1, y: 1, radius: 200, starType: 'star_yellow' },
    ]);
    expect(Object.keys(out[0])).toEqual(['kind', 'id', 'x', 'y', 'radius', 'starType', 'color', 'overlayPath', 'overlaySize', 'overlayAlpha', 'overlayColor', 'tags']);
    expect(out[1]).toEqual({ kind: 'star', id: 'plain_star', x: 1, y: 1, radius: 200, starType: 'star_yellow' });
  });

  it('writes noAurora only on stars that hide their aurora', () => {
    const out = serializedDecorations([
      { kind: 'star', id: 'abyss_star', x: 0, y: 0, radius: 400, starType: 'star_yellow', color: '#ff0032', noAurora: true, tags: ['abyss'] },
      { kind: 'star', id: 'plain_star', x: 1, y: 1, radius: 200, starType: 'star_yellow', noAurora: false },
    ]);
    expect(Object.keys(out[0])).toEqual(['kind', 'id', 'x', 'y', 'radius', 'starType', 'color', 'noAurora', 'tags']);
    expect(out[1]).toEqual({ kind: 'star', id: 'plain_star', x: 1, y: 1, radius: 200, starType: 'star_yellow' });
  });

  it('refuses to load an unknown kind or a retired per-kind list rather than dropping them on save', () => {
    expect(() => parseTreeDocument(SHIP_TREE_FILES, typesText, JSON.stringify({ nodes, decorations: [{ kind: 'comet', id: 'c', x: 0, y: 0 }] }))).toThrow(/unknown kind "comet"/);
    expect(() => parseTreeDocument(SHIP_TREE_FILES, typesText, JSON.stringify({ nodes, stars: [{ id: 's', x: 0, y: 0, radius: 100 }] }))).toThrow(/still has stars/);
  });

  it('refuses a field the decoration kind does not know rather than dropping it on save', () => {
    const load = (decorations: Record<string, unknown>[]) => parseTreeDocument(SHIP_TREE_FILES, typesText, JSON.stringify({ nodes, decorations }));
    expect(() => load([{ kind: 'star', id: 'star_1', x: 0, y: 0, radius: 400, starType: 'star_yellow', corona: 2 }])).toThrow(
      'ship_skill_tree.json has unknown field "corona" in star decoration "star_1"; the editor would drop it on save',
    );
    expect(() => load([{ kind: 'hypershunt', id: 'shunt', x: 0, y: 0, orbitRadius: 1100, orbitSeconds: 550, size: 300, wobble: 0.1, spin: 1 }])).toThrow(
      /unknown fields "wobble", "spin" in coronal hypershunt decoration "shunt"/,
    );
    expect(() => load([{ kind: 'serpent', id: 'worm', x: 0, y: 0, orbitRadius: 10, orbitSeconds: 20, clockwise: true, startAngle: 5, wobble: 0.1, tags: ['abyss'] }])).not.toThrow();
  });
});

describe('field schema', () => {
  const type = { id: 'small', name: 'Small', icon: '' };
  const node = { id: 'a', type: 'small', connectedTo: [], x: 0, y: 0 };

  function load(types: Record<string, unknown>[], tree: Record<string, unknown>): void {
    parseTreeDocument(SHIP_TREE_FILES, JSON.stringify({ skillTypes: types }), JSON.stringify(tree));
  }

  it('loads a tree that only uses known fields', () => {
    expect(() => load([type], { nodes: [node], orbitAnchors: [{ id: 'anchor', x: 0, y: 0, radius: 10, shape: 'square', rotation: 5 }] })).not.toThrow();
  });

  it('refuses a field the serialisers do not know rather than dropping it on save', () => {
    expect(() => load([{ ...type, cooldown: 3 }], { nodes: [node] })).toThrow('skill_types.json has unknown field "cooldown" in skill type "small"; the editor would drop it on save');
    expect(() => load([{ ...type, integrated: { effects: [], stacks: 2 } }], { nodes: [node] })).toThrow(/unknown field "stacks" in the integrated block of skill type "small"/);
    expect(() => load([type], { nodes: [{ ...node, glow: true, pulse: 1 }] })).toThrow(/ship_skill_tree.json has unknown fields "glow", "pulse" in node "a"; the editor would drop them/);
    expect(() => load([type], { nodes: [node], orbitAnchors: [{ id: 'anchor', x: 0, y: 0, radius: 10, spin: 1 }] })).toThrow(/unknown field "spin" in orbit anchor "anchor"/);
    expect(() => load([type], { nodes: [node], connectorCurves: [{ a: 'a', b: 'b', controlX: 0, controlY: 0, bend: 1 }] })).toThrow(/unknown field "bend" in the connector curve between "a" and "b"/);
    expect(() => load([type], { nodes: [node], comets: [] })).toThrow(/unknown field "comets" in the top level/);
    expect(() => parseTreeDocument(SHIP_TREE_FILES, JSON.stringify({ skillTypes: [type], version: 2 }), JSON.stringify({ nodes: [node] }))).toThrow(/skill_types.json has unknown field "version" in the top level/);
  });

  it('refuses a field the serialisers do not know inside a skill type nested record', () => {
    const effect = { effect: 'ARMOR_FLAT', magnitude: 1 };
    const hullSizeEffect = { effect: 'ARMOR_FLAT', frigate: 1, destroyer: 2, cruiser: 3, capitalShip: 4 };
    expect(() => load([{ ...type, effects: [effect, { ...effect, stacks: 2 }] }], { nodes: [node] })).toThrow(
      'skill_types.json has unknown field "stacks" in effect entry 2 of skill type "small"; the editor would drop it on save',
    );
    expect(() => load([{ ...type, hullSizeEffects: [{ ...hullSizeEffect, station: 5 }] }], { nodes: [node] })).toThrow(
      /unknown field "station" in hull-size effect entry 1 of skill type "small"/,
    );
    expect(() => load([{ ...type, integrated: { effects: [effect], hullSizeEffects: [hullSizeEffect, { ...hullSizeEffect, station: 5 }] } }], { nodes: [node] })).toThrow(
      /unknown field "station" in hull-size effect entry 2 of the integrated block of skill type "small"/,
    );
    expect(() => load([{ ...type, integrated: { effects: [{ ...effect, scale: 1 }] } }], { nodes: [node] })).toThrow(
      /unknown field "scale" in effect entry 1 of the integrated block of skill type "small"/,
    );
    expect(() => load([{ ...type, itemCost: { itemId: 'alpha_core', quantity: 1, refund: true } }], { nodes: [node] })).toThrow(
      /unknown field "refund" in the item cost of skill type "small"/,
    );
  });

  it('writes every field it reads, so a schema entry cannot be read but never saved', () => {
    const fullType = {
      ...type,
      tier: 'NOTABLE',
      effects: [{ effect: 'ARMOR_FLAT', magnitude: 1 }],
      hullSizeEffects: [{ effect: 'ARMOR_FLAT', frigate: 1, destroyer: 2, cruiser: 3, capitalShip: 4 }],
      integrated: { effects: [{ effect: 'HULL_PERCENT', magnitude: 1 }], hullSizeEffects: [{ effect: 'HULL_PERCENT', frigate: 1, destroyer: 2, cruiser: 3, capitalShip: 4 }], effectText: ['b'] },
      vanillaHullMod: 'heavyarmor',
      itemCost: { itemId: 'alpha_core', quantity: 1 },
      temporaryAfterDeploymentSeconds: 30,
      requiredHullSizes: ['FRIGATE'],
      unlockConditions: [{ type: 'threatFought' }],
      exclusiveHullMods: ['a'],
      phantomHullMods: ['b'],
      exclusiveSkillTypes: ['c'],
      options: ['d'],
      flavour: 'e',
      flavourAutomated: 'f',
      effectText: ['g'],
      todo: 'h',
      tags: ['armor'],
      moduleShare: 'all',
    };
    const fullNode = { ...node, orbitAnchorId: 'anchor', orbitAngle: 0, ringBeltPath: 'p', ringBeltColor: '#fff', ringBeltWidth: 1.2, wormholeColor: '#000', pairedWith: 'b', tags: ['x'] };
    const fullAnchor = { id: 'anchor', x: 0, y: 0, radius: 10, shape: 'rectangle', aspectRatio: 1.8, rotation: 5 };
    const treeText = JSON.stringify({ nodes: [fullNode, { ...node, id: 'b', connectedTo: [] }], orbitAnchors: [fullAnchor] }, null, '\t');
    const typesText = JSON.stringify({ skillTypes: [fullType] }, null, '\t');
    const texts = serializeTreeFiles(SHIP_TREE_FILES, parseTreeDocument(SHIP_TREE_FILES, typesText, treeText), { types: '\n', tree: '\n' });
    expect(texts.types).toBe(typesText);
    expect(texts.tree).toBe(treeText);
  });
});
