package exiledsector.skills.npc.elite;

import java.util.List;

public record NpcEliteModifiers(List<String> auraHullItemIds, boolean criticalStrikes) {

    public static final NpcEliteModifiers NONE = new NpcEliteModifiers(List.of(), false);

    public NpcEliteModifiers {
        auraHullItemIds = auraHullItemIds == null ? List.of() : List.copyOf(auraHullItemIds);
    }

    public boolean auraShip() {
        return !auraHullItemIds.isEmpty();
    }
}
