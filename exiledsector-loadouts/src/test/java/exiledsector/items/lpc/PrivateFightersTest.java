package exiledsector.items.lpc;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.Description;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.items.ItemData;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTraits;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.unlocked.UnlockedFixtures;
import exiledsector.items.unlocked.UnlockedItemIndex;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestHullSpec;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@RecordedKitMocks
class PrivateFightersTest {

    private static final String UNIQUE_ID = "unlocked_lpc_test_unique";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void aNewLpcFliesItsOwnFighterNamedLikeTheItem() throws Exception {
        FakeWingSpec talon = wing("talon", "Talon", WingRole.INTERCEPTOR);
        UnlockedLpcFixtures.InstalledTables tables = UnlockedLpcFixtures.installDroppable(talon);
        ItemData drop = ItemData.rolled(UnlockedLpcs.DEFINITIONS.forRarity(ItemRarity.COMMON), 1L).withTraits(ItemTraits.ofBaseSpec("talon_wing"));

        UnlockedLpc lpc = (UnlockedLpc) UnlockedLpcs.CATALOGUE.add(new ItemStore(), drop, "talon_wing");

        FighterWingSpecAPI spec = UnlockedLpcSpecs.spec(lpc.lpcUid());
        ShipVariantAPI fighter = spec.getVariant();
        assertEquals(PrivateFighters.ID_PREFIX + lpc.lpcUid(), spec.getVariantId());
        assertSame(fighter, tables.fighters().find(spec.getVariantId()));
        assertEquals("Modified Talon Wing", lpc.displayName().title());
        assertEquals(lpc.displayName().title(), spec.getWingName());
        assertEquals("Modified Talon", fighter.getHullSpec().getHullName());
        assertEquals("talon", fighter.getHullSpec().getHullId());
        assertEquals("talon", fighter.getHullSpec().getBaseHullId());
        assertEquals("Talon Wing", talon.getWingName());
        assertEquals("Talon", talon.getVariant().getHullSpec().getHullName());
    }

    @Test
    void aUniqueFliesUnderItsOwnTitle() throws Exception {
        UnlockedLpcFixtures.install(wing("talon", "Talon", WingRole.INTERCEPTOR));
        UnlockedLpcs.DEFINITIONS.register(new JSONArray().put(uniqueRow("Hornet's Nest")));
        UnlockedLpc lpc = (UnlockedLpc) new ItemStore().add(new ItemData(UNIQUE_ID, 1L));
        lpc.bind("talon_wing", "uuu");

        UnlockedLpcSpecs.SPECS.track(lpc);

        FighterWingSpecAPI spec = UnlockedLpcSpecs.spec("uuu");
        assertEquals("Hornet's Nest", lpc.displayName().title());
        assertEquals("Hornet's Nest", spec.getVariant().getHullSpec().getHullName());
        assertEquals("Hornet's Nest Wing", spec.getWingName());
    }

    @Test
    void aUniqueIsNamedAndDescribedInTheGameTextLanguageWhateverTheUiLanguage() throws Exception {
        SettingsAPI settings = game.settings();
        UnlockedLpcFixtures.install(wing("talon", "Talon", WingRole.INTERCEPTOR));
        UnlockedLpcs.DEFINITIONS.register(new JSONArray().put(uniqueRow("Hornet's Nest").put("description", "Rides the burn.")));
        UnlockedFixtures.uniqueTranslatedForUiOnly(UNIQUE_ID, "黄蜂巢", "乘焰而行。");
        UnlockedLpc lpc = (UnlockedLpc) new ItemStore().add(new ItemData(UNIQUE_ID, 1L));
        lpc.bind("talon_wing", "uuu");
        ArgumentCaptor<Description> writtenDescription = ArgumentCaptor.forClass(Description.class);

        UnlockedLpcSpecs.SPECS.track(lpc);

        assertEquals("Hornet's Nest", UnlockedLpcSpecs.spec("uuu").getVariant().getHullSpec().getHullName());
        verify(settings).putSpec(eq(Description.class), eq(PrivateFighters.ID_PREFIX + "uuu_SHIP"), writtenDescription.capture());
        assertEquals("Rides the burn.", writtenDescription.getValue().getText1());
    }

    @Test
    void theFighterNameDropsTheGamesWingSuffixOnlyWhenTheTitleEndsWithIt() throws Exception {
        FakeWingSpec talon = wing("talon", "Talon", WingRole.INTERCEPTOR);
        UnlockedLpcFixtures.install(talon);

        assertEquals("Modified Talon", PrivateFighters.hullNameFor("Modified Talon Wing", talon));
        assertEquals("Hornet's Nest", PrivateFighters.hullNameFor("Hornet's Nest Wing", talon));
        assertEquals("Hornet's Nest", PrivateFighters.hullNameFor("Hornet's Nest", talon));
    }

