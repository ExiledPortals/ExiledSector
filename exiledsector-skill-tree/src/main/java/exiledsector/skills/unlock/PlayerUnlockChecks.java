package exiledsector.skills.unlock;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.campaign.CharacterDataAPI;
import com.fs.starfarer.api.characters.PersonAPI;
import exiledsector.SectorMemory;
import exiledsector.items.blueprint.NodeBlueprints;
import exiledsector.skills.shiptree.ShipSkillData;

final class PlayerUnlockChecks {

    private PlayerUnlockChecks() {
    }

    static boolean isBlueprintKnown(UnlockCondition condition) {
        if (condition.getBlueprintCategory() == BlueprintCategory.NODE) {
            return NodeBlueprints.isKnown(condition.getKey());
        }
        String hullModId = condition.getKey();
        if (hullModId == null) return false;
        if (isFromAMissingMod(hullModId)) return true;

        CharacterDataAPI playerCharacter = Global.getSector().getCharacterData();
        return playerCharacter != null && playerCharacter.knowsHullMod(hullModId);
    }

    private static boolean isFromAMissingMod(String hullModId) {
        SettingsAPI settings = Global.getSettings();
        return settings != null && settings.getHullModSpec(hullModId) == null;
    }

    static boolean hasCharacterStat(UnlockCondition condition) {
        String statId = condition.getKey();
        if (statId == null) return false;

        CharacterDataAPI playerCharacter = Global.getSector().getCharacterData();
        if (playerCharacter == null) return false;
        PersonAPI playerPerson = playerCharacter.getPerson();
        return playerPerson != null && playerPerson.getStats().getDynamic().getMod(statId).getFlatBonus() > 0f;
    }

    static boolean hasMinShipLevel(UnlockCondition condition, ShipSkillData shipData) {
        return shipData != null && shipData.getLevel() >= condition.getMinLevel();
    }

    static boolean hasMemoryFlag(UnlockCondition condition) {
        String flagKey = condition.getKey();
        if (flagKey == null) return false;
        return SectorMemory.flag(Global.getSector(), flagKey);
    }
}
