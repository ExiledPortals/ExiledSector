package exiledsector.skills.npc.modpool;

import java.util.Locale;

public enum ModArchetype {
    WEAPON_PACK,
    VANILLA_LIKE_FACTION,
    FAR_FROM_VANILLA_FACTION,
    HULL_PACK,
    SCRIPT_HEAVY;

    public String label() {
        return name().toLowerCase(Locale.ROOT).replace('_', ' ');
    }
}
