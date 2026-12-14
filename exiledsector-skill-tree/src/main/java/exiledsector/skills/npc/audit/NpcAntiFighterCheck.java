package exiledsector.skills.npc.audit;

import java.util.List;
import java.util.Random;

final class NpcAntiFighterCheck implements NpcAuditCheck {

    static final String ID = "anti_fighter";
    static final float MIN_COVER_PER_SHIP = 1.5f;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public float shortfall(NpcAuditedFleet fleet) {
        float cover = 0f;
        for (NpcAuditShip ship : fleet.ships()) {
            NpcAuditArmament armament = ship.armament();
            cover += armament.pointDefense() + armament.flak() + armament.interceptorWings() * NpcPointDefenseCheck.INTERCEPTOR_WING_COVER;
        }
        return Math.max(0f, MIN_COVER_PER_SHIP * fleet.ships().size() - cover);
    }

    @Override
    public List<NpcAuditRepair> repairsFor(NpcAuditedFleet fleet, Random random) {
        return NpcPointDefenseCheck.weaponRepairs(fleet, ID);
    }
}
