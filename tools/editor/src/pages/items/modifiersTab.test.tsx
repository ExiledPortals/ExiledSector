import { fireEvent, screen, waitFor, within } from '@testing-library/react';
import { describe, expect, it } from 'vitest';
import {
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
import { commitInput, findLabelled } from '../../test/labelledQueries.ts';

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
    const column = (label: string) => within(modifiers).getByRole('region', { name: `${label} modifiers` });
    await findLabelled('Select FUEL_USE_MULT_ENGINE_ROOM', modifiers);
    expect(within(column('Implicit')).getByLabelText('Select TOP_SPEED_PERCENT_IMPLICIT')).toBeTruthy();
    expect(within(column('Prefix')).getByLabelText('Select TOP_SPEED_PERCENT_ENGINE_ROOM')).toBeTruthy();
    expect(within(column('Suffix')).getByLabelText('Select FUEL_USE_MULT_ENGINE_ROOM')).toBeTruthy();
    expect(within(column('Prefix')).queryByLabelText('Select FUEL_USE_MULT_ENGINE_ROOM')).toBeNull();
    const group = (name: string) => within(modifiers).getByRole('group', { name });
    expect(within(group('Prefix biome drops')).getByLabelText('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT')).toBeTruthy();
    expect(within(group('Prefix base pools')).queryByLabelText('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT')).toBeNull();
    expect(within(group('Implicit prototype implicits')).getByLabelText('Select SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT')).toBeTruthy();
    expect(within(group('Implicit corruption')).getByLabelText('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT')).toBeTruthy();

    const sourceChip = (label: string) => within(group('Source filter')).getByLabelText(label);
    fireEvent.click(sourceChip('Biome drops'));
    await waitFor(() => expect(within(modifiers).queryByLabelText('Select TOP_SPEED_PERCENT_ENGINE_ROOM')).toBeNull());
    expect(within(group('Prefix biome drops')).getByLabelText('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT')).toBeTruthy();
    expect(within(modifiers).queryByLabelText('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT')).toBeNull();
    fireEvent.click(sourceChip('Corruption'));
    expect(await findLabelled('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT', modifiers)).toBeTruthy();
    fireEvent.click(sourceChip('Biome drops'));
    fireEvent.click(sourceChip('Corruption'));
    expect(await findLabelled('Select TOP_SPEED_PERCENT_ENGINE_ROOM', modifiers)).toBeTruthy();

    fireEvent.click(await findLabelled('Section filter', modifiers));
    fireEvent.click(await screen.findByRole('option', { name: /^engine_room/ }));
    await waitFor(() => expect(within(modifiers).queryByLabelText('Select PEAK_CR_DURATION_PERCENT_BRIDGE')).toBeNull());
    expect(within(modifiers).queryByLabelText('Select CR_RECOVERY_RATE_PERCENT_IMPLICIT')).toBeNull();
    expect(within(group('Implicit base pools')).getByLabelText('Select TOP_SPEED_PERCENT_IMPLICIT')).toBeTruthy();
    expect(within(group('Prefix base pools')).getByLabelText('Select TOP_SPEED_PERCENT_ENGINE_ROOM')).toBeTruthy();
    expect(within(group('Suffix base pools')).getByLabelText('Select FUEL_USE_MULT_ENGINE_ROOM')).toBeTruthy();
    expect(within(group('Implicit corruption')).getByLabelText('Select SUPPLIES_PER_MONTH_MULT_CORRUPTION_IMPLICIT')).toBeTruthy();
    expect(within(group('Implicit prototype implicits')).getByLabelText('Select RAM_PROW_COLLISION_DAMAGE_MULT_PROTOTYPE_IMPLICIT')).toBeTruthy();
    expect(within(modifiers).queryByLabelText('Select SYSTEM_CHARGES_FLAT_PROTOTYPE_IMPLICIT')).toBeNull();
    const biomeDrop = within(group('Suffix biome drops')).getByLabelText('Select MOVE_SLOW_BURN_LEVEL_FLAT_ABYSSAL_RIFT');
    expect(within(modifiers).queryByLabelText('Select TIMEFLOW_PERCENT_ABYSSAL_RIFT')).toBeNull();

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
