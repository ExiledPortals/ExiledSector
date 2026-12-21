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
