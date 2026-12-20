package exiledsector.items.weapon;

import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.AffixLayout;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class UnlockedWeaponDefinitionsTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void commonAndRareAreTheirOwnDefinitionsAndKeepTheirRarityWhateverTheCount() throws Exception {
        UnlockedWeaponFixtures.install();
        ItemDefinition common = ItemDefinitions.get(UnlockedWeaponDefinitions.COMMON_ID);
        ItemDefinition rare = ItemDefinitions.get(UnlockedWeaponDefinitions.RARE_ID);

        assertEquals(ItemType.WEAPON, common.type());
        assertEquals(ItemRarity.COMMON, AffixLayout.rarityFor(common, 2));
        assertEquals(ItemRarity.RARE, AffixLayout.rarityFor(rare, 0));
        assertEquals(ItemRarity.RARE, AffixLayout.rarityFor(rare, 1));
    }

    @Test
    void commonWeaponsHoldTwoModifiersAndRareOnesFour() throws Exception {
        UnlockedWeaponFixtures.install();
        AffixLayout.Limits commonLimits = AffixLayout.limits(ItemDefinitions.get(UnlockedWeaponDefinitions.COMMON_ID));
        AffixLayout.Limits rareLimits = AffixLayout.limits(ItemDefinitions.get(UnlockedWeaponDefinitions.RARE_ID));

        assertEquals(List.of(2, 1), List.of(commonLimits.maxModifiers(), commonLimits.maxPerSide()));
        assertEquals(List.of(4, 2), List.of(rareLimits.maxModifiers(), rareLimits.maxPerSide()));
        assertEquals(1, AffixLayout.rolledModifierCount(commonLimits, 0.2f));
        assertEquals(2, AffixLayout.rolledModifierCount(commonLimits, 0.8f));
        assertEquals(3, AffixLayout.rolledModifierCount(rareLimits, 0.2f));
        assertEquals(4, AffixLayout.rolledModifierCount(rareLimits, 0.8f));
    }

    @Test
    void aUniqueIsRegisteredOnlyWhenItsBaseWeaponIsInstalled() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("hellbore").build());

        UnlockedWeaponDefinitions.register(new JSONArray().put(uniqueRow("unique_hellbore", "hellbore")).put(uniqueRow("unique_gone", "removed_gun")));

        ItemDefinition unique = ItemDefinitions.get("unique_hellbore");
        assertNotNull(unique);
        assertEquals(ItemRarity.UNIQUE, AffixLayout.rarityFor(unique, 0));
        assertEquals("hellbore", UnlockedWeaponDefinitions.uniqueBaseWeaponId("unique_hellbore"));
        assertNull(ItemDefinitions.get("unique_gone"));
        assertEquals(List.of("unique_hellbore"), UnlockedWeaponDefinitions.uniqueIds());
    }

    private static JSONObject uniqueRow(String definitionId, String baseWeaponId) throws Exception {
        return new JSONObject().put("id", definitionId).put("name", "Test Unique").put("base_weapon", baseWeaponId).put("icon", "")
                .put("description", "").put("lines", "").put("source", "").put("rarity", "1");
    }
}
