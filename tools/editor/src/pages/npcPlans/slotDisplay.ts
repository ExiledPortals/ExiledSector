import { parseShare, percent } from './model/planChecks.ts';

const GROUP_COLOURS: Record<string, string> = {
  ballistic: 'yellow',
  non_beam_energy: 'blue',
  beam: 'cyan',
  missile: 'red',
  strikecraft: 'green',
};
const UNKNOWN_GROUP_COLOUR = 'gray';

export function groupColour(group: string): string {
  return GROUP_COLOURS[group] ?? UNKNOWN_GROUP_COLOUR;
}

export function shareText(shareText: string, restShare: string): string {
  const share = parseShare(shareText, restShare);
  if (!share) {
    return shareText === '' ? 'no share' : shareText;
  }
  if (share.rest) {
    return 'rest';
  }
  return share.min === share.max ? percent(share.min) : `${percent(share.min)}-${percent(share.max)}`;
}
