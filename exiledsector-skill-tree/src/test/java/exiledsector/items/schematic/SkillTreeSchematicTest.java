package exiledsector.items.schematic;

import com.fs.starfarer.api.campaign.CargoAPI;
import exiledsector.items.drop.ItemChances;
import exiledsector.items.drop.SkillTreeSchematicDrops;
import exiledsector.loot.BattleLootRates;
import exiledsector.loot.DropType;
import exiledsector.loot.FleetLoss;
import exiledsector.loot.FleetLootRules;
import exiledsector.loot.LootCurve;
import exiledsector.loot.LootMultipliers;
import exiledsector.skills.IntegratedNodes;
import exiledsector.skills.LogisticsNodes;
import exiledsector.skills.ShipSkillData;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SkillTreeSchematicTest {

    private static final float LEVEL_ONE_SHARE = 0.5f;

    private static CargoAPI cargoHolding(float count) {
        CargoAPI cargo = mock(CargoAPI.class);
        when(cargo.getQuantity(eq(CargoAPI.CargoItemType.SPECIAL), any())).thenReturn(count);
        return cargo;
    }

    private static ShipSkillData withIntegrations(String... nodeIds) {
        ShipSkillData shipData = new ShipSkillData();
        for (String nodeId : nodeIds) {
            shipData.integrate(nodeId);
        }
        return shipData;
    }

    @Test
    void usingALogisticsSchematicTakesItFromCargoAndRaisesTheShipsCap() {
        CargoAPI cargo = cargoHolding(2f);
        ShipSkillData shipData = new ShipSkillData();

        assertTrue(LogisticsSchematic.useOn(cargo, shipData));

        verify(cargo).removeItems(CargoAPI.CargoItemType.SPECIAL, LogisticsSchematic.INSTANCE.toSpecialItem(), 1f);
        assertEquals(1, shipData.getExtraLogisticsSlots());
        assertEquals(LogisticsNodes.DEFAULT_CAP + 1, LogisticsNodes.cap(shipData));
        assertFalse(shipData.isBlank());
    }

    @Test
    void withNoLogisticsSchematicInCargoNothingChanges() {
        CargoAPI cargo = cargoHolding(0f);
        ShipSkillData shipData = new ShipSkillData();

        assertFalse(LogisticsSchematic.useOn(cargo, shipData));
        assertFalse(LogisticsSchematic.useOn(null, shipData));

        verify(cargo, never()).removeItems(any(), any(), eq(1f));
        assertEquals(0, shipData.getExtraLogisticsSlots());
    }

    @Test
    void aDeintegrationSchematicRemovesEveryIntegrationAndRefundsWhatTheyCost() {
        CargoAPI cargo = cargoHolding(1f);
        ShipSkillData shipData = withIntegrations("a_1", "b_1", "c_1");
        int refund = IntegratedNodes.costOfLast(3, 3);
        assertEquals(refund, DeintegrationSchematic.refundFor(shipData));

        assertEquals(refund, DeintegrationSchematic.useOn(cargo, shipData));

        verify(cargo).removeItems(CargoAPI.CargoItemType.SPECIAL, DeintegrationSchematic.INSTANCE.toSpecialItem(), 1f);
        assertEquals(Set.of(), shipData.getIntegratedNodeIds());
        assertEquals(0, DeintegrationSchematic.refundFor(shipData));
    }

    @Test
    void aDeintegrationSchematicIsKeptWhenTheShipHasNoIntegrationsOrNoneIsHeld() {
        CargoAPI emptyCargo = cargoHolding(0f);
        CargoAPI cargo = cargoHolding(1f);
        ShipSkillData integrated = withIntegrations("a_1");

        assertEquals(0, DeintegrationSchematic.useOn(cargo, new ShipSkillData()));
        assertEquals(0, DeintegrationSchematic.useOn(emptyCargo, integrated));
        assertEquals(0, DeintegrationSchematic.useOn(null, integrated));

        verify(cargo, never()).removeItems(any(), any(), eq(1f));
        assertEquals(Set.of("a_1"), integrated.getIntegratedNodeIds());
    }

    @Test
    void siteFindsScaleTheChanceByTheMatchedRefitSchematicShare() {
        assertEquals(0.5f * SkillTreeSchematicDrops.matchedTierShare(), SkillTreeSchematicDrops.siteFindChance(0.5f, 1f), 1e-6f);
    }

    @Test
    void battleDropsScaleWithDeploymentPointsAndRegularFleetsGetTheirShare() {
        BattleLootRates.Rate rate = new BattleLootRates.Rate(0.032f, LootCurve.LINEAR, 1f);
        List<FleetLoss> regular = List.of(new FleetLoss(1000f, 1f, 0f, FleetLootRules.LEVEL_SCALED, 1f));
        List<FleetLoss> chart = List.of(
                new FleetLoss(1000f, 1f, 0f, FleetLootRules.ownLedger(LootMultipliers.NONE), 1f));

        assertEquals(0.16f, SkillTreeSchematicDrops.expectedBattleDrops(regular, rate, LEVEL_ONE_SHARE), 1e-5f);
        assertEquals(0.32f, SkillTreeSchematicDrops.expectedBattleDrops(chart, rate, LEVEL_ONE_SHARE), 1e-5f);
        assertEquals(0f, SkillTreeSchematicDrops.expectedBattleDrops(regular, null, LEVEL_ONE_SHARE));
        for (SkillTreeSchematicDrops drop : SkillTreeSchematicDrops.values()) {
            assertEquals(0, drop.rollBattle(List.of(), LEVEL_ONE_SHARE, new Random(1)));
        }
    }

    @Test
    void battleDropsReadTheSchematicNode() {
        BattleLootRates.Rate rate = new BattleLootRates.Rate(0.032f, LootCurve.LINEAR, 1f);
        List<FleetLoss> moreSchematics = List.of(new FleetLoss(1000f, 1f, 0f,
                FleetLootRules.ownLedger(new LootMultipliers(ItemChances.BASE.plusPercent(DropType.SCHEMATIC, 50f), 1f)), 1f));
        List<FleetLoss> moreHullItems = List.of(new FleetLoss(1000f, 1f, 0f,
                FleetLootRules.ownLedger(new LootMultipliers(ItemChances.BASE.plusPercent(DropType.HULL_ITEM, 50f), 1f)), 1f));

        assertEquals(0.48f, SkillTreeSchematicDrops.expectedBattleDrops(moreSchematics, rate, LEVEL_ONE_SHARE), 1e-5f);
        assertEquals(0.32f, SkillTreeSchematicDrops.expectedBattleDrops(moreHullItems, rate, LEVEL_ONE_SHARE), 1e-5f);
    }
}
