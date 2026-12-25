package exiledsector.ui.refit;

import com.fs.starfarer.api.campaign.CargoAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.PlayerFleet;
import exiledsector.skills.skilleffect.logistics.FleetWideEffects;
import exiledsector.ExiledSector;
import exiledsector.effectsource.FighterBayOverflow;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.effectsource.UnfitWeapons;
import exiledsector.persistence.ShipRecords;
import exiledsector.persistence.ShipSkillDataManager;
import exiledsector.skills.FittedShipProfile;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.tags.ShipProfile;

public final class ShipEditSession {

    private final FleetMemberAPI member;
    private final ShipVariantAPI variant;
    private int revision;

    public ShipEditSession(FleetMemberAPI member, ShipVariantAPI variant) {
        this.member = member;
        this.variant = variant;
    }

    public FleetMemberAPI member() {
        return member;
    }

    public ShipVariantAPI variant() {
        return variant;
    }

    public ShipSkillData data() {
        return ShipSkillDataManager.get(member.getId());
    }

    public HullSize hullSize() {
        return member.getHullSpec().getHullSize();
    }

    public ShipProfile currentFit() {
        return FittedShipProfile.profile(member.getHullSpec(), variant, data());
    }

    public int revision() {
        return revision;
    }

    public boolean changed(boolean applied) {
        if (!applied) {
            return false;
        }
        revision++;
        if (!sharesParentTree(member, variant)) {
            applyChange(member, variant, PlayerFleet.cargoOrNull());
            return true;
        }
        FleetMemberAPI parent = PlayerFleet.member(ShipRecords.moduleParentId(member.getId()));
        if (parent != null) {
            applyChange(parent, null, PlayerFleet.cargoOrNull());
        }
        return true;
    }

    static boolean sharesParentTree(FleetMemberAPI member, ShipVariantAPI variant) {
        String recordId = member.getId();
        return ShipRecords.isModuleRecordId(recordId) && !recordId.equals(ShipRecords.taggedShipId(variant));
    }

    public static void applyChange(FleetMemberAPI member, ShipVariantAPI editedVariant, CargoAPI returnCargo) {
        ShipVariantAPI changedVariant = editedVariant == null ? member.getVariant() : editedVariant;
        ShipHullSpecAPI hullSpecBefore = changedVariant.getHullSpec();
        ExiledSector.domains().forEach(domain -> domain.memberChanged(member, editedVariant));
        FleetWideEffects.markPhaseFieldStale();
        member.setStatUpdateNeeded(true);
        member.updateStats();
        SkillTreeHullMod.syncHullSpecChanges(member, changedVariant);
        FighterBayOverflow.returnUnhousedWingsAndAnnounce(member, changedVariant, returnCargo);
        UnfitWeapons.returnUnfitWeaponsAndAnnounce(member, changedVariant, returnCargo);
        if (changedVariant.getHullSpec() != hullSpecBefore) {
            RefitShipDisplay.rebuildSlots(member, changedVariant);
        }
    }
}
