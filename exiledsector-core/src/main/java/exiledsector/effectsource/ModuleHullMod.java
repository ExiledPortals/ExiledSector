package exiledsector.effectsource;

import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.DamageTakenCaps;
import exiledsector.skills.DescribedEffects;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.EffectTotals;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatFloors;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.ui.VanillaText;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

public class ModuleHullMod extends BaseHullMod {

    public static final String ID = "exiledSector_module";
    static final String MOD_ID_PREFIX = "exiledSector_moduleShare_";
    private static final float TOOLTIP_SECTION_PAD = 10f;
    private static final float TOOLTIP_LINE_PAD = 3f;
    private static final String TOOLTIP_BULLET = "    - ";
    private static final int MAX_TOOLTIP_LINES = 25;

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        applyBeforeCreation(stats, ShipEffectSources.all());
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI module, String id) {
        applyAfterCreation(module, ShipEffectSources.all());
    }

    @Override
    public void applyEffectsToFighterSpawnedByShip(ShipAPI fighter, ShipAPI module, String id) {
        applyToFighter(fighter, module, ShipEffectSources.all());
    }

    static void applyBeforeCreation(MutableShipStatsAPI stats, List<ShipEffectSource> sources) {
        ModuleParent parent = parentOf(stats.getFleetMember(), stats.getVariant());
        if (parent == null) return;

        Map<SkillEffect, Float> totals = moduleTotals(parent, stats.getVariant(), sources);
        String modIdPrefix = modIdPrefix(parent);
        applyTotals(stats, totals, modIdPrefix, false);
        applyTotals(stats, totals, modIdPrefix, true);
        FluxReservation.apply(stats, totals);
        sources.forEach(source -> source.applyToModule(parent.context(), stats));
        StatFloors.apply(stats);
    }

    static void applyAfterCreation(ShipAPI module, List<ShipEffectSource> sources) {
        ModuleParent parent = parentOf(module.getMutableStats().getFleetMember(), module.getVariant());
        if (parent == null) return;

        String modIdPrefix = modIdPrefix(parent);
        Map<SkillEffect, Float> totals = moduleTotals(parent, module.getVariant(), sources);
        finishModule(module, totals, modIdPrefix, SkillEffect::reshapesDealtDamage);
        finishModule(module, totals, modIdPrefix, effect -> !effect.reshapesDealtDamage() && !effect.readsFinalDealtDamage());
        finishModule(module, totals, modIdPrefix, SkillEffect::readsFinalDealtDamage);
        sources.forEach(source -> source.afterModuleCreation(parent.context(), module));
    }

    static void applyToFighter(ShipAPI fighter, ShipAPI module, List<ShipEffectSource> sources) {
        ModuleParent parent = parentOf(module.getMutableStats().getFleetMember(), module.getVariant());
        if (parent == null) return;

        String modIdPrefix = modIdPrefix(parent);
        moduleTotals(parent, module.getVariant(), sources)
                .forEach((effect, magnitude) -> effect.applyToFighterSpawnedByShip(fighter, module, modIdPrefix + effect.name(), magnitude));
        sources.forEach(source -> source.applyToModuleFighter(parent.context(), fighter, module));
    }

    private static void finishModule(ShipAPI module, Map<SkillEffect, Float> totals, String modIdPrefix, Predicate<SkillEffect> inThisPass) {
        totals.forEach((effect, magnitude) -> {
            if (inThisPass.test(effect)) {
                effect.applyAfterShipCreation(module, modIdPrefix + effect.name(), magnitude);
            }
        });
    }

    private static ModuleParent parentOf(FleetMemberAPI moduleMember, ShipVariantAPI moduleVariant) {
        return ShipRecords.taggedTree(moduleVariant) == null ? ModuleParents.find(moduleMember, moduleVariant) : null;
    }

    private static Map<SkillEffect, Float> moduleTotals(ModuleParent parent, ShipVariantAPI moduleVariant, List<ShipEffectSource> sources) {
        Map<SkillEffect, Float> sums = new LinkedHashMap<>();
        for (ShipEffectSource source : sources) {
            source.moduleContributions(parent.context(), parent.resolvedTree(), moduleVariant).forEach((effect, total) ->
                    sums.merge(effect, total, (sum, sourceTotal) -> EffectTotals.combined(effect, sum, sourceTotal)));
        }
        Map<SkillEffect, Float> totals = EffectTotals.permanentTotals(sums);
        return DamageTakenCaps.capped(totals, DamageTakenCaps.reachedBy(totals));
    }

    private static void applyTotals(MutableShipStatsAPI stats, Map<SkillEffect, Float> totals, String modIdPrefix, boolean afterOtherEffects) {
        totals.forEach((effect, magnitude) -> {
            if (effect.appliesAfterOtherEffects() == afterOtherEffects) {
                effect.apply(stats, modIdPrefix + effect.name(), magnitude);
            }
        });
    }

    private static String modIdPrefix(ModuleParent parent) {
        return MOD_ID_PREFIX + parent.memberId() + "_";
    }

    @Override
    public boolean canBeAddedOrRemovedNow(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) {
        return false;
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        if (ship == null || isForModSpec) return;
        ModuleParent parent = parentOf(SkillTreeHullMod.memberOf(ship), ship.getVariant());
        if (parent == null) return;

        List<ShipEffectSource> sources = ShipEffectSources.all();
        Map<SkillEffect, Float> totals = moduleTotals(parent, ship.getVariant(), sources);
        I18n.forGameText(() -> {
            sources.forEach(source -> source.describeModule(tooltip, parent.context(), parent.resolvedTree(), ship.getVariant()));
            renderBonuses(tooltip, totals, hullSize);
        });
    }

    static void renderBonuses(TooltipMakerAPI tooltip, Map<SkillEffect, Float> totals, HullSize hullSize) {
        List<SkillTypeEffect> shown = new ArrayList<>();
        totals.forEach((effect, total) -> {
            float shownTotal = EffectTotals.shownTotal(total);
            if (shownTotal != 0f) {
                shown.add(new SkillTypeEffect(effect, shownTotal));
            }
        });
        List<DescribedEffects.Line> lines = DescribedEffects.of(shown, hullSize);
        if (lines.isEmpty()) {
            VanillaText.addPara(tooltip, Translation.styled("hullmod.exiledSector_module.noBonuses"), TOOLTIP_SECTION_PAD, Misc.getGrayColor());
            return;
        }
        VanillaText.addPara(tooltip, Translation.styled("hullmod.exiledSector_module.bonuses"), TOOLTIP_SECTION_PAD, Misc.getTextColor());
        int shownCount = Math.min(lines.size(), MAX_TOOLTIP_LINES);
        for (DescribedEffects.Line line : lines.subList(0, shownCount)) {
            DescriptionLine described = new DescriptionLine(line.text(), line.effect().effect().invertsDescriptionColours());
            VanillaText.addPara(tooltip, StyledText.of(TOOLTIP_BULLET).append(described.display()), TOOLTIP_LINE_PAD, Misc.getTextColor());
        }
        if (shownCount < lines.size()) {
            VanillaText.addPara(tooltip, Translation.msg("hullmod.exiledSector_module.more").count(lines.size() - shownCount).styled(),
                    TOOLTIP_LINE_PAD, Misc.getGrayColor());
        }
    }
}
