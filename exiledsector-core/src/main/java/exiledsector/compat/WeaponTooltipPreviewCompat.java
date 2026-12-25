package exiledsector.compat;

import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.ui.refit.RefitShipDisplay;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

public final class WeaponTooltipPreviewCompat {

    public static final String MOD_ID = "weapon_tooltip_preview";
    public static final List<String> TESTED_VERSIONS = List.of("0.4.3");
    public static final CompatTarget TARGET = new CompatTarget("Weapon Tooltip Preview", List.of(MOD_ID), TESTED_VERSIONS, List::of);
    private static final Map<FleetMemberAPI, PreviewRecord> PREVIEW_RECORDS = new WeakHashMap<>();

    private WeaponTooltipPreviewCompat() {
    }

    public static ShipSkillData refitRecordFor(FleetMemberAPI previewMember) {
        boolean mayBeCopy = previewMember != null && previewMember.getFleetData() != null && previewMember.getCaptain() != null
                && TARGET.isEnabled();
        return mayBeCopy ? refitRecordFor(previewMember, RefitShipDisplay.shownMember()) : null;
    }

    static ShipSkillData refitRecordFor(FleetMemberAPI previewMember, FleetMemberAPI refitMember) {
        ShipSkillData refitRecord = copiedFrom(previewMember, refitMember) ? ShipRecords.resolve(refitMember, refitMember.getVariant()) : null;
        if (refitRecord == null) {
            return null;
        }
        PreviewRecord previewRecord = PREVIEW_RECORDS.get(previewMember);
        if (previewRecord == null || !previewRecord.copies(refitRecord)) {
            previewRecord = new PreviewRecord(refitRecord, refitRecord.revision(), refitRecord.previewCopy());
            PREVIEW_RECORDS.put(previewMember, previewRecord);
        }
        return previewRecord.copiedRecord();
    }

    private static boolean copiedFrom(FleetMemberAPI previewMember, FleetMemberAPI refitMember) {
        FleetDataAPI fleetData = previewMember.getFleetData();
        return refitMember != null && refitMember != previewMember && refitMember.getFleetData() == fleetData
                && refitMember.getCaptain() == previewMember.getCaptain() && sameBaseHull(refitMember, previewMember)
                && !fleetData.getMembersListCopy().contains(previewMember);
    }

    private static boolean sameBaseHull(FleetMemberAPI refitMember, FleetMemberAPI previewMember) {
        ShipHullSpecAPI refitHull = refitMember.getHullSpec();
        ShipHullSpecAPI previewHull = previewMember.getHullSpec();
        return refitHull != null && previewHull != null && Objects.equals(refitHull.getBaseHullId(), previewHull.getBaseHullId());
    }

    private record PreviewRecord(ShipSkillData refitRecord, int refitRevision, ShipSkillData copiedRecord) {

        boolean copies(ShipSkillData currentRefitRecord) {
            return refitRecord == currentRefitRecord && refitRevision == currentRefitRecord.revision();
        }
    }
}
