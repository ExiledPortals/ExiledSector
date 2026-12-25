package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemTokens;
import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.campaign.CargoStackAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.items.Item;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemStore;
import exiledsector.items.ItemTypes;
import exiledsector.items.UnresolvedItem;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestWeaponSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class UnlockedWeaponTest {

    @RegisterExtension
    final TestGame game = TestGame.inCampaign();

    @Test
    void theRecordSavesUnderItsOwnAlias() throws Exception {
        UnlockedWeaponFixtures.install();

        Item weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");

        assertEquals("exiledSector.UnlockedWeapon", ItemTypes.supportOf(weapon).saveAlias());
        assertEquals(UnlockedWeapon.class, ItemTypes.supportOf(weapon).itemClass());
    }

    @Test
    void aWeaponWhoseDefinitionWentMissingComesBackWithItsWeaponFields() throws Exception {
        UnlockedWeaponFixtures.install();
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");
        weapon.mountOn("ship");

        UnlockedWeapon restored = new UnlockedWeapon(new UnresolvedItem(weapon));

        assertEquals("lightmortar", restored.baseWeaponId());
        assertEquals("aaa", restored.weaponUid());
        assertEquals("ship", restored.mountedOnShipId());
    }

    @Test
    void commonAndRareWeaponsAreNamedAsModifiedBaseWeapons() throws Exception {
        UnlockedWeaponFixtures.install(TestWeaponSpec.weapon("lightmortar").name("Light Mortar").build());
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa");

        assertEquals("Modified Light Mortar", weapon.displayName().title());
        assertEquals(ItemRarity.COMMON, weapon.displayName().rarity());
    }

    @Test
    void theIconIsTheBaseWeaponsTurretSprite() throws Exception {
        WeaponSpecAPI baseSpec = TestWeaponSpec.weapon("lightmortar").build();
        when(baseSpec.getTurretSpriteName()).thenReturn("graphics/weapons/light_mortar_turret_base.png");
        UnlockedWeaponFixtures.install(baseSpec);

        assertEquals("graphics/weapons/light_mortar_turret_base.png", UnlockedWeaponFixtures.weapon(new ItemStore(), "lightmortar", "aaa").iconPath());
        assertEquals(ItemDefinition.FALLBACK_ICON, UnlockedWeaponFixtures.weapon(new ItemStore(), "removed_gun", "bbb").iconPath());
    }

    @Test
    void aMirroredCopyIsADifferentWeaponWithItsOwnUid() throws Exception {
        UnlockedWeaponFixtures.install();
        ItemStore store = new ItemStore();
        UnlockedWeapon weapon = UnlockedWeaponFixtures.weapon(store, "lightmortar", "aaa");
        weapon.mountOn("ship");

        Item copy = store.addMirrorOf(weapon);

        UnlockedWeapon weaponCopy = (UnlockedWeapon) copy;
        assertEquals("lightmortar", weaponCopy.baseWeaponId());
        assertNotEquals("aaa", weaponCopy.weaponUid());
        assertNull(weaponCopy.mountedOnShipId());
    }

    @Test
    void tokensAreTakenOutOfCargoAndOtherStacksAreLeftAlone() {
        CargoAPI cargo = mock(CargoAPI.class);
        CargoStackAPI token = weaponStack(UnlockedWeaponSpecs.ID_PREFIX + "aaa");
        CargoStackAPI ordinary = weaponStack("lightmortar");

        assertEquals(0, UnlockedItemTokens.absorb(new ItemStore(), cargo, token));
        assertNull(UnlockedItemTokens.absorb(new ItemStore(), cargo, ordinary));
        verify(cargo).removeStack(token);
        verify(cargo, never()).removeStack(ordinary);
        assertTrue(UnlockedItemTokens.isToken(token));
    }

    private static CargoStackAPI weaponStack(String weaponId) {
        CargoStackAPI stack = mock(CargoStackAPI.class);
        when(stack.isWeaponStack()).thenReturn(true);
        when(stack.getData()).thenReturn(weaponId);
        return stack;
    }
}
