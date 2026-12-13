package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcWeaponShareTest {

    private static final ShipProfile CARRIER = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.FRONT).fighterBays(4)
            .weaponKinds(EnumSet.of(WeaponKind.BALLISTIC)).build();

    private static final float ROAMING_RANGE = 4000f;

    private static ShipVariantAPI variantWith(WingRole... roles) {
        float[] ranges = new float[roles.length];
        Arrays.fill(ranges, ROAMING_RANGE);
        return variantWith(roles, ranges);
    }

    private static ShipVariantAPI variantWithRanges(float... ranges) {
        WingRole[] roles = new WingRole[ranges.length];
        Arrays.fill(roles, WingRole.FIGHTER);
        return variantWith(roles, ranges);
    }

    private static ShipVariantAPI variantWith(WingRole[] roles, float[] ranges) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        List<String> wingIds = new ArrayList<>();
        for (int wingIndex = 0; wingIndex < roles.length; wingIndex++) {
            FighterWingSpecAPI wing = mock(FighterWingSpecAPI.class);
            when(wing.getRole()).thenReturn(roles[wingIndex]);
            when(wing.getRange()).thenReturn(ranges[wingIndex]);
            when(variant.getWing(wingIndex)).thenReturn(wing);
            wingIds.add("wing" + wingIndex);
        }
        when(variant.getWings()).thenReturn(wingIds);
        when(variant.getFittedWeaponSlots()).thenReturn(List.of());
        return variant;
    }

    @Test
    void bomberWingShareCountsBomberWingsOverFittedWings() {
        assertEquals(0.25f, NpcWeaponShare.of(variantWith(WingRole.BOMBER, WingRole.FIGHTER, WingRole.INTERCEPTOR, WingRole.SUPPORT))
                .bomberWingShare(), 1e-6f);
    }

    @Test
    void carriersWithoutMostlyBombersHaveNonBomberWings() {
        NpcWeaponShare mixed = NpcWeaponShare.of(variantWith(WingRole.BOMBER, WingRole.FIGHTER));
        NpcWeaponShare bombers = NpcWeaponShare.of(variantWith(WingRole.BOMBER, WingRole.BOMBER, WingRole.FIGHTER));

        assertEquals(1f, NpcRoleFact.NON_BOMBER_WINGS.valueFor(CARRIER, mixed));
        assertEquals(0f, NpcRoleFact.NON_BOMBER_WINGS.valueFor(CARRIER, bombers));
    }

    @Test
    void escortWingShareCountsWingsWithNoEngagementRange() {
        assertEquals(0.75f, NpcWeaponShare.of(variantWithRanges(0f, 0f, 0f, ROAMING_RANGE)).escortWingShare(), 1e-6f);
    }

    @Test
    void carriersWithMostlyEscortWingsHaveEscortWingsAndOthersRoamingWings() {
        NpcWeaponShare escorts = NpcWeaponShare.of(variantWithRanges(0f, 0f, ROAMING_RANGE));
        NpcWeaponShare evenSplit = NpcWeaponShare.of(variantWithRanges(0f, ROAMING_RANGE));
        NpcWeaponShare noWings = NpcWeaponShare.of(variantWithRanges());

        assertEquals(List.of(1f, 0f), List.of(NpcRoleFact.ESCORT_WINGS.valueFor(CARRIER, escorts), NpcRoleFact.ROAMING_WINGS.valueFor(CARRIER, escorts)));
        assertEquals(List.of(0f, 1f), List.of(NpcRoleFact.ESCORT_WINGS.valueFor(CARRIER, evenSplit), NpcRoleFact.ROAMING_WINGS.valueFor(CARRIER, evenSplit)));
        assertEquals(List.of(0f, 1f), List.of(NpcRoleFact.ESCORT_WINGS.valueFor(CARRIER, noWings), NpcRoleFact.ROAMING_WINGS.valueFor(CARRIER, noWings)));
    }

    @Test
    void shipsWithoutFighterBaysHaveNeitherWingFact() {
        ShipProfile gunship = ShipProfileFixture.of(HullSize.CRUISER, ShieldType.FRONT).weaponKinds(EnumSet.of(WeaponKind.BALLISTIC)).build();

        assertEquals(List.of(0f, 0f), List.of(NpcRoleFact.ESCORT_WINGS.valueFor(gunship, NpcWeaponShare.NONE),
                NpcRoleFact.ROAMING_WINGS.valueFor(gunship, NpcWeaponShare.NONE)));
    }

    private static ShipVariantAPI armed(WeaponType weaponType, WeaponSize weaponSize, int count) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        List<String> slotIds = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            WeaponSpecAPI weaponSpec = mock(WeaponSpecAPI.class);
            when(weaponSpec.getType()).thenReturn(weaponType);
            when(weaponSpec.getSize()).thenReturn(weaponSize);
            when(weaponSpec.getDamageType()).thenReturn(DamageType.HIGH_EXPLOSIVE);
            when(variant.getWeaponSpec("slot" + i)).thenReturn(weaponSpec);
            slotIds.add("slot" + i);
        }
        when(variant.getFittedWeaponSlots()).thenReturn(slotIds);
        when(variant.getWings()).thenReturn(List.of());
        return variant;
    }

    @Test
    void moduleWeaponsCountTowardTheParentsShareSinceModulesShareItsWeaponNodes() {
        ShipVariantAPI parent = armed(WeaponType.BALLISTIC, WeaponSize.MEDIUM, 1);
        ShipVariantAPI module = armed(WeaponType.MISSILE, WeaponSize.MEDIUM, 3);
        when(parent.getModuleSlots()).thenReturn(List.of("module"));
        when(parent.getModuleVariant("module")).thenReturn(module);

        NpcWeaponShare share = NpcWeaponShare.of(parent);

        assertEquals(0.75f, share.of(WeaponKind.MISSILE), 1e-6f);
        assertEquals(6f, share.offensiveMounts(WeaponKind.MISSILE).total(), 1e-6f);
        assertEquals(8f, share.fittedMountWeight(), 1e-6f);
    }
}
