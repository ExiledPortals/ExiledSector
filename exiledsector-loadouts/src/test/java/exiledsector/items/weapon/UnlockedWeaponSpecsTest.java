package exiledsector.items.weapon;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.StyledText;
import exiledsector.items.ItemEffects;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemType;
import exiledsector.items.modifier.RolledLine;
import exiledsector.items.modifier.RolledModifier;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.items.unlocked.UnlockedItemsSettings;
import exiledsector.items.modifier.ModifierEffect;
import exiledsector.items.modifier.ModifierEffects;
import exiledsector.items.modifier.ModifierSlot;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class UnlockedWeaponSpecsTest {

    private static final String UNIQUE_ID = "unlocked_weapon_test_unique";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aSpecIdIsThePrefixAndTheUid() {
        assertEquals("exiledSector_weapon_aaa", UnlockedWeaponSpecs.SPECS.specId("aaa"));
        assertEquals("aaa", UnlockedWeaponSpecs.uidOf("exiledSector_weapon_aaa"));
        assertNull(UnlockedWeaponSpecs.uidOf("lightmortar"));
        assertTrue(UnlockedWeaponSpecs.isUnlockedWeaponId("exiledSector_weapon_aaa"));
        assertFalse(UnlockedWeaponSpecs.isUnlockedWeaponId("lightmortar"));
    }

    @Test
    void registeringPutsATaggedCopyUnderThePrivateId() throws Exception {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());

        WeaponSpecAPI copiedSpec = UnlockedWeaponSpecs.SPECS.register("aaa", "lightmortar");

        assertSame(copiedSpec, registry.find("exiledSector_weapon_aaa"));
        for (String tag : List.of(Tags.NO_DROP, Tags.NO_BP_DROP, Tags.WEAPON_NO_SELL, Tags.HIDE_IN_CODEX, Tags.INVISIBLE_IN_CODEX,
                UnlockedWeaponSpecs.MARKER_TAG)) {
            verify(copiedSpec).addTag(tag);
        }
    }

    @Test
    void aMissingBaseWeaponRegistersNothing() throws Exception {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install();

        assertNull(UnlockedWeaponSpecs.SPECS.register("aaa", "removed_mod_weapon"));
        assertTrue(registry.specsById().isEmpty());
    }

    @Test
    void anUnlockedWeaponIsNeverTheBaseOfAnother() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeaponSpecs.SPECS.register("aaa", "lightmortar");

        assertNull(UnlockedWeaponSpecs.SPECS.register("bbb", "exiledSector_weapon_aaa"));
    }

    @Test
    void theIndexRegistersEveryEntryWhoseBaseWeaponIsInstalled() throws Exception {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedItemIndex.shared().append(UnlockedItemIndex.UNTAGGED_FAMILY, "aaa", "lightmortar");
        UnlockedItemIndex.shared().append(UnlockedItemIndex.UNTAGGED_FAMILY, "bbb", "removed_mod_weapon");

        UnlockedWeaponSpecs.SPECS.registerIndexed();

        assertNotNull(registry.find("exiledSector_weapon_aaa"));
        assertNull(registry.find("exiledSector_weapon_bbb"));
    }

    @Test
    void trackingAddsTheWeaponToTheIndexAndRegistersItsSpec() throws Exception {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");

        assertTrue(UnlockedWeaponSpecs.SPECS.track(weapon));

        assertTrue(UnlockedItemIndex.shared().contains(UnlockedItemIndex.UNTAGGED_FAMILY, "aaa"));
        assertNotNull(registry.find(weapon.specId()));
    }

    @Test
    void rebuildingReplacesTheSpecWithAFreshCopy() throws Exception {
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        UnlockedWeaponSpecs.SPECS.track(weapon);
        WeaponSpecAPI firstSpec = registry.find(weapon.specId());

        UnlockedWeaponSpecs.SPECS.rebuild(weapon);

        assertNotSame(firstSpec, registry.find(weapon.specId()));
    }

    @Test
    void specEffectsOnTheRecordEditItsSpec() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        List<Float> appliedMagnitudes = new ArrayList<>();
        WeaponSpecEffect rangeEffect = new RecordingSpecEffect(appliedMagnitudes);
        ItemEffects.register(ItemType.WEAPON, new ModifierEffects() {
            @Override
            public ModifierEffect byName(String effectName) {
                return rangeEffect.name().equals(effectName) ? rangeEffect : null;
            }
        });
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        weapon.replaceExplicits(List.of(new RolledModifier("TEST_RANGE", ModifierSlot.PREFIX, List.of(new RolledLine(rangeEffect.name(), 40f)))));

        UnlockedWeaponSpecs.applyModifiers(weapon, TestWeaponSpec.weapon("exiledSector_weapon_aaa").build());

        assertEquals(List.of(40f), appliedMagnitudes);
    }

    @Test
    void aSwitchedOffDomainRebuildsSpecsAsPlainCopiesUntilItIsSwitchedBackOn() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        List<Float> appliedMagnitudes = new ArrayList<>();
        WeaponSpecEffect rangeEffect = new RecordingSpecEffect(appliedMagnitudes);
        ItemEffects.register(ItemType.WEAPON, new ModifierEffects() {
            @Override
            public ModifierEffect byName(String effectName) {
                return rangeEffect.name().equals(effectName) ? rangeEffect : null;
            }
        });
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        weapon.replaceExplicits(List.of(new RolledModifier("TEST_RANGE", ModifierSlot.PREFIX, List.of(new RolledLine(rangeEffect.name(), 40f)))));

        UnlockedItemsSettings.SWITCH.setForTests(false);

        assertTrue(UnlockedWeaponSpecs.SPECS.rebuild(weapon));
        assertEquals(List.of(), appliedMagnitudes);

        UnlockedItemsSettings.SWITCH.setForTests(true);

        assertTrue(UnlockedWeaponSpecs.SPECS.rebuild(weapon));
        assertEquals(List.of(40f), appliedMagnitudes);
    }

    @Test
    void aUniqueSpecIsNamedAndDescribedInTheGameTextLanguageWhateverTheUiLanguage() throws Exception {
        SettingsAPI settings = game.settings();
        UnlockedFixtures.MapRegistry<WeaponSpecAPI> registry = UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
        UnlockedWeapons.DEFINITIONS.register(new JSONArray().put(new JSONObject().put("id", UNIQUE_ID).put("name", "Last Word")
                .put("base_weapon", "lightmortar").put("icon", "").put("description", "Spoken once.").put("lines", "").put("source", "")
                .put("rarity", "1")));
        UnlockedFixtures.uniqueTranslatedForUiOnly(UNIQUE_ID, "遗言", "只说一次。");
        UnlockedWeapon weapon = UnlockedWeaponFixtures.unique(new ItemStore(), UNIQUE_ID, "lightmortar", "uuu");
        ArgumentCaptor<Description> writtenDescription = ArgumentCaptor.forClass(Description.class);

        UnlockedWeaponSpecs.SPECS.track(weapon);

        verify(registry.find(weapon.specId())).setWeaponName("Last Word");
        verify(settings).putSpec(eq(Description.class), eq(weapon.specId() + "_WEAPON"), writtenDescription.capture());
        assertEquals("Spoken once.", writtenDescription.getValue().getText1());
    }

    private record RecordingSpecEffect(List<Float> appliedMagnitudes) implements WeaponSpecEffect {

        @Override
        public String name() {
            return "TEST_WEAPON_RANGE";
        }

        @Override
        public StyledText description(float magnitude) {
            return StyledText.of("range");
        }

        @Override
        public void applyTo(WeaponSpecEdit edit, float magnitude) {
            appliedMagnitudes.add(magnitude);
        }
    }
}
