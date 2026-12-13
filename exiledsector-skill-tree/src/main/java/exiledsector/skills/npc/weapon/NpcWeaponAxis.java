package exiledsector.skills.npc.weapon;

import exiledsector.data.EnumKeys;

import java.util.List;
import java.util.Map;

public enum NpcWeaponAxis {
    BURST,
    SUSTAIN,
    SHIELD_PRESSURE,
    ARMOUR_CRACKING,
    DISABLE,
    POINT_DEFENSE,
    RANGE,
    STRIKE;

    private static final Map<String, NpcWeaponAxis> AXES_BY_ID = EnumKeys.index(values(), NpcWeaponAxis::id);

    public String id() {
        return EnumKeys.key(this);
    }

    public static NpcWeaponAxis byId(String axisId) {
        return axisId == null ? null : AXES_BY_ID.get(axisId.trim());
    }

    public static List<String> ids() {
        return EnumKeys.keys(NpcWeaponAxis.class);
    }
}
