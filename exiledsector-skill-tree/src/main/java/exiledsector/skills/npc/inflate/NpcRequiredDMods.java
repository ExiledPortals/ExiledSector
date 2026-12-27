package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.skills.npc.plan.NpcBuildaround;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.TreeSet;

final class NpcRequiredDMods {

    private NpcRequiredDMods() {
    }

    static void install(FleetMemberAPI member, int dModCount, Random random) {
        ShipVariantAPI variant = member.getVariant();
        if (dModCount == NpcBuildaround.ANY_D_MODS || variant == null || member.isStation()) {
            return;
        }
        int missingDMods = dModCount - DModManager.getNumDMods(variant);
        if (missingDMods > 0) {
            DModManager.setDHull(variant);
            DModManager.addDMods(member, true, missingDMods, random);
            return;
        }
        for (String dModId : removableDMods(variant)) {
            if (DModManager.getNumDMods(variant) <= dModCount) {
                return;
            }
            DModManager.removeDMod(variant, dModId);
        }
    }

    private static List<String> removableDMods(ShipVariantAPI variant) {
        List<String> removable = new ArrayList<>();
        for (String hullModId : new TreeSet<>(variant.getPermaMods())) {
            HullModSpecAPI hullMod = Global.getSettings().getHullModSpec(hullModId);
            if (hullMod != null && hullMod.hasTag(Tags.HULLMOD_DMOD) && !variant.getHullSpec().isBuiltInMod(hullModId)) {
                removable.add(hullModId);
            }
        }
        return removable;
    }
}
