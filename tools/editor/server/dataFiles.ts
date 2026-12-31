import { createHash, randomUUID } from 'node:crypto';
import fs from 'node:fs';
import path from 'node:path';
import { toProjectRelative, type ProjectPaths } from './paths.ts';
import { stringCatalogueFile } from './stringCatalogues.ts';

export interface DataFile {
  content: string;
  hash: string;
}

export interface DataResource {
  filePath: string;
  check: (text: string) => string | null;
}

const BYTE_ORDER_MARK = String.fromCharCode(0xfeff);

export function hashBytes(bytes: Buffer): string {
  return createHash('sha256').update(bytes).digest('hex');
}

export function fileHash(filePath: string): string {
  return fs.existsSync(filePath) ? hashBytes(fs.readFileSync(filePath)) : '';
}

export function readDataFile(filePath: string): DataFile {
  const bytes = fs.readFileSync(filePath);
  let content = bytes.toString('utf8');
  if (content.startsWith(BYTE_ORDER_MARK)) {
    content = content.slice(1);
  }
  return { content, hash: hashBytes(bytes) };
}

function parseJson(text: string): { parsed: unknown } | null {
  try {
    return { parsed: JSON.parse(text) };
  } catch {
    return null;
  }
}

function checkJsonArrayField(text: string, field: string): string | null {
  if (!text.trim()) {
    return 'it is empty';
  }
  const result = parseJson(text);
  if (!result) {
    return 'it did not parse as JSON';
  }
  const parsed = result.parsed;
  if (parsed === null || typeof parsed !== 'object' || Array.isArray(parsed) || !(field in parsed)) {
    return `it has no ${field} array`;
  }
  const values = (parsed as Record<string, unknown>)[field];
  if (values === null || typeof values === 'string' || !Array.isArray(values) || values.length === 0) {
    return `its ${field} array is empty`;
  }
  return null;
}

function checkJsonObject(text: string): string | null {
  if (!text.trim()) {
    return 'it is empty';
  }
  const result = parseJson(text);
  if (!result) {
    return 'it did not parse as JSON';
  }
  const parsed = result.parsed;
  return parsed !== null && typeof parsed === 'object' && !Array.isArray(parsed) ? null : 'it is not a JSON object';
}

function checkStringCatalogue(text: string): string | null {
  const objectRefusal = checkJsonObject(text);
  if (objectRefusal) {
    return objectRefusal;
  }
  if (text.includes('#')) {
    return "it contains '#', which Starsector's JSON loader treats as a comment";
  }
  const values = Object.values(JSON.parse(text) as Record<string, unknown>);
  return values.every((value) => typeof value === 'string') ? null : 'some of its values are not text';
}

interface CsvResource {
  fileName: string;
  leadingColumn: string;
  headerStart: string;
}

function csvResource(fileName: string, leadingColumn: string, headerStart = `${leadingColumn},`): CsvResource {
  return { fileName, leadingColumn, headerStart };
}

const CSV_RESOURCES: ReadonlyMap<string, CsvResource> = new Map([
  ['subroutines', csvResource('subroutines.csv', 'id')],
  ['hull-items', csvResource('hull_items.csv', 'id')],
  ['item-modifiers', csvResource('item_modifiers.csv', 'id')],
  ['hull-item-implicits', csvResource('hull_item_implicits.csv', 'section')],
  ['subroutine-corruption-implicits', csvResource('subroutine_corruption_implicits.csv', 'implicit', 'implicit')],
  ['hull-item-corruption-implicits', csvResource('hull_item_corruption_implicits.csv', 'implicit', 'implicit')],
  ['unlocked-weapon-corruption-implicits', csvResource('unlocked_weapon_corruption_implicits.csv', 'implicit', 'implicit')],
  ['unlocked-lpc-corruption-implicits', csvResource('unlocked_lpc_corruption_implicits.csv', 'implicit', 'implicit')],
  ['unique-weapons', csvResource('unique_weapons.csv', 'id')],
  ['unique-lpcs', csvResource('unique_lpcs.csv', 'id')],
  ['star-charts', csvResource('star_charts.csv', 'id')],
  ['wormhole-anchors', csvResource('wormhole_anchors.csv', 'id')],
  ['doctrine-archives', csvResource('doctrine_archives.csv', 'id')],
  ['phased-planet-traits', csvResource('phased_planet_traits.csv', 'id')],
  ['star-chart-modifiers', csvResource('star_chart_modifiers.csv', 'id')],
  ['star-chart-implicits', csvResource('star_chart_implicits.csv', 'system_type')],
  ['biome-modifiers', csvResource('biome_modifiers.csv', 'modifier')],
  ['prototype-implicits', csvResource('prototype_implicits.csv', 'base')],
  ['engrams', csvResource('engrams.csv', 'id')],
  ['star-chart-prefix-rewards', csvResource('star_chart_prefix_rewards.csv', 'id')],
  ['modifier-id-aliases', csvResource('modifier_id_aliases.csv', 'alias')],
  ['weapon-modifiers', csvResource('weapon_modifiers.csv', 'id')],
  ['lpc-modifiers', csvResource('lpc_modifiers.csv', 'id')],
  ['npc-build-plans', csvResource('npc_build_plans.csv', 'plan')],
  ['npc-slots', csvResource('npc_slots.csv', 'slot')],
  ['npc-ship-builds', csvResource('npc_ship_builds.csv', 'build')],
  ['npc-buildarounds', csvResource('npc_buildarounds.csv', 'buildaround')],
  ['npc-roles', csvResource('npc_roles.csv', 'role')],
  ['npc-jobs', csvResource('npc_jobs.csv', 'job')],
  ['npc-elite-plans', csvResource('npc_elite_plans.csv', 'plan')],
  ['npc-faction-tech', csvResource('npc_faction_tech.csv', 'faction')],
]);

