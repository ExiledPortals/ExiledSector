package exiledsector.charts.officer.scar;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import exiledsector.charts.effect.ChartFleetMembers;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

public final class Scars {

    private Scars() {
    }

    public static void grant(CampaignFleetAPI fleet, String flagshipMemberId, Map<String, Integer> scars) {
        if (fleet == null || flagshipMemberId == null) {
            return;
        }
        ScarMemory.write(fleet.getMemoryWithoutUpdate(), flagshipMemberId, scars);
        reinstall(fleet);
    }

    public static void grantRunScars(CampaignFleetAPI fleet, String flagshipMemberId, Map<String, Integer> runScars) {
        if (fleet == null || flagshipMemberId == null) {
            return;
        }
        ScarMemory.writeRunScars(fleet.getMemoryWithoutUpdate(), flagshipMemberId, runScars);
        reinstall(fleet);
        if (fleet.getFleetData() != null) {
            fleet.getFleetData().setSyncNeeded();
            fleet.getFleetData().syncIfNeeded();
        }
    }

    public static void reinstall(CampaignFleetAPI fleet) {
        if (fleet != null && !ScarMemory.fleetScars(fleet.getMemoryWithoutUpdate()).isEmpty()) {
            ChartFleetMembers.installSkillTreeHullMod(fleet);
        }
    }

    public static Map<String, Integer> scarsOf(CampaignFleetAPI fleet) {
        return fleet == null ? Map.of() : ScarMemory.scars(fleet.getMemoryWithoutUpdate());
    }

    public static String flagshipIdOf(CampaignFleetAPI fleet) {
        return fleet == null ? null : ScarMemory.flagshipId(fleet.getMemoryWithoutUpdate());
    }

    public static List<String> withEffectsOn(HullFacts hull) {
        List<String> scarIds = new ArrayList<>();
        for (ScarRow row : ScarTable.rows()) {
            boolean hasEffects = hull == null ? !row.effects().isEmpty() : !row.fittingEffects(hull).isEmpty();
            if (hasEffects && !ScarTable.FALLBACK_SCAR_ID.equals(row.id())) {
                scarIds.add(row.id());
            }
        }
        return scarIds;
    }

    public static Map<String, Integer> withScar(Map<String, Integer> scars, String scarId) {
        Map<String, Integer> added = new LinkedHashMap<>(scars == null ? Map.of() : scars);
        if (scarId != null) {
            added.merge(scarId, 1, Integer::sum);
        }
        return added;
    }

    public static String pickAfterBattle(String flagshipMemberId, Map<String, Integer> currentScars, HullFacts hull) {
        return pickAfterBattle(ScarBattleResults.take(flagshipMemberId), currentScars, hull);
    }

    public static String pickAfterBattle(ScarEvidence evidence, Map<String, Integer> currentScars, HullFacts hull) {
        return evidence == null ? ScarTable.FALLBACK_SCAR_ID : ScarScoring.pick(evidence, ScarTable.rows(), currentScars, hull);
    }

    public static String pickAfterChallengeLoss(Map<String, Integer> currentScars, HullFacts hull, Random random) {
        return ScarChallengePick.pick(currentScars, hull, random);
    }

    public static String dModFor(String scarId, List<String> currentDMods, HullFacts hull, Random random) {
        return ScarDMods.pick(ScarTable.row(scarId), currentDMods, hull, random);
    }

    public static int extraLevels(Map<String, Integer> scars) {
        return ScarLevels.extraLevels(scars);
    }
}
