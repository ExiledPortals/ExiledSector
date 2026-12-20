package exiledsector.ui.inspect;

import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.domain.DomainContributions;
import exiledsector.domain.ExiledSectorDomain;
import exiledsector.i18n.I18n;
import exiledsector.i18n.NumberText;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemEffects;
import exiledsector.items.doctrine.DoctrineArchive;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.items.modifier.ItemRollOdds;
import exiledsector.items.modifier.PoolEntry;
import exiledsector.items.subroutine.SubroutineRadius;
import exiledsector.items.doctrine.DoctrineArchiveDefinition;
import exiledsector.items.doctrine.DoctrineArchives;
import exiledsector.items.doctrine.DoctrineText;
import exiledsector.modifiers.Modifier;
import exiledsector.skills.DescriptionLine;
import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTree;
import exiledsector.skills.SkillType;
import exiledsector.ui.VanillaText;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public class ItemCodexEntry extends BoxedCodexEntry {

    private static final float LINE_PAD = CodexAffixTable.LINE_PAD;
    private static final float ICON_SIZE = 64f;
    private static final float CHANCE_COLUMN_WIDTH = 60f;
    private static final float COLUMN_GAP = CodexAffixTable.COLUMN_GAP;
    private static final float SOURCE_COLUMN_WIDTH = 90f;
    private static final DomainContributions<CodexModifierTable> DOMAIN_TABLES = new DomainContributions<>(ExiledSectorDomain::codexModifierTables);

    private final ItemDefinition definition;
    private final CodexAffixTable affixTable;

    public ItemCodexEntry(ItemDefinition definition) {
        super(ItemCodex.entryId(definition.id()), I18n.forGameText(definition::displayName), definition.icon(), definition);
        this.definition = definition;
        this.affixTable = new CodexAffixTable(ItemEffects.forType(definition.type()));
    }

    @Override
    public void createTitleForList(TooltipMakerAPI info, float width, ListMode mode) {
        I18n.forGameText(() -> {
            VanillaText.plainPara(info, definition.displayName(), 0f, Misc.getBasePlayerColor());
            VanillaText.plainPara(info, subtitle(), 0f, Misc.getGrayColor());
        });
    }

    private String subtitle() {
        String socketName = definition.hullItemType().displayName();
        return definition.unique() ? Translation.msg("codex.socketables.uniqueSubtitle").arg("socket", socketName).text() : socketName;
    }

    @Override
    public boolean isVisible() {
        return ItemCodex.isRevealed(definition);
    }

    @Override
    public ModSpecAPI getSourceMod() {
        return ItemCodex.sourceMod();
    }

    @Override
    protected void writeDetail(TooltipMakerAPI info, float textWidth) {
        I18n.forGameText(() -> writeDefinition(info, textWidth));
    }

    private void writeDefinition(TooltipMakerAPI info, float textWidth) {
        TooltipMakerAPI header = info.beginImageWithText(definition.icon(), ICON_SIZE);
        header.setTitleOrbitronLarge();
        header.addTitle(definition.displayName(), definition.hasUniqueRarity() ? ItemRarity.UNIQUE.color() : Misc.getBasePlayerColor());
        String installsInKey = definition.hullItemType().isSection() ? "codex.hullItems.section" : "codex.socketables.socket";
        VanillaText.addPara(header, Translation.msg(installsInKey).arg("socket", definition.hullItemType().displayName()).styled(), LINE_PAD, Misc.getTextColor());
        info.addImageWithText(0f);
        StyledText description = definition.descriptionText();
        if (description != null) {
            VanillaText.addPara(info, description, PAD, Misc.getGrayColor());
        }
        writeImplicits(info);
        DoctrineArchiveDefinition doctrine = DoctrineArchive.isDoctrineArchive(definition) ? DoctrineArchives.get(definition.id()) : null;
        if (doctrine != null) {
            writeDoctrine(info, doctrine, textWidth);
        } else if (definition.unique()) {
            writeUnique(info);
        } else {
            writeAffixes(info, textWidth);
        }
    }

    private void writeImplicits(TooltipMakerAPI info) {
        List<Modifier> implicits = definition.hullItemType().implicits();
        if (implicits.isEmpty()) {
            return;
        }
        info.addSectionHeading(Translation.text("item.tooltip.implicit"), Alignment.MID, PAD);
        float linePad = PAD;
        for (Modifier implicit : implicits) {
            for (StyledText effectText : effectTexts(implicit)) {
                VanillaText.addPara(info, effectText, linePad, Misc.getTextColor());
                linePad = LINE_PAD;
            }
        }
    }

    private void writeUnique(TooltipMakerAPI info) {
        info.addSectionHeading(Translation.text("codex.socketables.effects"), Alignment.MID, PAD);
        float linePad = PAD;
        if (definition.keepsOneModifier()) {
            VanillaText.addPara(info, Translation.styled("codex.socketables.keepsOne"), PAD, Misc.getGrayColor());
        }
        for (PoolEntry entry : definition.pool()) {
            for (StyledText effectText : effectTexts(entry.modifier())) {
                VanillaText.addPara(info, effectText, linePad, Misc.getTextColor());
                linePad = LINE_PAD;
            }
        }
    }

    private void writeDoctrine(TooltipMakerAPI info, DoctrineArchiveDefinition doctrine, float textWidth) {
        VanillaText.addPara(info, DoctrineText.limitLine(), PAD, Misc.getGrayColor());
        String radiusName = SubroutineRadius.radiusName(doctrine.radiusSize());
        if (doctrine.augments()) {
            VanillaText.addPara(info, Translation.msg("codex.doctrine.augments").arg("lines", DoctrineText.lineCountText(doctrine)).arg("radius", radiusName)
                    .styled(), PAD, Misc.getTextColor());
            writePool(info, "codex.doctrine.lines", doctrine.modifierPool(), doctrine.lineChances(), textWidth);
            return;
        }
        VanillaText.addPara(info, Translation.msg(DoctrineText.rewritesCodexKey(doctrine)).arg("radius", radiusName).styled(), PAD, Misc.getTextColor());
        writeReplacements(info, "codex.doctrine.notables", doctrine.notableTypeIds());
        writeReplacements(info, "codex.doctrine.keystones", doctrine.keystoneTypeIds());
        writeReplacements(info, "codex.doctrine.smallNodes", doctrine.smallTypeIds());
    }

    private static void writeReplacements(TooltipMakerAPI info, String headingKey, List<String> typeIds) {
        List<SkillType> types = typeIds.stream().map(SkillTree::getType).filter(Objects::nonNull).toList();
        if (types.isEmpty()) {
            return;
        }
        info.addSectionHeading(Translation.text(headingKey), Alignment.MID, PAD);
        for (SkillType type : types) {
            VanillaText.plainPara(info, type.getDisplayName(), PAD, Misc.getHighlightColor());
            List<DescriptionLine> effectLines = SkillNode.describeEffects(type, null);
            if (effectLines.isEmpty()) {
                VanillaText.addPara(info, Translation.styled("codex.doctrine.noEffect"), LINE_PAD, Misc.getGrayColor());
            }
            for (DescriptionLine effectLine : effectLines) {
                VanillaText.addPara(info, effectLine.display(), LINE_PAD, Misc.getTextColor());
            }
        }
    }

    private void writeAffixes(TooltipMakerAPI info, float textWidth) {
        Map<String, Double> weightShares = ItemRollOdds.weightShares(definition);
        affixTable.write(info, "codex.socketables.effects", new CodexAffixTable.Columns(poolEntries(definition.prefixes(), weightShares),
                poolEntries(definition.suffixes(), weightShares)), CHANCE_COLUMN_WIDTH, textWidth);
        for (CodexModifierTable table : DOMAIN_TABLES.all()) {
            affixTable.write(info, table.headingKey(), CodexAffixTable.columns(table.rows(definition.hullItemType())), SOURCE_COLUMN_WIDTH, textWidth);
        }
    }

    private static List<CodexAffixTable.Entry> poolEntries(List<PoolEntry> pool, Map<String, Double> weightShares) {
        return pool.stream().map(entry -> new CodexAffixTable.Entry(entry.modifier(), Translation.msg("codex.socketables.chance")
                .arg("chance", percentText(weightShares.getOrDefault(entry.modifier().id(), 0.0))).styled())).toList();
    }

    private void writePool(TooltipMakerAPI info, String headingKey, List<PoolEntry> pool, Map<String, Double> weightShares,
                           float textWidth) {
        if (pool.isEmpty()) {
            return;
        }
        info.addSectionHeading(Translation.text(headingKey), Alignment.MID, PAD);
        float effectColumnWidth = textWidth - CHANCE_COLUMN_WIDTH - COLUMN_GAP;
        float linePad = PAD;
        for (PoolEntry entry : pool) {
            List<StyledText> effectTexts = effectTexts(entry.modifier());
            if (effectTexts.isEmpty()) {
                continue;
            }
            String chance = percentText(weightShares.getOrDefault(entry.modifier().id(), 0.0));
            TooltipMakerAPI chanceCell = info.beginSubTooltip(CHANCE_COLUMN_WIDTH);
            VanillaText.addPara(chanceCell, Translation.msg("codex.socketables.chance").arg("chance", chance).styled(), 0f, Misc.getTextColor())
                    .setAlignment(Alignment.RMID);
            info.endSubTooltip();
            TooltipMakerAPI effectCell = info.beginSubTooltip(effectColumnWidth);
            float effectLinePad = 0f;
            for (StyledText effectText : effectTexts) {
                VanillaText.addPara(effectCell, effectText, effectLinePad, Misc.getTextColor());
                effectLinePad = LINE_PAD;
            }
            info.endSubTooltip();
            info.addCustom(chanceCell, linePad);
            info.addCustomDoNotSetPosition(effectCell).getPosition().rightOfTop(chanceCell, COLUMN_GAP);
            float extraEffectHeight = effectCell.getPosition().getHeight() - chanceCell.getPosition().getHeight();
            if (extraEffectHeight > 0f) {
                info.addSpacer(extraEffectHeight);
            }
            linePad = LINE_PAD;
        }
    }

    private List<StyledText> effectTexts(Modifier modifier) {
        return affixTable.effectTexts(modifier);
    }

    static String percentText(double chance) {
        if (chance <= 0.0) {
            return "0";
        }
        if (chance >= 1.0 - 1e-9) {
            return "100";
        }
        double hundredths = Math.min(99.9, Math.max(0.01, Math.round(chance * 10000.0) / 100.0));
        double shown = hundredths < 1.0 ? hundredths : Math.round(hundredths * 10.0) / 10.0;
        return NumberText.format((float) shown);
    }
}
