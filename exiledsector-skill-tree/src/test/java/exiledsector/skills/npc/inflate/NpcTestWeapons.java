package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.WeaponAPI.AIHints;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.impl.campaign.fleets.DefaultFleetInflater.AvailableWeaponImpl;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import com.fs.starfarer.api.plugins.AutofitPlugin.AvailableWeapon;

import java.util.Arrays;
import java.util.EnumSet;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

final class NpcTestWeapons {

    static final float SHORT_RANGE = 400f;
    static final float MIDDLE_RANGE = 700f;
    static final float LONG_RANGE = 1000f;

    private NpcTestWeapons() {
    }

    static WeaponSpecAPI weapon(String weaponId, float maxRange, int ordnancePoints, AIHints... hints) {
        WeaponSpecAPI weapon = mock(WeaponSpecAPI.class);
        when(weapon.getWeaponId()).thenReturn(weaponId);
        when(weapon.getMaxRange()).thenReturn(maxRange);
        when(weapon.getType()).thenReturn(WeaponType.BALLISTIC);
        when(weapon.getSize()).thenReturn(WeaponSize.SMALL);
        when(weapon.getAIHints()).thenReturn(hints.length == 0 ? EnumSet.noneOf(AIHints.class) : EnumSet.copyOf(Arrays.asList(hints)));
        when(weapon.getOrdnancePointCost(any(), any())).thenReturn((float) ordnancePoints);
        return weapon;
    }

    static WeaponSpecAPI weapon(String weaponId, float maxRange, AIHints... hints) {
        return weapon(weaponId, maxRange, 5, hints);
    }

    static AvailableWeapon available(WeaponSpecAPI weapon) {
        return new AvailableWeaponImpl(weapon, 1000);
    }
}
