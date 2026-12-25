package exiledsector.skills.npc.grant;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.skills.skilleffect.SkillEffect;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public final class NpcGrantWriter {

    private final NpcGrantOrigin origin;
    private final NpcShipGrants.Builder fleetWide = new NpcShipGrants.Builder();
    private final Map<String, NpcShipGrants.Builder> byMemberId = new LinkedHashMap<>();

    NpcGrantWriter(NpcGrantOrigin origin) {
        this.origin = origin;
    }

    public NpcGrantWriter fleetNodes(Collection<String> nodeIds) {
        nodeIds.forEach(fleetWide::node);
        return this;
    }

    public NpcGrantWriter fleetEffects(Map<SkillEffect, Float> effects) {
        effects.forEach(fleetWide::effect);
        return this;
    }

    public NpcGrantWriter memberNodes(String memberId, Collection<String> nodeIds) {
        nodeIds.forEach(member(memberId)::node);
        return this;
    }

    public NpcGrantWriter memberEffects(String memberId, Map<SkillEffect, Float> effects) {
        effects.forEach(member(memberId)::effect);
        return this;
    }

    public NpcGrantWriter memberAura(String memberId, String hullItemId) {
        member(memberId).aura(hullItemId);
        return this;
    }

    public NpcGrantWriter memberElite(String memberId) {
        member(memberId).elite();
        return this;
    }

    private NpcShipGrants.Builder member(String memberId) {
        return byMemberId.computeIfAbsent(memberId, id -> new NpcShipGrants.Builder());
    }

    public boolean isEmpty() {
        return built().isEmpty();
    }

    public void writeTo(CampaignFleetAPI fleet) {
        if (fleet == null) {
            return;
        }
        NpcGrantRecord recorded = NpcGrants.recorded(fleet);
        NpcGrants.store(fleet.getMemoryWithoutUpdate(), recorded.replacing(built()));
        NpcGrants.installSkillTreeHullMod(fleet);
    }

    public NpcGrantSet built() {
        Map<String, NpcShipGrants> builtByMemberId = new LinkedHashMap<>();
        byMemberId.forEach((memberId, grants) -> {
            NpcShipGrants built = grants.build();
            if (!built.isEmpty()) {
                builtByMemberId.put(memberId, built);
            }
        });
        return new NpcGrantSet(origin, fleetWide.build(), builtByMemberId);
    }
}
