package exiledsector.ui.inspect;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.effects.ModuleShareSetting;
import exiledsector.effects.ModuleTrees;
import exiledsector.effects.SkillTreeHullMod;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.DiminishedStat;
import exiledsector.skills.DiminishingReturns;
import exiledsector.skills.EffectContribution;
import exiledsector.skills.ShipFacts;
import exiledsector.skills.SkillTreeBonusSummary;
import exiledsector.skills.SkillTreeBonusSummary.Summary;
import exiledsector.skills.skilleffect.aura.FluxReservation;
import exiledsector.items.Item;
import exiledsector.items.ItemStore;
import exiledsector.ui.VanillaText;
import exiledsector.ui.stats.ShipStatSheet;
import exiledsector.ui.stats.ShipStatSheets;
import exiledsector.ui.stats.StatSheetLayout;
import exiledsector.ui.stats.StatSheetPanelPlugin;

import java.util.ArrayList;
import java.util.List;

public final class ShipTreeSummaryRenderer {

    private static final float LINE_PAD = 3f;
    private static final float SECTION_PAD = 10f;
    private static final String BULLET = "    - ";
    private static final float HULL_MOD_TOOLTIP_PAD = 10f;
    private static final int MAX_HULL_MOD_BONUS_LINES = 25;
    private static final int HULL_MOD_SHEET_COLUMNS = 3;
    private static final float HULL_MOD_SHEET_WIDTH = StatSheetLayout.minWidth(HULL_MOD_SHEET_COLUMNS);
    private static final float HULL_MOD_TOOLTIP_MARGIN = 10f;
    public static final float HULL_MOD_TOOLTIP_WIDTH = HULL_MOD_SHEET_WIDTH + HULL_MOD_TOOLTIP_MARGIN;

    private ShipTreeSummaryRenderer() {
    }

    public static void renderForCoreHullMod(TooltipMakerAPI tooltip, HullSize hullSize, ShipAPI ship) {
        ShipTreeLookup.ShipTree shipTree = ShipTreeLookup.forShip(SkillTreeHullMod.memberOf(ship), ship.getVariant());
        if (shipTree == null) {
            I18n.forGameText(() -> VanillaText.addPara(tooltip, Translation.styled("hullmod.exiledSector_core.noTree"), HULL_MOD_TOOLTIP_PAD,
                    Misc.getGrayColor()));
            return;
        }
        FleetMemberAPI member = SkillTreeHullMod.memberOf(ship);
        ShipStatSheet sheet = I18n.forGameText(() -> ShipStatSheets.build(new ShipStatSheets.Input(ship.getMutableStats(), ship.getHullSpec(),
                shipTree.skillData(), SkillTreeHullMod.resolvedTree(member, ship.getVariant()), null, ShipStatSheet.Detail.FULL)));
        I18n.forGameText(() -> renderSummary(tooltip, shipTree, hullSize, moduleSharePercent(ship.getHullSpec(), ship.isStation(), ship.getVariant()),
                HULL_MOD_TOOLTIP_PAD, MAX_HULL_MOD_BONUS_LINES, sheet));
    }

    public static void render(TooltipMakerAPI info, FleetMemberAPI member, ShipTreeLookup.ShipTree shipTree, float pad) {
        render(info, shipTree, member.getHullSpec().getHullSize(), moduleSharePercent(member.getHullSpec(), member.isStation(), member.getVariant()), pad,
                Integer.MAX_VALUE);
    }

    private static void renderSocketedItems(TooltipMakerAPI info, ShipTreeLookup.ShipTree shipTree) {
    List<StyledText> socketedNames = new ArrayList<>();
    for (String itemId : shipTree.skillData().getSocketedItems().values()) {
        Item item = ItemStore.lookup(itemId);
        if (item != null) {
            socketedNames.add(StyledText.styled(item.name(), Style.HIGHLIGHT));
        }
    }
    if (!socketedNames.isEmpty()) {
        VanillaText.addPara(info, Translation.msg("summary.sockets").arg("names", Translation.list(socketedNames)).styled(), LINE_PAD,
                Misc.getTextColor());
    }
    }

    private static int moduleSharePercent(ShipHullSpecAPI hullSpec, boolean station, ShipVariantAPI variant) {
        return hullSpec != null && ShipFacts.hasModuleSlots(hullSpec) && !ModuleTrees.hasOwnTrees(variant) ? ModuleShareSetting.percentFor(station) : 0;
    }

    public static void render(TooltipMakerAPI info, ShipTreeLookup.ShipTree shipTree, HullSize hullSize, int moduleSharePercent, float pad,
                              int maxBonusLines) {
        I18n.forGameText(() -> renderSummary(info, shipTree, hullSize, moduleSharePercent, pad, maxBonusLines, null));
    }

