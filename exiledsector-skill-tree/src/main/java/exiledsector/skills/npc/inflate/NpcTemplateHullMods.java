package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.impl.campaign.ids.Tags;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.skills.hullmod.InstalledHullMods;
import exiledsector.skills.npc.ship.NpcHullMods;

import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

public record NpcTemplateHullMods(Set<String> mainHull, Set<String> modules) {

    public NpcTemplateHullMods {
        mainHull = Collections.unmodifiableSet(new TreeSet<>(mainHull));
        modules = Collections.unmodifiableSet(new TreeSet<>(modules));
    }

    public static NpcTemplateHullMods of(ShipVariantAPI template) {
        if (template == null) {
            return new NpcTemplateHullMods(Set.of(), Set.of());
        }
        Set<String> moduleHullMods = new TreeSet<>();
        for (String moduleSlotId : template.getStationModules().keySet()) {
            moduleHullMods.addAll(offeredFor(template.getModuleVariant(moduleSlotId)));
        }
        return new NpcTemplateHullMods(offeredFor(template), moduleHullMods);
    }

    public Set<String> all() {
        Set<String> all = new TreeSet<>(mainHull);
        all.addAll(modules);
        return all;
    }

    public boolean offers(String hullModId, boolean fittingMainHull) {
        return (fittingMainHull ? mainHull : modules).contains(hullModId);
    }

    public static ShipVariantAPI templateOf(FleetMemberAPI member) {
        ShipVariantAPI variant = member.getVariant();
        if (variant == null || variant.getOriginalVariant() == null) {
            return variant;
        }
        ShipVariantAPI original = Global.getSettings().getVariant(variant.getOriginalVariant());
        return original != null ? original : variant;
    }

    static Set<String> offeredFor(ShipVariantAPI variant) {
        Set<String> offered = new TreeSet<>();
        if (variant == null) {
            return offered;
        }
        offered.addAll(NpcHullMods.of(variant).removable());
        for (String sModId : variant.getSMods()) {
            if (!variant.getSModdedBuiltIns().contains(sModId) && !InstalledHullMods.isInstalledBySkillTree(variant, sModId)) {
                offered.add(sModId);
            }
        }
        offered.remove(SkillTreeHullMod.ID);
        return offered;
    }

    public static void restorePermanent(ShipVariantAPI fitted, ShipVariantAPI template) {
        if (fitted == null || template == null) {
            return;
        }
        for (String hullModId : template.getPermaMods()) {
            if (keepsAsPermanent(template, hullModId) && !fitted.getPermaMods().contains(hullModId)) {
                fitted.addPermaMod(hullModId, false);
            }
        }
        for (String moduleSlotId : template.getStationModules().keySet()) {
            restorePermanent(fitted.getModuleVariant(moduleSlotId), template.getModuleVariant(moduleSlotId));
        }
    }

    private static boolean keepsAsPermanent(ShipVariantAPI template, String hullModId) {
        boolean builtIn = template.getHullSpec() != null && template.getHullSpec().isBuiltInMod(hullModId);
        return !builtIn && !template.getSMods().contains(hullModId) && !isDMod(hullModId) && !SkillTreeHullMod.ID.equals(hullModId)
                && !InstalledHullMods.isInstalledBySkillTree(template, hullModId);
    }

    private static boolean isDMod(String hullModId) {
        HullModSpecAPI hullMod = Global.getSettings().getHullModSpec(hullModId);
        return hullMod != null && hullMod.hasTag(Tags.HULLMOD_DMOD);
    }
}
