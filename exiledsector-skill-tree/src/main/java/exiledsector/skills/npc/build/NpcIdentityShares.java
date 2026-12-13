package exiledsector.skills.npc.build;

import exiledsector.skills.SkillType;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcWeaponFamily;

import java.util.EnumMap;
import java.util.Map;

final class NpcIdentityShares {

    static final float DEFICIT_PRESSURE_PER_NODE = 0.25f;
    static final float MAX_DEFICIT_PRESSURE = 3f;
    private static final float NO_PRESSURE = 1f;

    private final NpcBuildIdentity identity;
    private final int supplementCap;
    private final Map<NpcWeaponFamily, Float> focusShares;
    private final Map<NpcDefenceLayer, Float> layerShares;
    private final Map<NpcWeaponFamily, Integer> nodesByFocusFamily = new EnumMap<>(NpcWeaponFamily.class);
    private final Map<NpcDefenceLayer, Integer> nodesByLayer = new EnumMap<>(NpcDefenceLayer.class);
    private int chargedNodes;
    private int supplementNodes;

    NpcIdentityShares(NpcBuildIdentity identity, int budgetNodes) {
        this.identity = identity;
        this.supplementCap = (int) Math.floor(budgetNodes * identity.supplements().shareCap());
        this.focusShares = identity.focusShares();
        this.layerShares = identity.layerShares();
    }

    void record(SkillType chargedType) {
        if (chargedType == null) {
            return;
        }
        chargedNodes++;
        identity.focusFamiliesServedBy(chargedType).forEach(family -> nodesByFocusFamily.merge(family, 1, Integer::sum));
        identity.layersServedBy(chargedType).forEach(layer -> nodesByLayer.merge(layer, 1, Integer::sum));
        if (identity.familyFit(chargedType) == NpcBuildIdentity.FamilyFit.SUPPLEMENT) {
            supplementNodes++;
        }
    }

    boolean supplementRoomLeft() {
        return supplementNodes < supplementCap;
    }

    float pressure(SkillType candidateType) {
        float deficitNodes = 0f;
        for (NpcWeaponFamily family : identity.focusFamiliesServedBy(candidateType)) {
            deficitNodes = Math.max(deficitNodes, deficit(focusShares.get(family), nodesByFocusFamily.getOrDefault(family, 0)));
        }
        for (NpcDefenceLayer layer : identity.layersServedBy(candidateType)) {
            deficitNodes = Math.max(deficitNodes, deficit(layerShares.get(layer), nodesByLayer.getOrDefault(layer, 0)));
        }
        return Math.min(MAX_DEFICIT_PRESSURE, NO_PRESSURE + DEFICIT_PRESSURE_PER_NODE * deficitNodes);
    }

    private float deficit(float minimumShare, int axisNodes) {
        return Math.max(0f, minimumShare * chargedNodes - axisNodes);
    }
}
