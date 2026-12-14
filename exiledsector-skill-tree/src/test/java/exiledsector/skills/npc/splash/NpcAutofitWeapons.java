package exiledsector.skills.npc.splash;

import com.fs.starfarer.api.combat.WeaponAPI.WeaponSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.testkit.TestWeaponSlot;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

public final class NpcAutofitWeapons {

    public static final float FRONT_ARC = 10f;

    private NpcAutofitWeapons() {
    }

    public static WeaponSlotAPI slot(String slotId, WeaponType slotType, WeaponSize slotSize, float lengthwise) {
        return slot(slotId, slotType, slotSize, lengthwise, 0f, 0f, FRONT_ARC);
    }

    public static WeaponSlotAPI slot(String slotId, WeaponType slotType, WeaponSize slotSize, float lengthwise, float sideways, float angle,
                                     float arc) {
        WeaponSlotAPI slot = TestWeaponSlot.slot(slotId).type(slotType).size(slotSize).at(lengthwise, sideways).angle(angle).arc(arc).build();
        when(slot.weaponFits(any())).thenAnswer(call -> {
            WeaponSpecAPI weapon = call.getArgument(0);
            return weapon.getSize() == slotSize && fits(slotType, weapon.getType());
        });
        return slot;
    }

    private static boolean fits(WeaponType slotType, WeaponType weaponType) {
        return switch (slotType) {
            case UNIVERSAL -> true;
            case HYBRID -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.ENERGY;
            case COMPOSITE -> weaponType == WeaponType.BALLISTIC || weaponType == WeaponType.MISSILE;
            case SYNERGY -> weaponType == WeaponType.ENERGY || weaponType == WeaponType.MISSILE;
            default -> slotType == weaponType;
        };
    }
}