function checkCsvHeader(text: string, resource: CsvResource): string | null {
  return text.startsWith(resource.headerStart) ? null : `it must start with the ${resource.leadingColumn} column`;
}

export function resolveDataResource(paths: ProjectPaths, name: string): DataResource | null {
  const configDir = path.join(paths.projectRoot, 'data', 'config', 'exiledSector');
  const skillTreeDir = path.join(paths.projectRoot, 'data', 'skilltrees');
  switch (name) {
    case 'types':
      return { filePath: path.join(skillTreeDir, 'skill_types.json'), check: (text) => checkJsonArrayField(text, 'skillTypes') };
    case 'tree':
      return { filePath: path.join(skillTreeDir, 'ship_skill_tree.json'), check: (text) => checkJsonArrayField(text, 'nodes') };
    case 'atlas-types':
      return { filePath: path.join(skillTreeDir, 'atlas_tree_types.json'), check: (text) => checkJsonArrayField(text, 'skillTypes') };
    case 'atlas-tree':
      return { filePath: path.join(skillTreeDir, 'atlas_tree.json'), check: (text) => checkJsonArrayField(text, 'nodes') };
    case 'node-radii':
      return { filePath: path.join(configDir, 'node_radii.json'), check: checkJsonObject };
    default:
      break;
  }
  const csv = CSV_RESOURCES.get(name);
  if (csv) {
    return { filePath: path.join(configDir, csv.fileName), check: (text) => checkCsvHeader(text, csv) };
  }
  const stringCatalogue = stringCatalogueFile(name);
  if (stringCatalogue) {
    return { filePath: path.join(paths.projectRoot, ...stringCatalogue.split('/')), check: checkStringCatalogue };
  }
  return null;
}

export interface FileWrite {
  filePath: string;
  content: string;
}

interface ReplacedFile {
  targetPath: string;
  originalBytes: Buffer | null;
}

function restoreReplacedFiles(replaced: ReplacedFile[]): string[] {
  const unrestored: string[] = [];
  for (const file of [...replaced].reverse()) {
    try {
      if (file.originalBytes === null) {
        fs.rmSync(file.targetPath, { force: true });
      } else {
        fs.writeFileSync(file.targetPath, file.originalBytes);
      }
    } catch {
      unrestored.push(file.targetPath);
    }
  }
  return unrestored;
}

export function writeTextFilesAtomic(writes: FileWrite[]): void {
  const staged: { tempPath: string; targetPath: string }[] = [];
  const replaced: ReplacedFile[] = [];
  try {
    for (const write of writes) {
      const targetPath = path.resolve(write.filePath);
      const tempPath = path.join(path.dirname(targetPath), `.${path.basename(targetPath)}.${randomUUID().replace(/-/g, '')}.tmp`);
      staged.push({ tempPath, targetPath });
      fs.writeFileSync(tempPath, write.content, { encoding: 'utf8' });
    }
    for (const file of staged) {
      const originalBytes = fs.existsSync(file.targetPath) ? fs.readFileSync(file.targetPath) : null;
      fs.renameSync(file.tempPath, file.targetPath);
      replaced.push({ targetPath: file.targetPath, originalBytes });
    }
  } catch (error) {
    const unrestored = restoreReplacedFiles(replaced);
    if (unrestored.length > 0) {
      throw new Error(`${String(error)}; these files could not be put back: ${unrestored.join(', ')}`, { cause: error });
    }
    throw error;
  } finally {
    for (const file of staged) {
      if (fs.existsSync(file.tempPath)) {
        fs.rmSync(file.tempPath, { force: true });
      }
    }
  }
}

export type SaveOutcome =
  | { status: 200; body: { ok: true; message: string; hashes: Record<string, string> } }
  | { status: 400; body: { ok: false; message: string } }
  | { status: 409; body: { ok: false; conflict: true; changed: string[]; message: string } };

export function saveDataFiles(paths: ProjectPaths, files: Record<string, { content?: unknown; baseHash?: unknown }>): SaveOutcome {
  const names = Object.keys(files ?? {});
  if (names.length === 0) {
    return { status: 400, body: { ok: false, message: 'Nothing was written - the request named no files.' } };
  }
  const problems: string[] = [];
  const changed: string[] = [];
  const writes: (FileWrite & { name: string })[] = [];
  for (const name of names) {
    const resource = resolveDataResource(paths, name);
    if (!resource) {
      problems.push(`unknown data file ${name}`);
      continue;
    }
    const label = toProjectRelative(paths, resource.filePath);
    const entry = files[name];
    const content = typeof entry?.content === 'string' ? entry.content : '';
    const refusal = resource.check(content);
    if (refusal) {
      problems.push(`${label} was refused because ${refusal}`);
      continue;
    }
    if (typeof entry?.baseHash !== 'string' || entry.baseHash !== fileHash(resource.filePath)) {
      changed.push(label);
      continue;
    }
    writes.push({ name, filePath: resource.filePath, content });
  }
  if (problems.length > 0) {
    return { status: 400, body: { ok: false, message: `Nothing was written - ${problems.join('; ')}.` } };
  }
  if (changed.length > 0) {
    const verb = changed.length === 1 ? 'it' : 'them';
    return {
      status: 409,
      body: {
        ok: false,
        conflict: true,
        changed,
        message: `Nothing was written - ${changed.join(', ')} changed on disk since the editor loaded ${verb}.`,
      },
    };
  }
  writeTextFilesAtomic(writes);
  const hashes: Record<string, string> = {};
  for (const write of writes) {
    hashes[write.name] = fileHash(write.filePath);
  }
  return { status: 200, body: { ok: true, message: 'Saved.', hashes } };
}
