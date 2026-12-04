package exiledsector.skills.npc.ship;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import com.fs.starfarer.api.loading.WingRole;
import exiledsector.skills.tags.ShipProfile;
import exiledsector.skills.tags.ShipProfileFixture;
import exiledsector.skills.tags.WeaponKind;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class NpcWeaponShareTest {

    private static final ShipProfile CARRIER = ShipProfileFixture.of(HullSize.CAPITAL_SHIP, ShieldType.FRONT).fighterBays(4)
            .weaponKinds(EnumSet.of(WeaponKind.BALLISTIC)).build();

    private static ShipVariantAPI variantWith(WingRole... roles) {
        ShipVariantAPI variant = mock(ShipVariantAPI.class);
        List<String> wingIds = new ArrayList<>();
        for (int wingIndex = 0; wingIndex < roles.length; wingIndex++) {
            FighterWingSpecAPI wing = mock(FighterWingSpecAPI.class);
            when(wing.getRole()).thenReturn(roles[wingIndex]);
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
}
