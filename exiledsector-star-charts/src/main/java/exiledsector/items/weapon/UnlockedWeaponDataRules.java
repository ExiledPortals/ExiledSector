package exiledsector.items.weapon;

import exiledsector.ModCsv;
import exiledsector.items.ItemDataIntegrity;
import exiledsector.items.ItemDataRules;
import exiledsector.items.modifier.CorruptionImplicitPool;
import exiledsector.items.modifier.ModifierScope;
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
