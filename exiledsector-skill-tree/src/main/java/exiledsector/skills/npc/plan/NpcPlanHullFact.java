package exiledsector.skills.npc.plan;

import exiledsector.skills.npc.identity.NpcWeaponFamily;

public enum NpcPlanHullFact {
    BAYS("bays"),
    CARRIER("carrier"),
    SHIELD("shield"),
    PHASE("phase"),
    BALLISTIC_SLOTS("ballistic_slots"),
    ENERGY_SLOTS("energy_slots"),
    MISSILE_SLOTS("missile_slots");

    public static final String NOT_PREFIX = "no_";

    private final String id;

    NpcPlanHullFact(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public static NpcPlanHullFact byId(String factId) {
        for (NpcPlanHullFact fact : values()) {
            if (fact.id.equals(factId)) {
                return fact;
            }
        }
        return null;
    }

    boolean heldBy(NpcPlanHull hull) {
        return switch (this) {
            case BAYS -> hull.fighterBays() > 0;
            case CARRIER -> hull.hullFrame().carrierHint();
            case SHIELD -> hull.shielded();
            case PHASE -> hull.phase();
            case BALLISTIC_SLOTS -> hull.slotWeight(NpcWeaponFamily.BALLISTIC) > 0f;
            case ENERGY_SLOTS -> hull.slotWeight(NpcWeaponFamily.NON_BEAM_ENERGY) > 0f;
            case MISSILE_SLOTS -> hull.slotWeight(NpcWeaponFamily.MISSILE) > 0f;
        };
    }
}
