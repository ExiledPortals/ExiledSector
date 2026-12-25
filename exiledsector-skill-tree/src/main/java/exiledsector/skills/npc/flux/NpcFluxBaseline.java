package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.HullMods;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.inflate.NpcFitRoles;
import exiledsector.skills.npc.inflate.NpcShipJobs;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.ship.NpcHullFrame;
import exiledsector.skills.npc.ship.NpcWeaponShare;
import exiledsector.skills.npc.weapon.NpcWeaponProfiles;
import exiledsector.skills.tags.ShipProfile;

import java.util.List;
import java.util.Set;

record NpcFluxBaseline(MutableStat dissipation, MutableStat capacity, NpcFluxCosts costs, NpcFluxBand band, String jobId,
                       Set<NpcWeaponFamily> focusFamilies, List<String> fittedWeaponIds, boolean phase, boolean reservesCapacity) {

    NpcFluxBaseline {
        focusFamilies = Set.copyOf(focusFamilies);
        fittedWeaponIds = List.copyOf(fittedWeaponIds);
    }

    static NpcFluxBaseline of(MemoryAPI fleetMemory, FleetMemberAPI member) {
        ShipVariantAPI fitted = member.getVariant();
        if (fitted == null || fitted.getHullSpec() == null || member.getHullSpec() == null) {
            return null;
        }
        ShipVariantAPI bare = withoutTreeOrGrants(fitted);
        if (bare != fitted) {
            member.setVariant(bare, false, false);
        }
        try {
            member.updateStats();
            MutableShipStatsAPI stats = member.getStats();
            return stats == null || stats.getFluxDissipation() == null ? null : measured(fleetMemory, member, bare, stats);
        } finally {
            if (bare != fitted) {
                member.setVariant(fitted, false, false);
                member.setStatUpdateNeeded(true);
            }
        }
    }

    private static NpcFluxBaseline measured(MemoryAPI fleetMemory, FleetMemberAPI member, ShipVariantAPI bare, MutableShipStatsAPI bareStats) {
        String jobId = NpcShipJobs.stored(fleetMemory, member);
        NpcBuildIdentity focus = NpcBuildIdentity.focusOf(NpcWeaponShare.of(bare), NpcHullFrame.of(member, ShipProfile.of(member)));
        boolean phase = bare.getHullSpec().isPhase();
        NpcFluxBand band = NpcFluxBand.of(focus.frame(), NpcPhaseCloak.of(bare.getHullSpec(), bareStats), bare.hasHullMod(HullMods.SAFETYOVERRIDES),
                jobId, NpcFitRoles.stored(fleetMemory, member));
        return new NpcFluxBaseline(bareStats.getFluxDissipation().createCopy(), bareStats.getFluxCapacity().createCopy(), NpcFluxCosts.of(bareStats),
                band, jobId, NpcShipSlot.focusFamiliesOf(member, bare), NpcWeaponProfiles.fittedWeaponIds(bare), phase,
                NpcGrantedAuraReservation.reservesCapacity(fleetMemory, member));
    }

    private static ShipVariantAPI withoutTreeOrGrants(ShipVariantAPI fitted) {
        List<String> treeInstalledTags = fitted.getTags().stream().filter(tag -> tag.startsWith(InstalledHullMods.TAG_PREFIX)).toList();
        if (!fitted.hasHullMod(SkillTreeHullMod.ID) && treeInstalledTags.isEmpty()) {
            return fitted;
        }
        ShipVariantAPI bare = fitted.clone();
        bare.removeMod(SkillTreeHullMod.ID);
        for (String treeInstalledTag : treeInstalledTags) {
            String hullModId = treeInstalledTag.substring(InstalledHullMods.TAG_PREFIX.length());
            bare.removePermaMod(hullModId);
            bare.removeMod(hullModId);
            bare.removeTag(treeInstalledTag);
        }
        return bare;
    }
}
