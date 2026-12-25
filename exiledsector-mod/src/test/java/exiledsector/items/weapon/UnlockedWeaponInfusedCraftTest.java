package exiledsector.items.weapon;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import exiledsector.TestCsv;
import exiledsector.i18n.EnglishCatalogueExtension;
import exiledsector.items.ItemStore;
import exiledsector.items.crafting.HullItemCraft;
import exiledsector.items.crafting.InfusedCraft;
import exiledsector.items.crafting.InfusedCraftCosts;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.modifier.Modifier;
import exiledsector.skills.tags.ThemeTagsExtension;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.CDL;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

@ExtendWith({ThemeTagsExtension.class, EnglishCatalogueExtension.class})
class UnlockedWeaponInfusedCraftTest {

    private static final int SEEDS = 30;
    private static final String COSTS = String.join("\n", "tag,feedstock,reforge_with_tag,add_and_remove",
            "damage,test_feedstock,10,10", "range,test_feedstock,10,10", "missile,test_feedstock,10,10");

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();

    private static JSONObject row(String modifierId, String affix, String lines, String tags, String requires) throws Exception {
        return new JSONObject().put("id", modifierId).put("affix", affix).put("scopes", "unlocked_weapon").put("lines", lines)
                .put("name", "").put("tags", tags).put("weight", "100").put("requires", requires);
    }

    @BeforeEach
    void register() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").type(WeaponType.BALLISTIC).build());
        UnlockedWeapons.EFFECTS.register();
        UnlockedWeapons.POOL.register(new JSONArray()
                .put(row("UW_DAMAGE", "prefix", "UNLOCKED_WEAPON_DAMAGE_PERCENT:5:10", "damage", ""))
                .put(row("UW_RANGE", "prefix", "UNLOCKED_WEAPON_RANGE_PERCENT:5:10", "range", ""))
                .put(row("UW_MISSILE_SPEED", "suffix", "UNLOCKED_WEAPON_MISSILE_SPEED_PERCENT:8:12", "missile", "missile"))
                .put(row("UW_FLUX", "suffix", "UNLOCKED_WEAPON_FLUX_COST_MULT:5:10", "flux", "")));
        UnlockedWeapons.DEFINITIONS.register(new JSONArray());
        TestCsv.serve(game.settings(), "tag", InfusedCraftCosts.dataPath(), CDL.toJSONArray(COSTS));
        InfusedCraftCosts.load();
    }

    private static RolledModifier rolled(String modifierId) {
        Modifier modifier = ItemModifiers.get(modifierId);
        return new RolledModifier(modifierId, modifier.slot(), List.of(new RolledLine(modifier.line().effectName(), 5f)));
    }

    private UnlockedWeapon weapon(RolledModifier... modifiers) {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", "aaa");
        weapon.replaceExplicits(List.of(modifiers));
        return weapon;
    }

    private static boolean craft(InfusedCraft craft, UnlockedWeapon weapon, String tag, long seed) {
        HullItemCraft tagged = craft.forTag(tag);
        return tagged.verdict(weapon, Set.of()).allowed() && tagged.changeModifiers(weapon, Set.of(), new Random(seed));
    }

    private static List<String> ids(UnlockedWeapon weapon) {
        return weapon.explicits().stream().map(RolledModifier::modifierId).toList();
    }

    @Test
    void focusedReforgeRollsALineWithItsTagOnAnUnlockedWeapon() {
        for (long seed = 0; seed < SEEDS; seed++) {
            UnlockedWeapon weapon = weapon(rolled("UW_FLUX"));

            assertTrue(craft(InfusedCraft.REFORGE_WITH_TAG, weapon, "damage", seed), "seed " + seed);
            assertTrue(ids(weapon).contains("UW_DAMAGE"), "seed " + seed);
        }
    }

    @Test
    void focusedExchangeSwapsAnotherLineForOneWithItsTagOnAnUnlockedWeapon() {
        UnlockedWeapon weapon = weapon(rolled("UW_FLUX"));

        assertTrue(craft(InfusedCraft.ADD_AND_REMOVE, weapon, "damage", 1L));

        assertTrue(ids(weapon).contains("UW_DAMAGE"));
        assertFalse(ids(weapon).contains("UW_FLUX"));
    }

    @Test
    void aTagOnlyLinesTheBaseWeaponCannotRollCarryIsRefused() {
        UnlockedWeapon weapon = weapon(rolled("UW_FLUX"));

        assertFalse(InfusedCraft.REFORGE_WITH_TAG.verdict(weapon, "missile", Set.of()).allowed());
    }
}
