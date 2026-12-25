package exiledsector.effectsource;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.AuraReservations;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestVariant;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.InOrder;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ModuleHullModTest {

    private static final String PREFIX = "exiledSector_moduleShare_parent_";

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    private ShipEffectContext parentContext;

    @BeforeEach
    void registerParent() {
        ShipVariantAPI parentVariant = TestVariant.variant().hullSize(HullSize.CRUISER).module("WS0001", TestVariant.of(HullSize.CRUISER)).build();
        FleetMemberAPI parentMember = TestMember.member("parent").build();
        parentContext = new ShipEffectContext(new ShipSkillData(), parentMember, parentVariant, HullSize.CRUISER);
        ModuleParents.register(parentContext, mock(ResolvedTree.class));
    }

    private static ShipAPI module(ShipVariantAPI moduleVariant) {
        return TestShip.ship().variant(moduleVariant).member(mock(FleetMemberAPI.class)).build();
    }

    private static MutableShipStatsAPI moduleStats(ShipVariantAPI moduleVariant) {
        return module(moduleVariant).getMutableStats();
    }

    private static ShipEffectSource source(Map<SkillEffect, Float> totals) {
        ShipEffectSource source = mock(ShipEffectSource.class);
        when(source.moduleContributions(any(), any(), any())).thenReturn(totals);
        return source;
    }

    private static SkillEffect effect(String name, boolean afterOtherEffects) {
        SkillEffect effect = mock(SkillEffect.class);
        when(effect.name()).thenReturn(name);
        when(effect.appliesAfterOtherEffects()).thenReturn(afterOtherEffects);
        return effect;
    }

    @Test
    void theTotalsLandInTheTwoPassesTheParentUsesUnderTheParentsModId() {
        MutableShipStatsAPI stats = moduleStats(TestVariant.linkedModule("parent"));
        SkillEffect readsOthers = effect("READS_OTHERS", true);
        SkillEffect plain = effect("PLAIN", false);
        ShipEffectSource source = source(Map.of(readsOthers, 5f, plain, 10f));

        ModuleHullMod.applyBeforeCreation(stats, List.of(source));

        InOrder passes = inOrder(plain, readsOthers);
        passes.verify(plain).apply(stats, PREFIX + "PLAIN", 10f);
        passes.verify(readsOthers).apply(stats, PREFIX + "READS_OTHERS", 5f);
        verify(source).applyToModule(parentContext, stats);
    }

    @Test
    void everySourcesTotalsAddUpPerEffect() {
        MutableShipStatsAPI stats = moduleStats(TestVariant.linkedModule("parent"));
        SkillEffect fluxCapacity = SkillEffect.byName("FLUX_CAPACITY_PERCENT");

        ModuleHullMod.applyBeforeCreation(stats, List.of(source(Map.of(fluxCapacity, 5f)), source(Map.of(fluxCapacity, 10f))));

        assertEquals(15f, stats.getFluxCapacity().getPercentStatMod(PREFIX + "FLUX_CAPACITY_PERCENT").getValue());
    }

    @Test
    void anAuraTheModuleCarriesReservesTheModulesOwnFlux() throws JSONException {
        AuraReservations.register(new JSONArray().put(new JSONObject().put("aura", "malfunction").put("percent", "20")));
        MutableShipStatsAPI stats = moduleStats(TestVariant.linkedModule("parent"));

        ModuleHullMod.applyBeforeCreation(stats, List.of(source(Map.of(SkillEffect.byName("MALFUNCTION_AURA_PERCENT"), 5f))));

        assertEquals(0.8f, stats.getFluxCapacity().getMultStatMod(FluxReservation.MOD_ID).getValue(), 1e-4f);
    }

    @Test
    void afterCreationEachTotalAndEachSourceFinishesTheModule() {
        ShipAPI module = module(TestVariant.linkedModule("parent"));
        WeaponAPI smallGun = mock(WeaponAPI.class);
        when(smallGun.getSize()).thenReturn(WeaponAPI.WeaponSize.SMALL);
        when(smallGun.getType()).thenReturn(WeaponAPI.WeaponType.ENERGY);
        WeaponAPI largeGun = mock(WeaponAPI.class);
        when(largeGun.getSize()).thenReturn(WeaponAPI.WeaponSize.LARGE);
        when(module.getAllWeapons()).thenReturn(List.of(smallGun, largeGun));
        ShipEffectSource source = source(Map.of(SkillEffect.byName("PD_RECLASSIFY_SMALL_WEAPONS"), 0f));

        ModuleHullMod.applyAfterCreation(module, List.of(source));

        verify(smallGun).setPD(true);
        verify(largeGun, never()).setPD(true);
        verify(source).afterModuleCreation(parentContext, module);
    }

    @Test
    void fightersLaunchedByAModuleGetItsSharedTotals() {
        ShipAPI module = module(TestVariant.linkedModule("parent"));
        ShipAPI fighter = mock(ShipAPI.class);
        SkillEffect fighterArmor = effect("FIGHTER_ARMOR", false);

        ModuleHullMod.applyToFighter(fighter, module, List.of(source(Map.of(fighterArmor, 20f))));

        verify(fighterArmor).applyToFighterSpawnedByShip(fighter, module, PREFIX + "FIGHTER_ARMOR", 20f);
    }

    @Test
    void afterCreationDamageReshapersAttachFirstAndFinalDamageReadersLast() {
        ShipAPI module = module(TestVariant.linkedModule("parent"));
        SkillEffect reader = effect("READER", false);
        when(reader.readsFinalDealtDamage()).thenReturn(true);
        SkillEffect plain = effect("PLAIN", false);
        SkillEffect reshaper = effect("RESHAPER", false);
        when(reshaper.reshapesDealtDamage()).thenReturn(true);
        Map<SkillEffect, Float> totals = new LinkedHashMap<>();
        totals.put(reader, 1f);
        totals.put(plain, 2f);
        totals.put(reshaper, 3f);

        ModuleHullMod.applyAfterCreation(module, List.of(source(totals)));

        InOrder passes = inOrder(reshaper, plain, reader);
        passes.verify(reshaper).applyAfterShipCreation(module, PREFIX + "RESHAPER", 3f);
        passes.verify(plain).applyAfterShipCreation(module, PREFIX + "PLAIN", 2f);
        passes.verify(reader).applyAfterShipCreation(module, PREFIX + "READER", 1f);
    }

    @Test
    void aDockedShipWithATreeOfItsOwnBorrowsNothing() {
        ShipVariantAPI dockedShip = TestVariant.linkedModule("parent");
        dockedShip.addTag(ShipRecords.SHIP_TAG_PREFIX + "docked");
        MutableShipStatsAPI stats = moduleStats(dockedShip);
        ShipEffectSource source = source(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 10f));

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            records.when(() -> ShipSkillDataManager.find("docked")).thenReturn(new ShipSkillData());
            ModuleHullMod.applyBeforeCreation(stats, List.of(source));
        }

        assertTrue(stats.getFluxCapacity().getPercentMods().isEmpty());
        verify(source, never()).applyToModule(any(), any());
    }

    @Test
    void aModuleWithNoParentAroundBuildsAtItsPlainStats() {
        MutableShipStatsAPI stats = moduleStats(TestVariant.linkedModule("gone"));
        ShipEffectSource source = source(Map.of(SkillEffect.byName("FLUX_CAPACITY_PERCENT"), 10f));

        ModuleHullMod.applyBeforeCreation(stats, List.of(source));

        verify(source, never()).moduleContributions(any(), any(), any());
        assertTrue(stats.getFluxCapacity().getPercentMods().isEmpty());
    }
}
