package exiledsector.effects;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.CampaignUIAPI.CoreUITradeMode;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.BaseHullMod;
import com.fs.starfarer.api.combat.HullModFleetEffect;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import exiledsector.i18n.Translation;
import exiledsector.skills.AffinitySteps;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.StatBaseline;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatFloors;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.skills.skilleffect.fighter.AffinityStrikecraft;
import exiledsector.skills.skilleffect.logistics.FleetWideEffects;
import exiledsector.skills.skilleffect.logistics.PlayerFleetConditionScript;
import exiledsector.skills.skilleffect.shield.ConcordShieldBacking;
import exiledsector.skills.skilleffect.shield.ConcordShieldSwap;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSwap;
import exiledsector.skills.skilleffect.shipsystem.SystemSwapBacking;
import exiledsector.skills.skilleffect.weapon.SlotConversionBacking;
import exiledsector.skills.skilleffect.weapon.WeaponSlotConversion;
import exiledsector.ExiledSector;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.persistence.ShipRecords;
import exiledsector.skills.ShipSkillData;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class SkillTreeHullMod extends BaseHullMod implements HullModFleetEffect {

    public static final String ID = "exiledSector_core";

    private static final float TOOLTIP_WIDTH = 480f;
    private static final int DISPLAY_SORT_ORDER = 0;
    private static final String COMBAT_PLAN_KEY = "exiledSector_combatPlan";

    @Override
    public void applyEffectsBeforeShipCreation(HullSize hullSize, MutableShipStatsAPI stats, String id) {
        List<ShipEffectSource> sources = ShipEffectSources.all();
        applyResolved(hullSize, stats, sources);
        sources.forEach(source -> source.applyToShip(stats));
    }

    private static void applyResolved(HullSize hullSize, MutableShipStatsAPI stats, List<ShipEffectSource> sources) {
        FleetMemberAPI member = stats.getFleetMember();
        ShipVariantAPI variant = stats.getVariant();
        ShipSkillData shipData = ShipRecords.resolve(member, variant);
        if (shipData == null) {
            if (!isOpCostPass(stats)) {
                restoreVariantRewrites(variant);
            }
            return;
        }
        if (!shipData.isNpcBuild() && ShipRecords.savedTreeOutOfReach(member, variant)) {
            FighterBayOverflow.keepBaysForFittedWings(stats, variant);
        }

        ShipEffectContext context = new ShipEffectContext(shipData, member, variant, hullSize);
        sources.forEach(source -> source.beforeStatsApplied(context));
        ResolvedTree resolvedTree = ResolvedTree.of(context, StatBaseline.of(variant), DiminishingReturns.current(), sources);
        if (!isOpCostPass(stats)) {
            syncVariantRewrites(variant, resolvedTree);
        }
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.VanillaEntry vanillaEntry) {
                vanillaEntry.effect().applyEffectsBeforeShipCreation(hullSize, stats, vanillaEntry.hullModId());
            } else if (entry instanceof ResolvedTree.EffectEntry effectEntry && !effectEntry.effect().appliesAfterOtherEffects()) {
                effectEntry.effect().apply(stats, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.EffectEntry effectEntry && effectEntry.effect().appliesAfterOtherEffects()) {
                effectEntry.effect().apply(stats, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        FluxReservation.apply(stats, resolvedTree.permanentTotals());
        StatFloors.apply(stats);
        if (isOpCostPass(stats)) return;
        ModuleLinks.sync(member, variant);
        ModuleParents.register(context, resolvedTree);
        sources.forEach(source -> source.afterStatsApplied(context, resolvedTree));
    }

    public static void syncHullSpecChanges(FleetMemberAPI member, ShipVariantAPI variant) {
        if (variant == null) {
            return;
        }
        syncVariantRewrites(variant, resolve(ShipRecords.resolve(member, variant), member, variant));
    }

    public static void restoreVariantRewrites(ShipVariantAPI variant) {
        WeaponSlotConversion.restore(variant);
        ShipSystemSwap.restore(variant);
        ConcordShieldSwap.restore(variant);
    }

    private static void syncVariantRewrites(ShipVariantAPI variant, ResolvedTree resolvedTree) {
        WeaponSlotConversion.sync(variant, resolvedTree == null ? List.of() : slotRules(resolvedTree));
        ShipSystemSwap.sync(variant, resolvedTree == null ? null : swappedSystem(resolvedTree));
        ConcordShieldSwap.sync(variant, resolvedTree != null && grantsConcordShield(resolvedTree));
    }

    public static Set<WeaponType> slotConversionConflicts(ShipSkillData shipData, ShipVariantAPI variant) {
        ResolvedTree resolvedTree = variant == null ? null : resolve(shipData, null, variant);
        return resolvedTree == null ? Set.of() : WeaponSlotConversion.conflicts(variant.getHullSpec(), slotRules(resolvedTree));
    }

    public static Map<SkillEffect, Float> affinityTotals(ShipSkillData shipData, FleetMemberAPI member, ShipVariantAPI variant) {
        return AffinitySteps.totals(contributions(shipData, member, variant));
    }

    public static List<EffectContribution> contributions(ShipSkillData shipData, FleetMemberAPI member, ShipVariantAPI variant) {
        ResolvedTree resolvedTree = variant == null ? null : resolve(shipData, member, variant);
        return resolvedTree == null ? List.of() : resolvedTree.contributions();
    }

    public static ResolvedTree resolvedTree(FleetMemberAPI member, ShipVariantAPI variant) {
        return variant == null ? null : resolve(ShipRecords.resolve(member, variant), member, variant);
    }

    private static ResolvedTree resolve(ShipSkillData shipData, FleetMemberAPI member, ShipVariantAPI variant) {
        return resolve(new ShipEffectContext(shipData, member, variant, variant.getHullSize()));
    }

    static ResolvedTree resolve(ShipEffectContext context) {
        return context.shipData() == null ? null : ResolvedTree.of(context, StatBaseline.of(context.variant()), DiminishingReturns.current());
    }

    static List<WeaponSlotConversion.Rule> slotRules(ResolvedTree resolvedTree) {
        List<WeaponSlotConversion.Rule> rules = new ArrayList<>();
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            WeaponSlotConversion.Rule rule = entry instanceof ResolvedTree.EffectEntry effectEntry ? SlotConversionBacking.ruleOf(effectEntry.effect()) : null;
            if (rule != null) {
                rules.add(rule);
            }
        }
        return rules;
    }

    /*
     * @sps skill-tree.swapped-system
     * @what Find the first ship system swap in resolved tree order.
     * @params resolvedTree - Tree whose effect entries supply potential replacements.
     * @returns The first non-null system ID or null if no effect supplies one.
     * @sideEffects none
     */
    static String swappedSystem(ResolvedTree resolvedTree) {
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            String systemId = entry instanceof ResolvedTree.EffectEntry effectEntry ? SystemSwapBacking.systemOf(effectEntry.effect()) : null;
            if (systemId != null) {
                return systemId;
            }
        }
        return null;
    }

    static boolean grantsConcordShield(ResolvedTree resolvedTree) {
        return resolvedTree.entries().stream()
                .anyMatch(entry -> entry instanceof ResolvedTree.EffectEntry effectEntry && ConcordShieldBacking.grants(effectEntry.effect()));
    }

    @Override
    public void applyEffectsAfterShipCreation(ShipAPI ship, String id) {
        ResolvedTree resolvedTree = treeFor(ship);
        if (resolvedTree == null) return;

        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.EffectEntry effectEntry && effectEntry.effect().reshapesDealtDamage()) {
                effectEntry.effect().applyAfterShipCreation(ship, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.VanillaEntry vanillaEntry) {
                vanillaEntry.effect().applyEffectsAfterShipCreation(ship, vanillaEntry.hullModId());
            } else if (entry instanceof ResolvedTree.EffectEntry effectEntry && !effectEntry.effect().reshapesDealtDamage()
                    && !effectEntry.effect().readsFinalDealtDamage()) {
                effectEntry.effect().applyAfterShipCreation(ship, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.EffectEntry effectEntry && effectEntry.effect().readsFinalDealtDamage()) {
                effectEntry.effect().applyAfterShipCreation(ship, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        ShipEffectSources.all().forEach(source -> source.afterShipCreation(ship, resolvedTree));
    }

    /*
     * @sps skill-tree.vanilla-second-pass
     * @what Run the second ship creation pass for each resolved vanilla hull mod, using its own ID.
     * @params ship - Ship whose skill effects are being applied.
     * @params id - The engine's skill tree hull mod ID, unused when forwarding.
     * @pre The ship and its mutable stats are available.
     * @sideEffects Resolves the tree and lets its vanilla hull mods modify the ship in entry order.
     * @throws RuntimeException - A failure in a delegated hull mod propagates to the caller.
     */
    @Override
    public void applyEffectsAfterShipCreation2ndPass(ShipAPI ship, String id) {
        ResolvedTree resolvedTree = treeFor(ship);
        if (resolvedTree == null) return;

        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.VanillaEntry vanillaEntry) {
                vanillaEntry.effect().applyEffectsAfterShipCreation2ndPass(ship, vanillaEntry.hullModId());
            }
        }
    }

    @Override
    public boolean affectsOPCosts() {
        return true;
    }

    static boolean isOpCostPass(MutableShipStatsAPI stats) {
        return stats.getFleetMember() == null;
    }

    public static FleetMemberAPI memberOf(ShipAPI ship) {
        FleetMemberAPI shipMember = ship.getFleetMember();
        return shipMember != null ? shipMember : ship.getMutableStats().getFleetMember();
    }

    @Override
    public void addPostDescriptionSection(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship, float width, boolean isForModSpec) {
        if (ship == null || isForModSpec) return;

        ExiledSector.enabledDomains().forEach(domain -> domain.describeShip(tooltip, hullSize, ship));
    }

    @Override
    public float getTooltipWidth() {
        float tooltipWidth = TOOLTIP_WIDTH;
        for (ExiledSectorDomain domain : ExiledSector.enabledDomains()) {
            tooltipWidth = Math.max(tooltipWidth, domain.shipDescriptionWidth());
        }
        return tooltipWidth;
    }

    @Override
    public boolean canBeAddedOrRemovedNow(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) {
        return false;
    }

    @Override
    public String getCanNotBeInstalledNowReason(ShipAPI ship, MarketAPI marketOrNull, CoreUITradeMode mode) {
        return Translation.gameText("hullmod.exiledSector_core.locked");
    }

    @Override
    public int getDisplaySortOrder() {
        return DISPLAY_SORT_ORDER;
    }

    @Override
    public int getDisplayCategoryIndex() {
        ExiledSector.domains().forEach(ExiledSectorDomain::refitScreenListed);
        return super.getDisplayCategoryIndex();
    }

    @Override
    public void applyEffectsToFighterSpawnedByShip(ShipAPI fighter, ShipAPI ship, String id) {
        applyTreeToFighter(fighter, ship);
        ShipEffectSources.all().forEach(source -> source.applyToFighter(fighter, ship));
    }

    private static void applyTreeToFighter(ShipAPI fighter, ShipAPI ship) {
        ResolvedTree resolvedTree = combatPlanFor(ship).resolvedTree();
        if (resolvedTree == null) return;

        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.VanillaEntry vanillaEntry) {
                vanillaEntry.effect().applyEffectsToFighterSpawnedByShip(fighter, ship, vanillaEntry.hullModId());
            } else if (entry instanceof ResolvedTree.EffectEntry effectEntry) {
                effectEntry.effect().applyToFighterSpawnedByShip(fighter, ship, effectEntry.modId(), effectEntry.magnitude());
            }
        }
        AffinityStrikecraft.apply(fighter, resolvedTree.contributions());
    }

    @Override
    public boolean withOnFleetSync() {
        return true;
    }

    @Override
    public void onFleetSync(CampaignFleetAPI fleet) {
        if (fleet != null && fleet.isPlayerFleet()) {
            FleetWideEffects.markPhaseFieldStale();
            PlayerFleetConditionScript.markPlayerFleetSynced();
            ExiledSector.domains().forEach(ExiledSectorDomain::playerFleetSynced);
        }
        if (fleet == null || fleet.getFleetData() == null) {
            return;
        }
        List<FleetMemberAPI> members = fleet.getFleetData().getMembersListCopy();
        if (anyCarriesTree(members)) {
            FleetWideEffects.applyFleetSyncEffects(fleet, members);
        } else {
            FleetWideEffects.clearFleetSyncEffects(fleet, members);
        }
    }

    private static boolean anyCarriesTree(List<FleetMemberAPI> members) {
        for (FleetMemberAPI member : members) {
            ShipVariantAPI variant = member.getVariant();
            if (variant != null && variant.hasHullMod(ID)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean withAdvanceInCampaign() {
        return false;
    }

    // withAdvanceInCampaign() returns false, so the engine never calls this
    @Override
    @SuppressWarnings("java:S1186")
    public void advanceInCampaign(CampaignFleetAPI fleet) {
    }

    @Override
    public void advanceInCombat(ShipAPI ship, float amount) {
        combatPlanFor(ship).advance(ship, amount);
    }

    private static ShipCombatPlan combatPlanFor(ShipAPI ship) {
        Map<String, Object> customData = ship.getCustomData();
        if (customData != null && customData.get(COMBAT_PLAN_KEY) instanceof ShipCombatPlan combatPlan) {
            return combatPlan;
        }
        ShipCombatPlan combatPlan = buildCombatPlan(treeFor(ship));
        ship.setCustomData(COMBAT_PLAN_KEY, combatPlan);
        return combatPlan;
    }

    private static ShipCombatPlan buildCombatPlan(ResolvedTree resolvedTree) {
        ShipCombatPlan combatPlan = new ShipCombatPlan(resolvedTree);
        if (resolvedTree == null) return combatPlan;

        for (ResolvedTree.Entry entry : resolvedTree.entries()) {
            if (entry instanceof ResolvedTree.VanillaEntry vanillaEntry) {
                combatPlan.addVanillaEffect(vanillaEntry.effect());
            } else if (entry instanceof ResolvedTree.EffectEntry effectEntry && effectEntry.effect().advancesInCombat()) {
                combatPlan.addCombatUpdate(effectEntry);
            }
        }
        for (ResolvedTree.TemporaryNode temporaryNode : resolvedTree.temporaryNodes()) {
            combatPlan.addTemporaryNode(temporaryNode.durationSeconds(), temporaryNode.effects());
        }
        return combatPlan;
    }

    private static ResolvedTree treeFor(ShipAPI ship) {
        ShipVariantAPI variant = ship.getVariant();
        FleetMemberAPI member = ship.getMutableStats().getFleetMember();
        ShipSkillData shipData = ShipRecords.resolve(member, variant);
        return ResolvedTree.of(new ShipEffectContext(shipData, member, variant, ship.getHullSize()), StatBaseline.of(variant),
                DiminishingReturns.current());
    }
}
