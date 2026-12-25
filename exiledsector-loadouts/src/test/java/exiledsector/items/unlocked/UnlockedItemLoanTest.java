package exiledsector.items.unlocked;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@RecordedKitMocks
class UnlockedItemLoanTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    private final ItemStore store = new ItemStore();
    private final List<CargoStackAPI> cargoStacks = new ArrayList<>();
    private CargoAPI cargo;

    @BeforeEach
    void installWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").size(WeaponSize.SMALL).build(),
                TestWeaponSpec.weapon("hellbore").size(WeaponSize.LARGE).build());
        cargo = game.cargo();
        when(cargo.getStacksCopy()).thenReturn(cargoStacks);
    }

    private UnlockedWeapon trackedWeapon(String baseWeaponId, String weaponUid) {
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, baseWeaponId, weaponUid);
        UnlockedWeaponFitting.INSTANCE.specs().track(weapon);
        return weapon;
    }

    private static FleetMemberAPI shipMounting(String shipId, String weaponId) {
        return TestMember.member(shipId).variant(TestVariant.variant().weapon("WS0", TestWeaponSpec.weapon(weaponId).build()).build()).build();
    }

    private CargoStackAPI weaponStack(String weaponId) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.isWeaponStack()).thenReturn(true);
        when(stack.getData()).thenReturn(weaponId);
        cargoStacks.add(stack);
        return stack;
    }

    @Test
    void aWeaponMountedOnAFleetShipIsNotStored() {
        UnlockedWeapon mounted = trackedWeapon("lightmortar", "aaa");
        UnlockedWeapon stored = trackedWeapon("hellbore", "bbb");

        List<UnlockedWeapon> storedWeapons = UnlockedItemLoan.stored(store, List.of(shipMounting("ship", mounted.specId())), UnlockedWeaponFitting.INSTANCE);

        assertEquals(List.of(stored), storedWeapons);
    }

    @Test
    void aWeaponJustTakenOffAFleetShipIsStoredBeforeCustodyCatchesUp() {
        UnlockedWeapon weapon = trackedWeapon("lightmortar", "aaa");
        weapon.mountOn("ship");

        List<UnlockedWeapon> storedWeapons = UnlockedItemLoan.stored(store, List.of(shipMounting("ship", "lightmortar")), UnlockedWeaponFitting.INSTANCE);

        assertEquals(List.of(weapon), storedWeapons);
    }

    @Test
    void aWeaponOnAShipOutsideTheFleetIsNotStored() {
        UnlockedWeapon weapon = trackedWeapon("lightmortar", "aaa");
        weapon.mountOn("mothballed");

        assertEquals(List.of(), UnlockedItemLoan.stored(store, List.of(), UnlockedWeaponFitting.INSTANCE));
    }

    @Test
    void aWeaponWithoutARegisteredSpecIsNotStored() {
        UnlockedWeaponFixtures.weapon(store, "lightmortar", "aaa");

        assertEquals(List.of(), UnlockedItemLoan.stored(store, List.of(), UnlockedWeaponFitting.INSTANCE));
    }

    @Test
    void lendingPutsOneTokenPerStoredWeaponIntoCargo() {
        UnlockedWeapon first = trackedWeapon("lightmortar", "aaa");
        UnlockedWeapon second = trackedWeapon("hellbore", "bbb");

        int lentCount = UnlockedItemLoan.lend(cargo, UnlockedWeaponFitting.INSTANCE, List.of(first, second));

        assertEquals(2, lentCount);
        verify(cargo).addWeapons(first.specId(), 1);
        verify(cargo).addWeapons(second.specId(), 1);
    }

    @Test
    void aWeaponWhoseTokenIsAlreadyInCargoIsNotLentTwice() {
        UnlockedWeapon weapon = trackedWeapon("lightmortar", "aaa");
        weaponStack(weapon.specId());

        assertEquals(0, UnlockedItemLoan.lend(cargo, UnlockedWeaponFitting.INSTANCE, List.of(weapon)));
        verify(cargo, never()).addWeapons(anyString(), anyInt());
    }

    @Test
    void takingBackRemovesEveryTokenAndLeavesOrdinaryWeapons() {
        CargoStackAPI ordinary = weaponStack("lightmortar");
        CargoStackAPI token = weaponStack(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        CargoStackAPI strayToken = weaponStack(UnlockedWeaponSpecs.ID_PREFIX + "unknown");

        int takenCount = UnlockedItemLoan.takeBack(cargo);

        assertEquals(2, takenCount);
        verify(cargo).removeStack(token);
        verify(cargo).removeStack(strayToken);
        verify(cargo, never()).removeStack(ordinary);
    }

    @Test
    void takingBackFromCargoWithoutTokensChangesNothing() {
        weaponStack("lightmortar");

        assertEquals(0, UnlockedItemLoan.takeBack(cargo));
        verify(cargo, never()).removeStack(any());
    }

    @Test
    void onlyStoredWeaponsThatFitTheMountAreCounted() {
        UnlockedWeapon small = trackedWeapon("lightmortar", "aaa");
        UnlockedWeapon large = trackedWeapon("hellbore", "bbb");

        int fittingCount = UnlockedWeaponSpecs.countFitting(List.of(small, large), spec -> spec.getSize() == WeaponSize.SMALL);

        assertEquals(1, fittingCount);
        assertEquals(2, UnlockedWeaponSpecs.countFitting(List.of(small, large), spec -> true));
    }

    @Test
    void weaponsAreLookedUpByTheirSpecId() {
        UnlockedWeapon weapon = trackedWeapon("lightmortar", "aaa");

        assertSame(weapon, UnlockedItemLoan.bySpecId(store.owned(), UnlockedWeapon.class).get(weapon.specId()));
    }
}
