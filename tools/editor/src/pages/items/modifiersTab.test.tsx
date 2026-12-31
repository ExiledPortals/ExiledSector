import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import {
  ENGRAMS_FILE,
  HULL_ITEMS_FILE,
  IMPLICITS_FILE,
  LOAD_TIMEOUT,
  MODIFIERS_FILE,
  SUBROUTINES_FILE,
  describeHelper,
  openItems,
  panel,
  readProjectFile,
  readProjectFiles,
  save,
  setUpItemsProject,
  tab,
} from '../../test/itemsPageHarness.ts';
import { commitInput, findLabelled, getLabelled, queryLabelled } from '../../test/labelledQueries.ts';

setUpItemsProject();

describe('hull item modifiers', () => {
  it('finds a modifier by its in-game text, saves an edited value to item_modifiers.csv and shows it on the item straight away', async () => {
    const hullItemsBefore = readProjectFile(HULL_ITEMS_FILE);
    const modifiersBefore = readProjectFile(MODIFIERS_FILE);
    const modifiers = await openItems('Modifiers');

    fireEvent.change(await findLabelled('Search modifiers', modifiers), { target: { value: 'crew loss percent' } });
    fireEvent.click(await findLabelled('Select CREW_LOSS_PERCENT', modifiers));
    fireEvent.change(await findLabelled('CREW_LOSS_PERCENT max', modifiers), { target: { value: '-9' } });
    await waitFor(() => expect(within(modifiers).getAllByText('-15 to -9').length).toBeGreaterThan(0), LOAD_TIMEOUT);

    fireEvent.click(tab('Item types'));
    const itemTypes = panel('Item types');
    fireEvent.click(await within(itemTypes).findByText('Crew Cybernetics', undefined, LOAD_TIMEOUT));
    expect((await within(itemTypes).findAllByText('-15 to -9', undefined, LOAD_TIMEOUT)).length).toBeGreaterThan(0);

    await save('Saved item_modifiers.csv');
    expect(readProjectFile(MODIFIERS_FILE)).toBe(
      modifiersBefore.replace('CREW_LOSS_PERCENT,prefix,hull_item,CREW_LOSS_PERCENT:-15:-10,Subdermal', 'CREW_LOSS_PERCENT,prefix,hull_item,CREW_LOSS_PERCENT:-15:-9,Subdermal'),
    );
    expect(readProjectFile(HULL_ITEMS_FILE)).toBe(hullItemsBefore);
  }, 90000);

  it('splits the catalogue into implicit, prefix and suffix columns and narrows it to what a section can roll', async () => {
    const modifiers = await openItems('Modifiers');
    const column = (label: string) => getLabelled(`${label} modifiers`, modifiers);
    await findLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', modifiers);
    expect(getLabelled('Select TOP_SPEED_PERCENT_IMPLICIT', column('Implicit'))).toBeTruthy();
    expect(getLabelled('Select TOP_SPEED_PERCENT_ENGINE_ROOM', column('Prefix'))).toBeTruthy();
    expect(getLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', column('Suffix'))).toBeTruthy();
    expect(queryLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', column('Prefix'))).toBeNull();
    const group = (name: string) => getLabelled(name, modifiers);
    expect(getLabelled('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT', group('Prefix biome drops'))).toBeTruthy();
    expect(queryLabelled('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT', group('Prefix base pools'))).toBeNull();
    expect(getLabelled('Select SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT', group('Implicit prototype implicits'))).toBeTruthy();
    expect(getLabelled('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT', group('Implicit corruption'))).toBeTruthy();

    const sourceChip = (label: string) => getLabelled(label, group('Source filter'));
    fireEvent.click(sourceChip('Biome drops'));
    await waitFor(() => expect(queryLabelled('Select TOP_SPEED_PERCENT_ENGINE_ROOM', modifiers)).toBeNull());
    expect(getLabelled('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT', group('Prefix biome drops'))).toBeTruthy();
    expect(queryLabelled('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT', modifiers)).toBeNull();
    fireEvent.click(sourceChip('Corruption'));
    expect(await findLabelled('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT', modifiers)).toBeTruthy();
    fireEvent.click(sourceChip('Biome drops'));
    fireEvent.click(sourceChip('Corruption'));
    expect(await findLabelled('Select TOP_SPEED_PERCENT_ENGINE_ROOM', modifiers)).toBeTruthy();

    fireEvent.click(await findLabelled('Section filter', modifiers));
    fireEvent.click(await screen.findByRole('option', { name: /^engine_room/ }));
    await waitFor(() => expect(queryLabelled('Select PEAK_CR_DURATION_PERCENT_BRIDGE', modifiers)).toBeNull());
    expect(queryLabelled('Select CR_RECOVERY_RATE_PERCENT_IMPLICIT', modifiers)).toBeNull();
    expect(getLabelled('Select TOP_SPEED_PERCENT_IMPLICIT', group('Implicit base pools'))).toBeTruthy();
    expect(getLabelled('Select TOP_SPEED_PERCENT_ENGINE_ROOM', group('Prefix base pools'))).toBeTruthy();
    expect(getLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', group('Suffix base pools'))).toBeTruthy();
    expect(getLabelled('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT', group('Implicit corruption'))).toBeTruthy();
    expect(getLabelled('Select RAM_PROW_COLLISION_DAMAGE_MULT_PROTOTYPE_IMPLICIT', group('Implicit prototype implicits'))).toBeTruthy();
    expect(queryLabelled('Select SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT', modifiers)).toBeNull();
    const biomeDrop = getLabelled('Select MOVE_SLOW_BURN_LEVEL_FLAT_ABYSSAL_RIFT', group('Suffix biome drops'));
    expect(queryLabelled('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT', modifiers)).toBeNull();

    fireEvent.click(biomeDrop);
    expect(await within(modifiers).findByText(/Biome drops: abyssal_rift engine_room drops/)).toBeTruthy();
  }, 90000);

  it('edits the tags of a modifier and saves them in a new tags column', async () => {
    const modifiersBefore = readProjectFile(MODIFIERS_FILE);
    const modifiers = await openItems('Modifiers');
    fireEvent.change(await findLabelled('Search modifiers', modifiers), { target: { value: 'CREW_LOSS_PERCENT' } });
    fireEvent.click(await findLabelled('Select CREW_LOSS_PERCENT', modifiers));

    const tagsInput = await findLabelled('Tags', modifiers);
    for (const tag of ['crew', 'on_hit']) {
      fireEvent.change(tagsInput, { target: { value: tag } });
      fireEvent.keyDown(tagsInput, { key: 'Enter' });
    }
    await save('Saved item_modifiers.csv');

    const savedRows = readProjectFile(MODIFIERS_FILE).split(/\r?\n/);
    expect(savedRows[0].split(',').at(-1)).toBe('tags');
    expect(savedRows).toContain('CREW_LOSS_PERCENT,prefix,hull_item,CREW_LOSS_PERCENT:-15:-10,Subdermal,crew;on_hit');
    expect(savedRows.length).toBe(modifiersBefore.split(/\r?\n/).length);
  }, 90000);

  it('renames a modifier and its references and saves every changed file', async () => {
    const before = readProjectFiles(MODIFIERS_FILE, HULL_ITEMS_FILE, IMPLICITS_FILE, SUBROUTINES_FILE);
    const modifiers = await openItems('Modifiers');
    fireEvent.change(await findLabelled('Search modifiers', modifiers), { target: { value: 'FUEL_USE_MULT_ENGINE_ROOM' } });
    fireEvent.click(await findLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', modifiers));

    const idInput = await findLabelled('Id (saved games store it)', modifiers);
    commitInput(idInput, 'FUEL_USE_MULT_DRIVE');
    fireEvent.click(await screen.findByRole('button', { name: 'Rename' }));
    await waitFor(() => expect(idInput).toHaveProperty('value', 'FUEL_USE_MULT_DRIVE'));
    await save('Saved hull_items.csv and item_modifiers.csv');

    expect(readProjectFile(MODIFIERS_FILE)).toBe(before[MODIFIERS_FILE].replace('FUEL_USE_MULT_ENGINE_ROOM,suffix', 'FUEL_USE_MULT_DRIVE,suffix'));
    expect(readProjectFile(HULL_ITEMS_FILE)).toBe(before[HULL_ITEMS_FILE].replace('@FUEL_USE_MULT_ENGINE_ROOM', '@FUEL_USE_MULT_DRIVE'));
    expect(readProjectFile(IMPLICITS_FILE)).toBe(before[IMPLICITS_FILE]);
    expect(readProjectFile(SUBROUTINES_FILE)).toBe(before[SUBROUTINES_FILE]);
  }, 90000);

  it('names engrams.csv in the rename of an engram modifier and renames it there', async () => {
    const engramId = /^[^,]+,([^,]+),([^,]+)/.exec(readProjectFile(ENGRAMS_FILE).split(/\r?\n/)[1])?.[2] ?? '';
    const before = readProjectFiles(MODIFIERS_FILE, ENGRAMS_FILE);
    const modifiers = await openItems('Modifiers');
    fireEvent.change(await findLabelled('Search modifiers', modifiers), { target: { value: engramId } });
    fireEvent.click(await findLabelled(`Select ${engramId}`, modifiers));
    expect(within(modifiers).queryByText('unused')).toBeNull();

    commitInput(await findLabelled('Id (saved games store it)', modifiers), `${engramId}_RENAMED`);
    const rename = await screen.findByRole('button', { name: 'Rename' });
    expect(screen.getByRole('dialog').textContent).toContain('Its references in engrams.csv are renamed and saved with it.');
    fireEvent.click(rename);
    await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull(), LOAD_TIMEOUT);
    await save(/^Saved .*engrams\.csv/);

    expect(readProjectFile(ENGRAMS_FILE)).toBe(before[ENGRAMS_FILE].replace(engramId, `${engramId}_RENAMED`));
    expect(readProjectFile(MODIFIERS_FILE)).toBe(before[MODIFIERS_FILE].replace(`${engramId},`, `${engramId}_RENAMED,`));
  }, 90000);

  it('takes a min-max range per weapon size and shows it as in-game text', async () => {
    const weaponModifierId = /^(UNLOCKED_WEAPON_\w+),implicit,unlocked_weapon,\w+:\d+\/\d+\/\d+,/m.exec(readProjectFile(MODIFIERS_FILE))?.[1] ?? '';
    const modifiers = await openItems('Modifiers');
    fireEvent.change(await findLabelled('Search modifiers', modifiers), { target: { value: weaponModifierId } });
    fireEvent.click(await findLabelled(`Select ${weaponModifierId}`, modifiers));

    const smallInput = await waitFor(() => within(modifiers).getByLabelText(/^UNLOCKED_WEAPON_\w+ Small$/), LOAD_TIMEOUT);
    fireEvent.change(smallInput, { target: { value: '4-' } });
    expect(smallInput).toHaveProperty('value', '4-');
    fireEvent.change(smallInput, { target: { value: '4-8' } });
    expect(smallInput).toHaveProperty('value', '4-8');
    fireEvent.change(smallInput, { target: { value: '4-8x' } });
    expect(smallInput).toHaveProperty('value', '4-8');
    await waitFor(() => expect(within(modifiers).getAllByText(/^4-8\//).length).toBeGreaterThan(0), LOAD_TIMEOUT);

    await save('Saved item_modifiers.csv');
    expect(readProjectFile(MODIFIERS_FILE)).toMatch(new RegExp(`^${weaponModifierId},implicit,unlocked_weapon,\\w+:4-8/`, 'm'));
  }, 90000);

  it('keeps retrying when the description helper fails and shows the in-game text once it answers', async () => {
    describeHelper.fails = true;
    const modifiers = await openItems('Modifiers');

    expect((await within(modifiers).findAllByText(/stopped responding.*Retrying/, undefined, LOAD_TIMEOUT)).length).toBeGreaterThan(0);
    expect(within(modifiers).getAllByText('ARMOR_PERCENT 5 to 10').length).toBeGreaterThan(0);
    const failedCalls = describeHelper.calls;
    describeHelper.fails = false;
    expect(await within(modifiers).findAllByText('5 to 10', undefined, { timeout: 20000 })).not.toHaveLength(0);
    expect(describeHelper.calls).toBeGreaterThan(failedCalls);
    expect(within(modifiers).queryByText(/Retrying/)).toBeNull();
  }, 90000);
});
