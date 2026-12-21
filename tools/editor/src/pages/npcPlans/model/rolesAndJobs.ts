import { csvCell, parseCsvTable } from '../../../shared/csv.ts';
import { humanise, joinWords, tagNoun } from './planNames.ts';
import { parseWeights } from './plans.ts';

const ROLE_COLUMN = 'role';
const JOB_COLUMN = 'job';
const NOTE_COLUMN = 'note';
const FOCUS_COLUMN = 'focus';
const LISTED_FOCUS_TAGS = 4;
const NUMBER = /^[0-9]*\.?[0-9]+$/;

export interface BuildChoice {
  id: string;
  description: string;
}

function rowNote(rowIndex: number, note: string): string {
  return rowIndex === 0 || note === '' ? '' : ` ${note}`;
}

export function parseRoles(text: string): BuildChoice[] {
  const table = parseCsvTable(text);
  return table.rows
    .map((cells, rowIndex) => {
      const focusTags = parseWeights(csvCell(table, cells, FOCUS_COLUMN))
        .map((entry) => ({ tag: entry.id, weight: entry.weight === '' ? 1 : Number(entry.weight) }))
        .filter((entry) => entry.weight > 0)
        .sort((first, second) => second.weight - first.weight)
        .slice(0, LISTED_FOCUS_TAGS)
        .map((entry) => tagNoun(entry.tag));
      const job = csvCell(table, cells, JOB_COLUMN).trim();
      const leans = focusTags.length > 0 ? `Tree leans to ${joinWords(focusTags)}.` : '';
      const usualJob = job === '' ? '' : ` Usual job: ${humanise(job).toLowerCase()}.`;
      return { id: csvCell(table, cells, ROLE_COLUMN).trim(), description: `${leans}${usualJob}${rowNote(rowIndex, csvCell(table, cells, NOTE_COLUMN).trim())}`.trim() };
    })
    .filter((role) => role.id !== '');
}

export function parseJobs(text: string): BuildChoice[] {
  const table = parseCsvTable(text);
  const axes = table.header.filter((column) => column !== JOB_COLUMN && column !== NOTE_COLUMN);
  return table.rows
    .map((cells, rowIndex) => {
      const wanted = axes
        .map((axis) => ({ axis, want: csvCell(table, cells, axis).trim() }))
        .filter((entry) => NUMBER.test(entry.want))
        .sort((first, second) => Number(second.want) - Number(first.want))
        .map((entry) => `${humanise(entry.axis).toLowerCase()} ${entry.want}`);
      const wants = wanted.length > 0 ? `Weapons should give ${joinWords(wanted)}.` : '';
      return { id: csvCell(table, cells, JOB_COLUMN).trim(), description: `${wants}${rowNote(rowIndex, csvCell(table, cells, NOTE_COLUMN).trim())}`.trim() };
    })
    .filter((job) => job.id !== '');
}
