package exiledsector.charts.wormhole;

import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.campaign.PersistentUIDataAPI;
import com.fs.starfarer.api.campaign.SectorAPI;

final class AbilityGrant {

    static final int ABILITY_BARS = 5;

    /*
     * @sps ability-grant.constructor
     * @what Prevent instances of this helper.
     * @params none
     * @sideEffects none
     */
    private AbilityGrant() {
    }

    /*
     * @sps ability-grant.sync
     * @what Give the player an ability or take it away so that ownership matches the wanted state.
     * @params sector - Current campaign sector.
     * @params abilityId - Ability to grant or remove.
     * @params wanted - Whether the player should own the ability.
     * @sideEffects Adds or removes the ability and fills or clears its slots on the ability bars. Does nothing before the player character and fleet exist or when ownership already matches.
     */
    static void sync(SectorAPI sector, String abilityId, boolean wanted) {
        CharacterDataAPI character = sector.getCharacterData();
        if (character == null || sector.getPlayerFleet() == null) {
            return;
        }
        boolean granted = character.getAbilities().contains(abilityId);
        if (wanted && !granted) {
            character.addAbility(abilityId);
            assignSlot(sector.getUIData().getAbilitySlotsAPI(), abilityId);
        } else if (!wanted && granted) {
            character.removeAbility(abilityId);
            clearSlots(sector.getUIData().getAbilitySlotsAPI(), abilityId);
        }
    }

    /*
     * @sps ability-grant.assign-slot
     * @what Put an ability in the first empty slot across the ability bars unless a slot already holds it.
     * @params slots - Player's ability bars.
     * @params abilityId - Ability to place.
     * @sideEffects May fill one slot. Switches bars while searching and restores the shown bar.
     */
    private static void assignSlot(PersistentUIDataAPI.AbilitySlotsAPI slots, String abilityId) {
        int shownBar = slots.getCurrBarIndex();
        try {
            for (int bar = 0; bar < ABILITY_BARS; bar++) {
                slots.setCurrBarIndex(bar);
                for (PersistentUIDataAPI.AbilitySlotAPI slot : slots.getCurrSlotsCopy()) {
                    if (abilityId.equals(slot.getAbilityId())) {
                        return;
                    }
                }
            }
            for (int bar = 0; bar < ABILITY_BARS; bar++) {
                slots.setCurrBarIndex(bar);
                for (PersistentUIDataAPI.AbilitySlotAPI slot : slots.getCurrSlotsCopy()) {
                    if (slot.getAbilityId() == null) {
                        slot.setAbilityId(abilityId);
                        return;
                    }
                }
            }
        } finally {
            slots.setCurrBarIndex(shownBar);
        }
    }

    /*
     * @sps ability-grant.clear-slots
     * @what Remove an ability from every normal and hyperspace slot across the ability bars.
     * @params slots - Player's ability bars.
     * @params abilityId - Ability to remove.
     * @sideEffects Empties matching slots. Switches bars while searching and restores the shown bar.
     */
    private static void clearSlots(PersistentUIDataAPI.AbilitySlotsAPI slots, String abilityId) {
        int shownBar = slots.getCurrBarIndex();
        for (int bar = 0; bar < ABILITY_BARS; bar++) {
            slots.setCurrBarIndex(bar);
            for (PersistentUIDataAPI.AbilitySlotAPI slot : slots.getCurrSlotsCopy()) {
                if (abilityId.equals(slot.getAbilityId())) {
                    slot.setAbilityId(null);
                }
                if (abilityId.equals(slot.getInHyperAbilityId())) {
                    slot.setInHyperAbilityId(null);
                }
            }
        }
        slots.setCurrBarIndex(shownBar);
    }
}
