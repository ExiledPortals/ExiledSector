package exiledsector.ui.inspect;

import com.fs.starfarer.api.ModSpecAPI;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemEffects;
import exiledsector.ui.VanillaText;

public class ModifierPageCodexEntry extends BoxedCodexEntry {

    static final float REQUIREMENT_COLUMN_WIDTH = 120f;
    private static final float ICON_SIZE = 64f;

    private final CodexModifierPage page;

    public ModifierPageCodexEntry(CodexModifierPage page) {
        super(page.entryId(), I18n.forGameText(() -> Translation.text(page.titleKey())), page.icon(), page);
        this.page = page;
    }

    @Override
    public void createTitleForList(TooltipMakerAPI info, float width, ListMode mode) {
        I18n.forGameText(() -> VanillaText.plainPara(info, Translation.text(page.titleKey()), 0f, Misc.getBasePlayerColor()));
    }

    @Override
    public ModSpecAPI getSourceMod() {
        return ItemCodex.sourceMod();
    }

    @Override
    protected void writeDetail(TooltipMakerAPI info, float textWidth) {
        I18n.forGameText(() -> {
            TooltipMakerAPI header = info.beginImageWithText(page.icon(), ICON_SIZE);
            header.setTitleOrbitronLarge();
            header.addTitle(Translation.text(page.titleKey()), Misc.getBasePlayerColor());
            info.addImageWithText(0f);
            new CodexAffixTable(ItemEffects.forType(page.itemType())).write(info, "codex.socketables.effects",
                    CodexAffixTable.columns(page.rows().get()), REQUIREMENT_COLUMN_WIDTH, textWidth);
        });
    }
}
