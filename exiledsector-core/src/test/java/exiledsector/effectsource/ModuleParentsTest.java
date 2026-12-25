package exiledsector.effectsource;

import com.fs.starfarer.api.GameState;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ModuleParentsTest {

    @RegisterExtension
    final TestGame game = new TestGame();

    private static FleetMemberAPI member(String id, ShipVariantAPI variant, FleetDataAPI fleetData) {
        return TestMember.member(id).variant(variant).fleetData(fleetData).build();
    }

    private static ShipVariantAPI parentOf(ShipVariantAPI module) {
        return TestVariant.variant().module("WS0001", module).build();
    }

    private static ShipEffectContext parentContext(String parentMemberId) {
        ShipVariantAPI parentVariant = parentOf(TestVariant.create());
        return new ShipEffectContext(new ShipSkillData(), member(parentMemberId, parentVariant, null), parentVariant, HullSize.CRUISER);
    }

    @Test
    void inCombatTheModuleFindsTheParentRegisteredUnderItsTag() {
        game.combat();
        ShipEffectContext parentContext = parentContext("parent");
        ResolvedTree parentTree = mock(ResolvedTree.class);
        ModuleParents.register(parentContext, parentTree);
        ShipVariantAPI module = TestVariant.linkedModule("parent");

        ModuleParent parent = ModuleParents.find(member("temp", module, null), module);

        assertNotNull(parent);
        assertSame(parentContext, parent.context());
        assertSame(parentTree, parent.resolvedTree());
        assertEquals("parent", parent.memberId());
        assertNull(ModuleParents.find(member("temp", TestVariant.linkedModule("someone-else"), null), TestVariant.linkedModule("someone-else")));
    }

    @Test
    void onlyParentsWithModuleSlotsAreRegistered() {
        CombatEngineAPI engine = game.engine();
        ShipVariantAPI plainVariant = TestVariant.create();

        ModuleParents.register(new ShipEffectContext(new ShipSkillData(), member("plain", plainVariant, null), plainVariant, HullSize.CRUISER),
                mock(ResolvedTree.class));

        assertNull(engine.getCustomData().get(ModuleParents.COMBAT_REGISTRY_KEY));
    }

    @Test
    void inARefitModuleTabTheParentIsTheFleetMemberNamedByTheTag() {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        ShipVariantAPI parentVariant = parentOf(TestVariant.linkedModule("parent"));
        FleetMemberAPI parentMember = member("parent", parentVariant, fleetData);
        FleetMemberAPI otherMember = member("other", TestVariant.create(), fleetData);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(otherMember, parentMember));
        ShipVariantAPI module = TestVariant.linkedModule("parent");

        ModuleParent parent;
        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            parent = ModuleParents.find(member("stand-in", module, fleetData), module);
        }

        assertNotNull(parent);
        assertSame(parentMember, parent.context().member());
        assertSame(parentVariant, parent.context().variant());
        assertNotNull(parent.resolvedTree());
    }

    @Test
    void noTagNoMemberAFleetMembersOwnShipOrAMissingParentGiveNoParent() {
        game.combat();
        ModuleParents.register(parentContext("parent"), mock(ResolvedTree.class));
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        ShipVariantAPI ejectedShip = TestVariant.linkedModule("parent");
        FleetMemberAPI ejectedMember = member("ejected", ejectedShip, fleetData);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(ejectedMember));
        ShipVariantAPI untagged = TestVariant.create();
        ShipVariantAPI linked = TestVariant.linkedModule("parent");

        assertNull(ModuleParents.find(member("temp", untagged, null), untagged));
        assertNull(ModuleParents.find(null, linked));
        assertNull(ModuleParents.find(ejectedMember, ejectedShip));
        assertNull(ModuleParents.find(member("stand-in", linked, fleetData), linked));
    }

    @Test
    void anEngineLeftOverFromAnEarlierBattleIsIgnoredOutsideCombat() {
        CombatEngineAPI staleEngine = game.engine();
        game.global().when(Global::getCurrentState).thenReturn(GameState.CAMPAIGN);

        ModuleParents.register(parentContext("parent"), mock(ResolvedTree.class));

        assertNull(staleEngine.getCustomData().get(ModuleParents.COMBAT_REGISTRY_KEY));
    }

    @Test
    void aModuleWithItsOwnTreeFindsItsPlayerParentByRecordOrByTheDockedShipItHolds() {
        ShipVariantAPI moduleTree = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + ShipRecords.moduleRecordId("parent", "WS0001")).build();
        ShipVariantAPI dockedShip = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "docked").build();
        ShipVariantAPI strayModuleTree = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + ShipRecords.moduleRecordId("gone", "WS0001")).build();
        FleetMemberAPI parentMember = member("parent", parentOf(dockedShip), game.playerFleetData());
        ShipVariantAPI ownShip = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "own").build();
        FleetMemberAPI ownMember = member("own", ownShip, game.playerFleetData());
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(ownMember, parentMember));

        assertSame(parentMember, ModuleParents.playerParentOfOwnTree(moduleTree));
        assertSame(parentMember, ModuleParents.playerParentOfOwnTree(dockedShip));
        assertNull(ModuleParents.playerParentOfOwnTree(strayModuleTree));
        assertNull(ModuleParents.playerParentOfOwnTree(ownShip));
        assertNull(ModuleParents.playerParentOfOwnTree(TestVariant.create()));
    }

    @Test
    void aModuleWithItsOwnRecordAndNoLinkFindsItsParentMemberInCombatAndInTheRefit() {
        ShipVariantAPI moduleTree = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + ShipRecords.moduleRecordId("parent", "WS0001")).build();
        FleetMemberAPI refitParent = member("parent", parentOf(moduleTree), game.playerFleetData());
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(refitParent));

        assertSame(refitParent, ModuleParents.parentOfOwnTree(moduleTree));

        game.combat();
        ShipEffectContext combatParent = parentContext("parent");
        ModuleParents.register(combatParent, mock(ResolvedTree.class));

        assertSame(combatParent.member(), ModuleParents.parentOfOwnTree(moduleTree));
    }

    @Test
    void shipsWithoutAModuleLinkOrAnOwnRecordHaveNoParentOfOwnTree() {
        ShipVariantAPI unrecordedModule = TestVariant.linkedModule("parent");
        ShipVariantAPI fleetShip = TestVariant.variant().tags(ShipRecords.SHIP_TAG_PREFIX + "own").build();

        assertNull(ModuleParents.parentOfOwnTree(unrecordedModule));
        assertNull(ModuleParents.parentOfOwnTree(fleetShip));
        assertNull(ModuleParents.parentOfOwnTree(null));
    }

    @Test
    void aModuleWithoutFleetDataFindsAnUnregisteredParentInThePlayerFleetInAndOutOfCombat() {
        ShipVariantAPI module = TestVariant.linkedModule("parent");
        ShipVariantAPI parentVariant = parentOf(module);
        FleetMemberAPI parentMember = member("parent", parentVariant, game.playerFleetData());
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of(parentMember));
        ShipVariantAPI strayModule = TestVariant.linkedModule("someone-else");

        try (MockedStatic<ShipSkillDataManager> records = Mockito.mockStatic(ShipSkillDataManager.class)) {
            ModuleParent beforeCombat = ModuleParents.find(member("simulator", module, null), module);
            assertNotNull(beforeCombat);
            assertSame(parentMember, beforeCombat.context().member());
            assertSame(parentVariant, beforeCombat.context().variant());
            assertNull(ModuleParents.find(member("codex", strayModule, null), strayModule));

            game.combat();
            ModuleParent inCombat = ModuleParents.find(member("simulator", module, null), module);
            assertNotNull(inCombat);
            assertSame(parentMember, inCombat.context().member());
            assertSame(inCombat, ModuleParents.find(member("fighter-launch", module, null), module));
            assertNull(ModuleParents.find(member("enemy", strayModule, null), strayModule));
        }
    }
}
