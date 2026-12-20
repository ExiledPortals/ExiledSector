package exiledsector.ui.inspect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.Alignment;
import com.fs.starfarer.api.ui.CustomPanelAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.ItemModifiers;
import exiledsector.items.modifier.RolledLine;
import exiledsector.modifiers.Modifier;
import exiledsector.modifiers.ModifierEffects;
import exiledsector.modifiers.ModifierLine;
import exiledsector.modifiers.ModifierSlot;
import exiledsector.skills.tags.ThemeTagLine;
import exiledsector.ui.VanillaText;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

final class CodexAffixTable {

    static final float LINE_PAD = 3f;
    static final float COLUMN_GAP = 10f;
    private static final float PAD = BoxedCodexEntry.PAD;

    record Entry(Modifier modifier, StyledText lead) {
    }

    record Columns(List<Entry> prefixes, List<Entry> suffixes) {
    }

    private final ModifierEffects effects;

    CodexAffixTable(ModifierEffects effects) {
        this.effects = effects;
    }

    static Columns columns(List<CodexModifierTable.Row> rows) {
        List<Entry> prefixes = new ArrayList<>();
        List<Entry> suffixes = new ArrayList<>();
        for (CodexModifierTable.Row row : rows) {
            Modifier modifier = ItemModifiers.get(row.modifierId());
            if (modifier != null && modifier.slot() == ModifierSlot.PREFIX) {
                prefixes.add(new Entry(modifier, row.source()));
            } else if (modifier != null && modifier.slot() == ModifierSlot.SUFFIX) {
                suffixes.add(new Entry(modifier, row.source()));
            }
        }
        return new Columns(prefixes, suffixes);
    }

    void write(TooltipMakerAPI info, String headingKey, Columns columns, float leadWidth, float textWidth) {
        if (columns.prefixes().isEmpty() && columns.suffixes().isEmpty()) {
            return;
        }
        info.addSectionHeading(Translation.text(headingKey), Alignment.MID, PAD);
        float columnWidth = (textWidth - COLUMN_GAP) / 2f;
        CustomPanelAPI tablePanel = Global.getSettings().createCustom(textWidth, 0f, null);
        float prefixHeight = writeColumn(tablePanel, "codex.socketables.prefixes", columns.prefixes(), 0f, columnWidth, leadWidth);
        float suffixHeight = writeColumn(tablePanel, "codex.socketables.suffixes", columns.suffixes(), columnWidth + COLUMN_GAP, columnWidth, leadWidth);
        tablePanel.getPosition().setSize(textWidth, Math.max(prefixHeight, suffixHeight));
        info.addCustom(tablePanel, PAD);
    }

    private float writeColumn(CustomPanelAPI tablePanel, String headingKey, List<Entry> entries, float columnLeft, float columnWidth, float leadWidth) {
        float cursorY = addCell(tablePanel, columnLeft, 0f, columnWidth,
                cell -> VanillaText.plainPara(cell, Translation.text(headingKey), 0f, Misc.getBasePlayerColor()).setAlignment(Alignment.MID));
        float effectLeft = columnLeft + leadWidth + COLUMN_GAP;
        float effectWidth = columnWidth - leadWidth - COLUMN_GAP;
        for (Entry entry : entries) {
            List<StyledText> effectTexts = effectTexts(entry.modifier());
            if (effectTexts.isEmpty()) {
                continue;
            }
            float rowTop = cursorY + PAD;
            float leadHeight = addCell(tablePanel, columnLeft, rowTop, leadWidth,
                    cell -> VanillaText.addPara(cell, entry.lead(), 0f, Misc.getTextColor()).setAlignment(Alignment.RMID));
            float effectHeight = addCell(tablePanel, effectLeft, rowTop, effectWidth, cell -> {
                float linePad = 0f;
                for (StyledText effectText : effectTexts) {
                    VanillaText.addPara(cell, effectText, linePad, Misc.getTextColor());
                    linePad = LINE_PAD;
                }
            });
            cursorY = rowTop + Math.max(leadHeight, effectHeight);
            StyledText tagLine = ThemeTagLine.of(entry.modifier().tags());
            if (tagLine != null) {
                float tagTop = cursorY + LINE_PAD;
                cursorY = tagTop + addCell(tablePanel, effectLeft, tagTop, effectWidth,
                        cell -> VanillaText.addPara(cell, tagLine, 0f, Misc.getGrayColor()).setAlignment(Alignment.RMID));
            }
        }
        return cursorY;
    }

    private static float addCell(CustomPanelAPI tablePanel, float cellLeft, float cellTop, float cellWidth, Consumer<TooltipMakerAPI> writer) {
        TooltipMakerAPI cell = tablePanel.createUIElement(cellWidth, 0f, false);
        writer.accept(cell);
        float cellHeight = cell.getHeightSoFar();
        cell.getPosition().setSize(cellWidth, cellHeight);
        tablePanel.addUIElement(cell).inTL(cellLeft, cellTop);
        return cellHeight;
    }

    List<StyledText> effectTexts(Modifier modifier) {
        List<StyledText> effectTexts = new ArrayList<>(modifier.lines().size());
        for (ModifierLine line : modifier.lines()) {
            StyledText effectText = new RolledLine(line.effectName(), line.boundFarthestFromZero()).rangeDescription(effects, line);
            if (effectText != null) {
                effectTexts.add(effectText);
            }
        }
        return effectTexts;
    }
}