    private static void renderSummary(TooltipMakerAPI info, ShipTreeLookup.ShipTree shipTree, HullSize hullSize, int moduleSharePercent,
                                      float pad, int maxBonusLines, ShipStatSheet sheet) {
        Summary bonusSummary = SkillTreeBonusSummary.of(shipTree.skillData(), hullSize, shipTree.bonusScale(),
                partContributions(shipTree, hullSize),
                shipTree.statBaseline(), DiminishingReturns.current());

        List<String> headerParts = new ArrayList<>();
        headerParts.add(Translation.msg("summary.level").arg("level", bonusSummary.level()).text());
        String buildName = NpcBuildLabel.name(shipTree.buildRoleId(), shipTree.buildThemes());
        if (!buildName.isEmpty()) {
            headerParts.add(Translation.msg("summary.build").arg("layout", buildName).text());
        }
        if (bonusSummary.root() != null) {
            headerParts.add(Translation.msg("summary.start").arg("root", bonusSummary.root().getDisplayName()).text());
        }
        headerParts.add(Translation.msg("summary.nodes").count(bonusSummary.nodeCount()).text());
        if (shipTree.bonusScale() > 1f) {
            headerParts.add(Translation.msg("summary.bonusScale").arg("scale", shipTree.bonusScale()).text());
        }
        VanillaText.plainPara(info, String.join(Translation.text("summary.separator"), headerParts), pad, Misc.getHighlightColor());

        if (bonusSummary.notables().isEmpty()) {
            VanillaText.addPara(info, Translation.styled("summary.noNotables"), LINE_PAD, Misc.getGrayColor());
        } else {
            List<StyledText> notableNames = new ArrayList<>();
            for (SkillTreeBonusSummary.NotableCount notable : bonusSummary.notables()) {
                String name = notable.count() > 1
                        ? Translation.msg("summary.notableCount").arg("name", notable.type().getDisplayName()).arg("count", notable.count()).text()
                        : notable.type().getDisplayName();
                notableNames.add(StyledText.styled(name, notable.integrated() ? Style.BUILT_IN : Style.HIGHLIGHT));
            }
            VanillaText.addPara(info, Translation.msg("summary.notables").arg("names", Translation.list(notableNames)).styled(), LINE_PAD,
                    Misc.getTextColor());
        }

        if (!shipTree.skillData().isNpcBuild()) {
            renderSocketedItems(info, shipTree);
        }
        renderPartLines(info, shipTree);
        renderModuleShare(info, moduleSharePercent);
        renderFluxReserved(info, bonusSummary.fluxReservedPercent(),
                FluxReservation.reservesFragments(bonusSummary.permanentTotals(), shipTree.variant()));
        renderSlotConflicts(info, shipTree);

        boolean sheetShown = sheet != null && StatSheetPanelPlugin.addTo(info, sheet, HULL_MOD_SHEET_WIDTH, HULL_MOD_SHEET_COLUMNS, SECTION_PAD);
        if (!sheetShown && !bonusSummary.bonuses().isEmpty()) {
            VanillaText.addPara(info, Translation.styled("summary.bonuses"), SECTION_PAD, Misc.getTextColor());
            List<DescriptionLine> bonuses = bonusSummary.bonuses();
            int shownBonusCount = Math.min(bonuses.size(), maxBonusLines);
            for (DescriptionLine line : bonuses.subList(0, shownBonusCount)) {
                VanillaText.addPara(info, StyledText.of(BULLET).append(line.display()), LINE_PAD, Misc.getTextColor());
            }
            if (shownBonusCount < bonuses.size()) {
                VanillaText.addPara(info, Translation.msg("summary.more").count(bonuses.size() - shownBonusCount).styled(), LINE_PAD,
                        Misc.getGrayColor());
            }
        }
        if (!bonusSummary.diminishedStats().isEmpty()) {
            List<StyledText> statNames = new ArrayList<>();
            for (DiminishedStat stat : bonusSummary.diminishedStats()) {
                statNames.add(Translation.styled(stat.translationKey()));
            }
            VanillaText.addPara(info, Translation.msg("summary.diminished").arg("stats", Translation.list(statNames)).styled(), LINE_PAD,
                    Misc.getGrayColor());
        }
    }

    private static void renderModuleShare(TooltipMakerAPI info, int moduleSharePercent) {
        if (moduleSharePercent >= ModuleShareSetting.MAX_PERCENT) {
            VanillaText.addPara(info, Translation.styled("summary.moduleShareFull"), LINE_PAD, Misc.getTextColor());
        } else if (moduleSharePercent > 0) {
            VanillaText.addPara(info, Translation.msg("summary.moduleShare").arg("percent", moduleSharePercent).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
    }

    private static void renderFluxReserved(TooltipMakerAPI info, float fluxReservedPercent, boolean reservesFragments) {
        float shownPercent = Math.round(fluxReservedPercent * 10f) / 10f;
        if (shownPercent > 0f) {
            VanillaText.addPara(info, Translation.msg(reservesFragments ? "summary.fragmentsReserved" : "summary.fluxReserved").arg("percent", shownPercent).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
    }

    private static void renderSlotConflicts(TooltipMakerAPI info, ShipTreeLookup.ShipTree shipTree) {
        List<StyledText> mountTypes = new ArrayList<>();
        for (WeaponType weaponType : SkillTreeHullMod.slotConversionConflicts(shipTree.skillData(), shipTree.variant())) {
            mountTypes.add(StyledText.styled(weaponType.getDisplayName(), Style.HIGHLIGHT));
        }
        if (!mountTypes.isEmpty()) {
            VanillaText.addPara(info, Translation.msg("summary.slotConflict").arg("types", Translation.list(mountTypes)).styled(), LINE_PAD,
                    Misc.getTextColor());
        }
    }

    private static List<EffectContribution> partContributions(ShipTreeLookup.ShipTree shipTree, HullSize hullSize) {
        List<EffectContribution> contributions = new ArrayList<>();
        for (ShipSummaryPart part : ShipSummaryParts.all()) {
            contributions.addAll(part.contributions(shipTree.skillData(), shipTree.variant(), hullSize));
        }
        return contributions;
    }

    private static void renderPartLines(TooltipMakerAPI info, ShipTreeLookup.ShipTree shipTree) {
        for (ShipSummaryPart part : ShipSummaryParts.all()) {
            StyledText line = part.line(shipTree.skillData(), shipTree.variant());
            if (line != null) {
                VanillaText.addPara(info, line, LINE_PAD, Misc.getTextColor());
            }
        }
    }
}
