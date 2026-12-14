package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcOrdnance;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Set;

record NpcFluxBaseline(MutableStat dissipation, NpcFluxCosts costs, NpcFluxBand band, String jobId, Set<NpcWeaponFamily> focusFamilies,
                       List<String> fittedWeaponIds, boolean phase, boolean reservesCapacity, float spareOrdnance) {

    NpcFluxBaseline {
        focusFamilies = Set.copyOf(focusFamilies);
        fittedWeaponIds = List.copyOf(fittedWeaponIds);
    }

    private record BareFlux(MutableStat dissipation, NpcFluxCosts costs) {
    }

    static NpcFluxBaseline of(MemoryAPI fleetMemory, FleetMemberAPI member, NpcOrdnance ordnance) {
        ShipVariantAPI fitted = member.getVariant();
        if (fitted == null || fitted.getHullSpec() == null || member.getHullSpec() == null) {
            return null;
        }
        BareFlux bare = measureWithoutTreeOrGrants(member, fitted);
        if (bare == null) {
            return null;
        }
        String jobId = NpcShipJobs.stored(fleetMemory, member);
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(fitted), NpcHullFrame.of(member, ShipProfile.of(member)));
        boolean phase = fitted.getHullSpec().isPhase();
        NpcFluxBand band = NpcFluxBand.of(focus.frame(), phase, fitted.hasHullMod(HullMods.SAFETYOVERRIDES), jobId,
                NpcFitRoles.stored(fleetMemory, member));
        return new NpcFluxBaseline(bare.dissipation(), bare.costs(), band, jobId, focus.focusFamilies(),
                NpcWeaponProfiles.fittedWeaponIds(fitted), phase, NpcGrantedAuraReservation.reservesCapacity(fleetMemory, member), ordnance.spareOrdnance(fitted));
    }

    private static BareFlux measureWithoutTreeOrGrants(FleetMemberAPI member, ShipVariantAPI fitted) {
        boolean carriesSkillTreeHullMod = fitted.hasHullMod(SkillTreeHullMod.ID);
        if (carriesSkillTreeHullMod) {
            ShipVariantAPI bare = fitted.clone();
            bare.removeMod(SkillTreeHullMod.ID);
            member.setVariant(bare, false, false);
        }
        try {
            member.updateStats();
            MutableShipStatsAPI stats = member.getStats();
            return stats == null || stats.getFluxDissipation() == null ? null
                    : new BareFlux(stats.getFluxDissipation().createCopy(), NpcFluxCosts.of(stats));
        } finally {
            if (carriesSkillTreeHullMod) {
                member.setVariant(fitted, false, false);
                member.setStatUpdateNeeded(true);
            }
        }
    }
}
