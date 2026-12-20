package exiledsector.items.weapon;

import exiledsector.ModCsv;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataRules;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ModifierScope;
import exiledsector.modifiers.ModifierSlot;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;

public final class UnlockedWeaponDataRules implements ItemDataRules {

    public static final UnlockedWeaponDataRules INSTANCE = new UnlockedWeaponDataRules();

    private UnlockedWeaponDataRules() {
    }

    @Override
    public ModifierScope scope() {
        return ModifierScope.WEAPON;
    }

    @Override
    public boolean definitionsAreUnique() {
        return true;
    }

    @Override
    public String modifierFile() {
        return WeaponModifierPool.PATH;
    }

    @Override
    public void checkModifierFiles(ItemDataIntegrity integrity) throws IOException, JSONException {
        JSONArray rows = ModCsv.rows("id", WeaponModifierPool.PATH);
        integrity.checkModifiers(rows, WeaponModifierPool.PATH);
        checkModifierPool(integrity, rows);
    }

    public static void checkModifierPool(ItemDataIntegrity integrity, JSONArray rows) throws JSONException {
        ModCsv.forEach(rows, (index, row) -> {
            int line = index + ItemDataIntegrity.FIRST_DATA_LINE;
            String modifierId = ModCsv.text(row, "id");
            ModifierSlot slot = ModifierSlot.byIdOrNull(ModCsv.text(row, "affix"));
            if (slot != null) {
                integrity.referencedModifier(WeaponModifierPool.PATH, line, WeaponModifierPool.PATH, modifierId, slot, ModifierScope.WEAPON);
            }
            try {
                WeaponRequirements.parse(ModCsv.text(row, WeaponModifierPool.REQUIRES_COLUMN));
                WeaponModifierPool.parsedWeight(modifierId, ModCsv.text(row, WeaponModifierPool.WEIGHT_COLUMN));
            } catch (IllegalArgumentException e) {
                integrity.error(WeaponModifierPool.PATH, line, modifierId + ": " + e.getMessage());
            }
        });
    }

    @Override
    public void checkItemFiles(ItemDataIntegrity integrity) throws IOException, JSONException {
        integrity.checkDefinitions(ModCsv.rows("id", UnlockedWeaponDefinitions.UNIQUES_PATH), UnlockedWeaponDefinitions.UNIQUES_PATH,
                ModifierScope.WEAPON);
        integrity.checkCorruptionPool(ModCsv.rows(CorruptionImplicitPool.IMPLICIT_COLUMN, UnlockedWeaponImplicits.DATA_PATH),
                UnlockedWeaponImplicits.DATA_PATH, "the DRM-unlocked weapon corruption pool", ModifierScope.WEAPON);
    }

    @Override
    public void checkDefinitionRow(ItemDataIntegrity integrity, String file, int line, String definitionId, JSONObject row) {
        String baseWeaponId = ModCsv.text(row, UnlockedWeaponDefinitions.BASE_WEAPON_COLUMN);
        if (baseWeaponId.isEmpty()) {
            integrity.error(file, line, definitionId + " has no " + UnlockedWeaponDefinitions.BASE_WEAPON_COLUMN);
        } else if (UnlockedWeaponSpecs.isUnlockedWeaponId(baseWeaponId)) {
            integrity.error(file, line, definitionId + " is built on " + baseWeaponId + ", which is itself a DRM-unlocked weapon");
        } else if (UnlockedWeaponEligibility.excluded(baseWeaponId)) {
            integrity.error(file, line, definitionId + " is built on " + baseWeaponId + ", which " + UnlockedWeaponEligibility.EXCLUSIONS_PATH
                    + " excludes");
        }
        integrity.checkUniqueSources(file, line, definitionId, ModCsv.text(row, UnlockedWeaponDefinitions.SOURCE_COLUMN));
    }
}
