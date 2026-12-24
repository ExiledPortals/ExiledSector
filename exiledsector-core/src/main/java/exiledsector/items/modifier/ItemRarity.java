package exiledsector.items.modifier;

import exiledsector.i18n.Translation;

import java.awt.Color;
import java.util.Locale;

public enum ItemRarity {

    COMMON(new Color(120, 150, 255), 3),
    RARE(new Color(255, 225, 90), 5),
    UNIQUE(new Color(255, 140, 40), 10);

    private final Color color;
    private final int disassemblyFeedstock;

    ItemRarity(Color color, int disassemblyFeedstock) {
        this.color = color;
        this.disassemblyFeedstock = disassemblyFeedstock;
    }

    public Color color() {
        return color;
    }

    public int disassemblyFeedstock() {
        return disassemblyFeedstock;
    }

    public String displayName() {
        return Translation.text("ui.socketStorage.rarity." + name().toLowerCase(Locale.ROOT));
    }
}
