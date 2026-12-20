package exiledsector.items.weapon;

import exiledsector.items.unlocked.UnlockedItemLines;
import com.fs.starfarer.api.loading.WeaponSpecAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.modifier.ItemRarity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

final class UnlockedWeaponTooltip {

    static final String PLACEHOLDER = "%s";
    static final String HIGHLIGHT_SEPARATOR = "|";
    static final String BLOCK_SEPARATOR = "\n\n";
    static final String LINE_SEPARATOR = "\n";

    record Block(String text, String highlights) {
    }

    private UnlockedWeaponTooltip() {
    }

    static void write(WeaponSpecAPI spec, UnlockedWeapon weapon, List<UnlockedItemLines.Line> lines) {
        List<StyledText> paragraphs = new ArrayList<>();
        paragraphs.add(Translation.msg("unlockedWeapon.tooltip.header").arg("rarity", rarityName(weapon.rarity())).styled());
        for (UnlockedItemLines.Line line : lines) {
            paragraphs.add(line.effect().description(line.value()));
        }
        Block block = blockOf(paragraphs);
        String baseText = spec.getCustomPrimary();
        String baseHighlights = spec.getCustomPrimaryHL();
        boolean hasBase = baseText != null && !baseText.isBlank();
        boolean baseHasHighlights = baseHighlights != null && !baseHighlights.isBlank();
        spec.setCustomPrimary(hasBase ? baseText + BLOCK_SEPARATOR + block.text() : block.text());
        if (baseHasHighlights && !block.highlights().isEmpty()) {
            spec.setCustomPrimaryHL(baseHighlights + HIGHLIGHT_SEPARATOR + block.highlights());
        } else {
            spec.setCustomPrimaryHL(baseHasHighlights ? baseHighlights : block.highlights());
        }
    }

    static Block blockOf(List<StyledText> paragraphs) {
        StringBuilder text = new StringBuilder();
        List<String> highlights = new ArrayList<>();
        for (StyledText paragraph : paragraphs) {
            if (!text.isEmpty()) {
                text.append(LINE_SEPARATOR);
            }
            appendParagraph(text, highlights, paragraph);
        }
        return new Block(text.toString(), String.join(HIGHLIGHT_SEPARATOR, highlights));
    }

    private static void appendParagraph(StringBuilder text, List<String> highlights, StyledText paragraph) {
        String plain = paragraph.plain();
        int written = 0;
        for (StyledText.Span span : paragraph.spans()) {
            String highlighted = plain.substring(span.start(), span.end()).replace(HIGHLIGHT_SEPARATOR, "");
            if (span.start() < written || highlighted.isBlank()) {
                continue;
            }
            text.append(escaped(plain.substring(written, span.start()))).append(PLACEHOLDER);
            highlights.add(highlighted);
            written = span.end();
        }
        text.append(escaped(plain.substring(written)));
    }

    static String escaped(String literal) {
        return literal.replace("%", "%%");
    }

    private static String rarityName(ItemRarity rarity) {
        return Translation.text("ui.socketStorage.rarity." + rarity.name().toLowerCase(Locale.ROOT));
    }
}
