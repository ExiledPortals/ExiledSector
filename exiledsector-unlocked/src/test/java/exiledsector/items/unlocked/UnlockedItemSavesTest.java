package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Submarkets;
import com.thoughtworks.xstream.XStream;
import exiledsector.TestSaves;
import exiledsector.items.ItemStore;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFitting;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.testkit.RecordedKitMocks;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class UnlockedItemSavesTest {

    private static final String UID = "aaa";
    private static final String SPEC_ID = UnlockedWeaponSpecs.specId(UID);
    private static final String BASE_ID = "lightmortar";

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();

    @BeforeEach
    void installWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon(BASE_ID).build());
    }

    @AfterEach
    void restoreSavedDesigns() {
        UnlockedItemSaves.useSavedDesigns(sector -> Map.of());
    }

    private static ShipVariantAPI variantMounting(String... weaponIds) {
        TestVariant variant = TestVariant.variant();
        for (int slotIndex = 0; slotIndex < weaponIds.length; slotIndex++) {
            variant.weapon("WS" + slotIndex, TestWeaponSpec.weapon(weaponIds[slotIndex]).build());
        }
        return variant.build();
    }

    private void strip(List<FleetMemberAPI> ownedMembers, List<FleetMemberAPI> otherMembers, Map<String, ShipVariantAPI> savedDesigns) {
        UnlockedItemSaves.strip(store, new UnlockedItemSaves.Scope(ownedMembers, otherMembers, savedDesigns, List.of()));
    }

    private void restore(Map<String, FleetMemberAPI> ownedMembersById, Map<String, ShipVariantAPI> savedDesigns) {
        UnlockedItemSaves.restore(store, ownedMembersById, savedDesigns);
    }

    @Test
    void aMountedWeaponIsSavedAsItsBaseWeaponAndComesBackAfterTheSave() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        ShipVariantAPI variant = variantMounting(SPEC_ID);
        FleetMemberAPI ship = TestMember.member("ship").variant(variant).build();

        strip(List.of(ship), List.of(), Map.of());

        assertEquals(BASE_ID, variant.getWeaponId("WS0"));
        assertEquals("ship", weapon.mountedOnShipId());

        restore(Map.of("ship", ship), Map.of());

        assertEquals(SPEC_ID, variant.getWeaponId("WS0"));
        assertEquals("ship", weapon.mountedOnShipId());
        assertTrue(weapon.takeStrippedMounts().isEmpty());
    }

    @Test
    void aWeaponOnAModuleIsStrippedAndRestoredOnThatModule() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        ShipVariantAPI moduleVariant = variantMounting(SPEC_ID);
        FleetMemberAPI station = TestMember.member("station").variant(TestVariant.variant().module("MODULE", moduleVariant).build()).build();

        strip(List.of(station), List.of(), Map.of());

        assertEquals(BASE_ID, moduleVariant.getWeaponId("WS0"));

        restore(Map.of("station", station), Map.of());

        assertEquals(SPEC_ID, moduleVariant.getWeaponId("WS0"));
        assertEquals("station", weapon.mountedOnShipId());
    }

    @Test
    void aWeaponWhoseShipIsGoneOnLoadKeepsTheBaseWeaponAndGoesToStorage() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        FleetMemberAPI ship = TestMember.member("ship").variant(variantMounting(SPEC_ID)).build();
        strip(List.of(ship), List.of(), Map.of());

        restore(Map.of(), Map.of());

        assertNull(weapon.mountedOnShipId());
        assertTrue(weapon.takeStrippedMounts().isEmpty());
    }

    @Test
    void aSlotRefittedSinceTheSaveIsLeftAloneAndTheWeaponGoesToStorage() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        ShipVariantAPI variant = variantMounting(SPEC_ID);
        FleetMemberAPI ship = TestMember.member("ship").variant(variant).build();
        strip(List.of(ship), List.of(), Map.of());
        variant.addWeapon("WS0", "heavymortar");

        restore(Map.of("ship", ship), Map.of());

        assertEquals("heavymortar", variant.getWeaponId("WS0"));
        assertNull(weapon.mountedOnShipId());
    }

    @Test
    void aWeaponWhoseBaseWeaponIsGoneIsTakenOffInsteadOfSavedUnderItsPrivateId() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "removed_gun", UID);
        ShipVariantAPI variant = variantMounting(SPEC_ID);

        strip(List.of(TestMember.member("ship").variant(variant).build()), List.of(), Map.of());

        assertNull(variant.getWeaponId("WS0"));
        assertTrue(weapon.takeStrippedMounts().isEmpty());
    }

    @Test
    void anUnrecordedPrivateIdOnAnOwnedShipIsTakenOff() {
        ShipVariantAPI variant = variantMounting(SPEC_ID, BASE_ID);

        strip(List.of(TestMember.member("ship").variant(variant).build()), List.of(), Map.of());

        assertNull(variant.getWeaponId("WS0"));
        assertEquals(BASE_ID, variant.getWeaponId("WS1"));
    }

    @Test
    void aShipThePlayerNoLongerOwnsLosesTheWeaponWhichGoesToStorage() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        weapon.mountOn("sold");
        ShipVariantAPI soldVariant = variantMounting(SPEC_ID);

        strip(List.of(), List.of(TestMember.member("sold").variant(soldVariant).build()), Map.of());

        assertNull(soldVariant.getWeaponId("WS0"));
        assertNull(weapon.mountedOnShipId());
    }

    @Test
    void aSavedShipDesignIsSavedWithTheBaseWeaponAndRestoredAfterwards() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        ShipVariantAPI design = variantMounting(SPEC_ID);

        strip(List.of(), List.of(), Map.of("design_variant", design));

        assertEquals(BASE_ID, design.getWeaponId("WS0"));

        restore(Map.of(), Map.of("design_variant", design));

        assertEquals(SPEC_ID, design.getWeaponId("WS0"));
        assertNull(weapon.mountedOnShipId());
    }

    @Test
    void aShipInStorageAndLentTokensAreHandledThroughTheSector() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        ShipVariantAPI storedVariant = variantMounting(SPEC_ID);
        FleetMemberAPI storedShip = TestMember.member("stored").variant(storedVariant).build();
        CargoStackAPI token = weaponStack(SPEC_ID);
        CargoStackAPI ordinary = weaponStack(BASE_ID);
        when(game.cargo().getStacksCopy()).thenReturn(List.of(token, ordinary));
        when(game.playerFleetData().getMembersListCopy()).thenReturn(List.of());
        storageHolding(storedShip);
        ShipVariantAPI npcVariant = variantMounting(SPEC_ID);
        npcFleetWith(TestMember.member("npc").variant(npcVariant).build());

        UnlockedItemSaves.strip(store, UnlockedItemSaves.scope(game.sector()));

        assertEquals(BASE_ID, storedVariant.getWeaponId("WS0"));
        assertNull(npcVariant.getWeaponId("WS0"));
        verify(game.cargo()).removeStack(token);
        verify(game.cargo(), never()).removeStack(ordinary);

        restore(Map.of("stored", storedShip), Map.of());

        assertEquals(SPEC_ID, storedVariant.getWeaponId("WS0"));
        assertEquals("stored", weapon.mountedOnShipId());
    }

    @Test
    void theStrippedMountsSurviveASaveUnderStableNames() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, BASE_ID, UID);
        FleetMemberAPI station = TestMember.member("station").variant(TestVariant.variant().module("MODULE", variantMounting(SPEC_ID)).build()).build();
        strip(List.of(station), List.of(), Map.of());
        XStream xstream = TestSaves.withItemAliases();
        new UnlockedItemsDomain().configureXStream(xstream);

        String xml = xstream.toXML(weapon);
        UnlockedWeapon loaded = (UnlockedWeapon) xstream.fromXML(xml);

        assertTrue(xml.contains("exiledSector.StrippedWeaponMount"), xml);
        assertFalse(xml.contains("exiledsector.items.weapon"), xml);
        StrippedMount strippedMount = loaded.takeStrippedMounts().get(0);
        assertEquals("station", strippedMount.hostId());
        assertEquals("MODULE", strippedMount.moduleSlotId());
        assertEquals("WS0", strippedMount.slotId());
        assertFalse(strippedMount.savedDesign());
    }

    private void storageHolding(FleetMemberAPI storedShip) {
        FleetDataAPI mothballed = mock(FleetDataAPI.class);
        when(mothballed.getMembersListCopy()).thenReturn(List.of(storedShip));
        CargoAPI storageCargo = mock(CargoAPI.class);
        when(storageCargo.getMothballedShips()).thenReturn(mothballed);
        SubmarketAPI storage = mock(SubmarketAPI.class);
        when(storage.getSpecId()).thenReturn(Submarkets.SUBMARKET_STORAGE);
        when(storage.getCargoNullOk()).thenReturn(storageCargo);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSubmarketsCopy()).thenReturn(List.of(storage));
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarketsCopy()).thenReturn(List.of(market));
        when(game.sector().getEconomy()).thenReturn(economy);
    }

    private void npcFleetWith(FleetMemberAPI member) {
        FleetDataAPI fleetData = mock(FleetDataAPI.class);
        when(fleetData.getMembersListCopy()).thenReturn(List.of(member));
        CampaignFleetAPI npcFleet = mock(CampaignFleetAPI.class);
        when(npcFleet.getFleetData()).thenReturn(fleetData);
        LocationAPI location = mock(LocationAPI.class);
        when(location.getFleets()).thenReturn(List.of(npcFleet));
        when(game.sector().getAllLocations()).thenReturn(List.of(location));
    }

    private static CargoStackAPI weaponStack(String weaponId) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.isWeaponStack()).thenReturn(true);
        when(stack.getData()).thenReturn(weaponId);
        return stack;
    }
}
