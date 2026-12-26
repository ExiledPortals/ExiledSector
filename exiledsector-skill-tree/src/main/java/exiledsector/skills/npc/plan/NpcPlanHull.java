package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.combat.ShieldAPI.ShieldType;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import exiledsector.SpecTraits;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcHullFrame;

public record NpcPlanHull(HullSize hullSize, boolean shielded, boolean phase, NpcHullFrame hullFrame, float maxSpeed) {

    public static NpcPlanHull of(ShipHullSpecAPI hullSpec) {
        ShieldType shieldType = hullSpec.getShieldType();
        boolean shielded = SpecTraits.hasShields(shieldType);
        NpcHullFrame hullFrame = new NpcHullFrame(false, false, hullSpec.getFighterBays(), false, NpcHullFrame.slotWeightsOf(hullSpec));
        ShipHullSpecAPI.EngineSpecAPI engineSpec = hullSpec.getEngineSpec();
        float maxSpeed = engineSpec == null ? 0f : engineSpec.getMaxSpeed();
        return new NpcPlanHull(hullSpec.getHullSize(), shielded, hullSpec.isPhase(), hullFrame, maxSpeed);
    }

    public int fighterBays() {
        return hullFrame.fighterBays();
    }

    public float slotWeight(NpcWeaponFamily family) {
        return family.slotWeightIn(hullFrame);
    }

    public float mountShare(NpcWeaponFamily family) {
        if (family == NpcWeaponFamily.STRIKECRAFT) {
            return fighterBays() > 0 ? 1f : 0f;
        }
        float hullMountWeight = hullFrame.hullMountWeight();
        return hullMountWeight <= 0f ? 0f : slotWeight(family) / hullMountWeight;
    }
}
