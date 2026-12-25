package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.campaign.econ.EconomyAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.campaign.econ.SubmarketAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.items.ItemStore;
import exiledsector.items.weapon.UnlockedWeapon;
import exiledsector.items.weapon.UnlockedWeaponFixtures;
import exiledsector.items.weapon.UnlockedWeaponSpecs;
import exiledsector.items.UnresolvedItem;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestMember;
import exiledsector.testkit.TestVariant;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnlockedItemCustodyTest {

    private static final String UID = "aaa";
    private static final String SPEC_ID = UnlockedWeaponSpecs.ID_PREFIX + UID;

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();
    private final List<UnlockedWeapon> releasedFromUnownedShips = new ArrayList<>();

    @BeforeEach
    void installWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").build());
    }

    private static ShipVariantAPI variantMounting(String... weaponIds) {
        TestVariant variant = TestVariant.variant();
        for (int slotIndex = 0; slotIndex < weaponIds.length; slotIndex++) {
            variant.weapon("WS" + slotIndex, TestWeaponSpec.weapon(weaponIds[slotIndex]).build());
        }
        return variant.build();
    }

    private void reconcile(Set<String> lostShipIds, FleetMemberAPI... ownedMembers) {
        UnlockedItemCustody.reconcile(List.of(ownedMembers), lostShipIds, store, unlocked -> releasedFromUnownedShips.add((UnlockedWeapon) unlocked));
    }

    @Test
    void aWeaponFoundOnAnOwnedShipIsRecordedAsMountedThere() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        FleetMemberAPI ship = TestMember.member("ship").variant(variantMounting(SPEC_ID)).build();

        reconcile(Set.of(), ship);

        assertEquals("ship", weapon.mountedOnShipId());
        assertEquals("ship", UnlockedItemCustody.INSTANCE.hostShipId(weapon));
    }

    @Test
    void aWeaponMountedTwiceStaysOnlyOnItsPreviousHost() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("second");
        ShipVariantAPI firstVariant = variantMounting(SPEC_ID);
        ShipVariantAPI secondVariant = variantMounting(SPEC_ID);
        FleetMemberAPI first = TestMember.member("first").variant(firstVariant).build();
        FleetMemberAPI second = TestMember.member("second").variant(secondVariant).build();

        reconcile(Set.of(), first, second);

        assertNull(firstVariant.getWeaponId("WS0"));
        assertEquals(SPEC_ID, secondVariant.getWeaponId("WS0"));
        assertEquals("second", weapon.mountedOnShipId());
    }

    @Test
    void aWeaponOnAModuleCountsAsMountedOnTheShip() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        ShipVariantAPI carrier = TestVariant.variant().module("MODULE", variantMounting(SPEC_ID)).build();

        reconcile(Set.of(), TestMember.member("station").variant(carrier).build());

        assertEquals("station", weapon.mountedOnShipId());
    }

    @Test
    void aWeaponOnAShipLostInCombatIsDestroyed() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("lost");

        reconcile(Set.of("lost"));

        assertFalse(store.owned().contains(weapon));
    }

    @Test
    void aWeaponMountedInTheRefitScreenAndLostBeforeTheNextReconcileIsDestroyed() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("previous");
        FleetMemberAPI previous = TestMember.member("previous").variant(variantMounting()).build();
        FleetMemberAPI lost = TestMember.member("lost").variant(variantMounting(SPEC_ID)).build();

        UnlockedItemCustody.noteFleetMounts(List.of(previous, lost), store);
        reconcile(Set.of("lost"), previous);

        assertFalse(store.owned().contains(weapon));
    }

    @Test
    void aWeaponTakenOffInTheRefitScreenIsNotedAsStoredButOneOnAShipOutsideTheFleetKeepsItsHost() {
        UnlockedWeapon takenOff = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        takenOff.mountOn("ship");
        UnlockedWeapon inStorage = UnlockedWeaponFixtures.weapon(store, "lightmortar", "bbb");
        inStorage.mountOn("mothballed");

        UnlockedItemCustody.noteFleetMounts(List.of(TestMember.member("ship").variant(variantMounting()).build()), store);

        assertNull(takenOff.mountedOnShipId());
        assertEquals("mothballed", inStorage.mountedOnShipId());
    }

    @Test
    void aWeaponOnAShipNoLongerOwnedReturnsToStorage() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("sold");

        reconcile(new HashSet<>());

        assertTrue(store.owned().contains(weapon));
        assertNull(weapon.mountedOnShipId());
        assertEquals(List.of(weapon), releasedFromUnownedShips);
    }

    @Test
    void aWeaponTakenOffAnOwnedShipReturnsToStorageWithoutSearchingMarkets() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("ship");

        reconcile(Set.of(), TestMember.member("ship").variant(variantMounting()).build());

        assertNull(weapon.mountedOnShipId());
        assertTrue(releasedFromUnownedShips.isEmpty());
    }

    @Test
    void aRecoveredWreckKeepsItsWeapon() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("lost");
        FleetMemberAPI recovered = TestMember.member("recovered").variant(variantMounting(SPEC_ID)).build();

        reconcile(Set.of("lost"), recovered);

        assertTrue(store.owned().contains(weapon));
        assertEquals("recovered", weapon.mountedOnShipId());
    }

    @Test
    void anUnlockedWeaponIdWithoutARecordIsClearedFromTheSlot() {
        ShipVariantAPI variant = variantMounting(UnlockedWeaponSpecs.ID_PREFIX + "stranger", "lightmortar");

        reconcile(Set.of(), TestMember.member("ship").variant(variant).build());

        assertNull(variant.getWeaponId("WS0"));
        assertEquals("lightmortar", variant.getWeaponId("WS1"));
    }

    @Test
    void aWeaponWhoseDefinitionIsMissingStaysMounted() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        store.replace(weapon, new UnresolvedItem(weapon));
        ShipVariantAPI variant = variantMounting(SPEC_ID);

        reconcile(Set.of(), TestMember.member("ship").variant(variant).build());

        assertEquals(SPEC_ID, variant.getWeaponId("WS0"));
    }

    @Test
    void movingAShipRecordCarriesItsMountedWeaponsAlong() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(ItemStore.get(), "lightmortar", UID);
        weapon.mountOn("wreck");

        UnlockedItemCustody.INSTANCE.moveShip("wreck", "recovered");

        assertEquals("recovered", weapon.mountedOnShipId());
    }

    @Test
    void clearingASoldShipsWeaponLeavesSubmarketsWithoutCargoUntouched() {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", UID);
        weapon.mountOn("sold");
        ShipVariantAPI soldVariant = variantMounting(SPEC_ID);
        FleetMemberAPI soldShip = TestMember.member("sold").variant(soldVariant).build();
        FleetDataAPI mothballed = mock(FleetDataAPI.class);
        when(mothballed.getMembersListCopy()).thenReturn(List.of(soldShip));
        CargoAPI openCargo = mock(CargoAPI.class);
        when(openCargo.getMothballedShips()).thenReturn(mothballed);
        SubmarketAPI open = mock(SubmarketAPI.class);
        when(open.getCargoNullOk()).thenReturn(openCargo);
        SubmarketAPI neverOpened = mock(SubmarketAPI.class);
        MarketAPI market = mock(MarketAPI.class);
        when(market.getSubmarketsCopy()).thenReturn(List.of(open, neverOpened));
        EconomyAPI economy = mock(EconomyAPI.class);
        when(economy.getMarketsCopy()).thenReturn(List.of(market));
        when(game.sector().getEconomy()).thenReturn(economy);

        UnlockedItemCustody.INSTANCE.reconcileFittings(Map.of(), Set.of(), store);

        assertNull(soldVariant.getWeaponId("WS0"));
        verify(neverOpened, never()).getCargo();
        verify(open, never()).getCargo();
    }
}