    @Test
    void loadingRegistersEachIndexedFighterAndTheRebuildNamesIt() throws Exception {
        UnlockedLpcFixtures.InstalledTables tables = UnlockedLpcFixtures.install(wing("talon", "Talon", WingRole.INTERCEPTOR));
        UnlockedItemIndex.shared().append("l", "aaa", "talon_wing");

        UnlockedLpcSpecs.SPECS.registerIndexed();

        ShipVariantAPI loadedFighter = tables.fighters().find(PrivateFighters.ID_PREFIX + "aaa");
        assertNotNull(loadedFighter);
        assertSame(loadedFighter, UnlockedLpcSpecs.spec("aaa").getVariant());
        assertEquals("Talon", loadedFighter.getHullSpec().getHullName());

        UnlockedLpcSpecs.SPECS.rebuildAll(List.of(UnlockedLpcFixtures.lpc(new ItemStore(), "talon_wing", "aaa")));

        assertEquals("Modified Talon", UnlockedLpcSpecs.spec("aaa").getVariant().getHullSpec().getHullName());
    }

    @Test
    void rebasingCopiesTheNewBaseFighterUnderTheSameId() throws Exception {
        UnlockedLpcFixtures.InstalledTables tables = UnlockedLpcFixtures.install(wing("talon", "Talon", WingRole.INTERCEPTOR),
                wing("broadsword", "Broadsword", WingRole.FIGHTER));
        UnlockedLpc lpc = UnlockedLpcFixtures.lpc(new ItemStore(), "talon_wing", "aaa");
        UnlockedLpcSpecs.SPECS.track(lpc);
        ShipVariantAPI talonFighter = tables.fighters().find(PrivateFighters.ID_PREFIX + "aaa");

        lpc.applyTraits(ItemTraits.ofBaseSpec("broadsword_wing"));
        UnlockedLpcSpecs.SPECS.rebuild(lpc);

        ShipVariantAPI broadswordFighter = tables.fighters().find(PrivateFighters.ID_PREFIX + "aaa");
        assertNotSame(talonFighter, broadswordFighter);
        assertSame(broadswordFighter, UnlockedLpcSpecs.spec("aaa").getVariant());
        assertEquals("broadsword", broadswordFighter.getHullSpec().getHullId());
        assertEquals("Modified Broadsword", broadswordFighter.getHullSpec().getHullName());
        assertEquals("Modified Broadsword Wing", UnlockedLpcSpecs.spec("aaa").getWingName());
    }

    @Test
    void aUniqueDescriptionGoesOnTheLpcsOwnFighter() {
        SettingsAPI settings = game.settings();
        ShipHullSpecAPI privateHull = TestHullSpec.hullSpec("talon").hullSize(HullSize.FIGHTER).build();
        FakeWingSpec privateWing = FakeWingSpec.wing("talon_wing", WingRole.INTERCEPTOR);
        privateWing.setVariantId(PrivateFighters.ID_PREFIX + "uuu");
        privateWing.withVariant(TestVariant.variant().hullVariantId(PrivateFighters.ID_PREFIX + "uuu").hullSpec(privateHull).build());
        ArgumentCaptor<Description> writtenDescription = ArgumentCaptor.forClass(Description.class);

        PrivateFighters.describe(privateWing, "Rides the burn.");

        verify(privateHull).setDescriptionId(PrivateFighters.ID_PREFIX + "uuu");
        verify(settings).putSpec(eq(Description.class), eq(PrivateFighters.ID_PREFIX + "uuu_SHIP"), writtenDescription.capture());
        assertEquals("Rides the burn.", writtenDescription.getValue().getText1());
    }

    @Test
    void describingNeverTouchesAFighterThatIsNotPrivate() {
        SettingsAPI settings = game.settings();
        FakeWingSpec talon = wing("talon", "Talon", WingRole.INTERCEPTOR);

        PrivateFighters.describe(talon, "Rides the burn.");

        verify(talon.getVariant().getHullSpec(), never()).setDescriptionId(anyString());
        verify(settings, never()).putSpec(eq(Description.class), anyString(), any());
    }

    @Test
    void namingNeverRenamesAFighterThatIsNotPrivate() throws Exception {
        FakeWingSpec talon = wing("talon", "Talon", WingRole.INTERCEPTOR);
        UnlockedLpcFixtures.install(talon);

        PrivateFighters.name(talon, talon, "Modified Talon Wing");

        assertEquals("Talon", talon.getVariant().getHullSpec().getHullName());
    }

    private static FakeWingSpec wing(String hullId, String hullName, WingRole role) {
        return FakeWingSpec.wing(hullId + "_wing", role).withVariant(TestVariant.variant().hullVariantId(hullId + "_Fighter")
                .hullSpec(TestHullSpec.hullSpec(hullId).hullName(hullName).hullSize(HullSize.FIGHTER).build()).build());
    }

    private static JSONObject uniqueRow(String name) throws Exception {
        return new JSONObject().put("id", UNIQUE_ID).put("name", name).put("base_wing", "talon_wing").put("icon", "")
                .put("description", "").put("lines", "").put("source", "").put("rarity", "1");
    }
}
