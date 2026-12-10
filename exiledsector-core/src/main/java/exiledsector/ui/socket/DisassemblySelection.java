package exiledsector.ui.socket;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.ui.ButtonAPI;
import com.fs.starfarer.api.ui.Fonts;
import com.fs.starfarer.api.ui.TooltipMakerAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.items.Item;
import exiledsector.items.modifier.ItemRarity;
import exiledsector.ui.VanillaText;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;

public final class DisassemblySelection {

    public record Texts(String hintKey, String batchTitleKey, String disassembledManyKey, boolean warnsAboutUniques) {
    }

    public interface Host {

        void marksChanged();

        void disassemble(List<Item> requested, boolean leaveMode);
    }

    static final Texts ITEM_TEXTS = new Texts("ui.socketStorage.disassemblyHint", "ui.socketStorage.confirm.batchTitle",
            "ui.socketStorage.disassembledMany", true);
    private static final float CONFIRM_HEIGHT = 130f;
    private static final float BATCH_CONFIRM_HEIGHT = 170f;
    private static final float BUTTON_TEXT_PADDING = 30f;

    private final HoloPanel panel;
    private final Texts texts;
    private final Host host;
    private final Set<Item> marked = new LinkedHashSet<>();
    private List<Item> confirming = List.of();
    private boolean active;

    DisassemblySelection(HoloPanel panel, Texts texts, Host host) {
        this.panel = panel;
        this.texts = texts;
        this.host = host;
    }

    public boolean active() {
        return active;
    }

    public void enter() {
        active = true;
    }

    public void leave() {
        active = false;
        marked.clear();
    }

    public void toggle(Item item) {
        if (!marked.remove(item)) {
            marked.add(item);
        }
    }

    public boolean isMarked(Item item) {
        return marked.contains(item);
    }

    public List<Item> marked() {
        return List.copyOf(marked);
    }

    public void forget(Predicate<Item> gone) {
        marked.removeIf(gone);
    }

    public void modePressed() {
        if (!active) {
            enter();
            host.marksChanged();
        } else if (marked.isEmpty()) {
            leave();
            host.marksChanged();
        } else if (panel.looksVanilla()) {
            host.disassemble(marked(), true);
        } else {
            confirm(marked());
        }
    }

    public boolean clicked(Item item) {
        if (!active) {
            return false;
        }
        if (HoloPanel.ctrlHeld()) {
            panel.queue(() -> host.disassemble(List.of(item), false));
        } else {
            panel.queue(() -> {
                toggle(item);
                host.marksChanged();
            });
        }
        return true;
    }

    public void rightClicked(Item item) {
        if (!panel.isConfirmOpen() && !active) {
            panel.queue(() -> confirm(List.of(item)));
        }
    }

    void confirm(List<Item> targets) {
        if (targets.isEmpty() || panel.isConfirmOpen()) {
            return;
        }
        List<Item> confirmed = List.copyOf(targets);
        confirming = confirmed;
        panel.openConfirm(confirmHeight(confirmed), element -> writeConfirm(element, confirmed), "ui.socketStorage.confirm.disassemble",
                "ui.socketStorage.confirm.cancel", () -> host.disassemble(confirmed, true), () -> confirming = List.of());
    }

    public void closeConfirmIfGone(Predicate<Item> gone) {
        if (confirming.stream().anyMatch(gone)) {
            panel.closeConfirm();
        }
    }

    public void refreshConfirm(Predicate<Item> gone) {
        if (confirming.stream().anyMatch(gone)) {
            panel.closeConfirm();
        } else if (!confirming.isEmpty()) {
            List<Item> targets = confirming;
            panel.closeConfirm();
            confirm(targets);
        }
    }

    private static float confirmHeight(List<Item> targets) {
        return targets.size() == 1 ? CONFIRM_HEIGHT : BATCH_CONFIRM_HEIGHT;
    }

    private void writeConfirm(TooltipMakerAPI element, List<Item> targets) {
        int totalFeedstock = feedstockOf(targets);
        if (targets.size() == 1) {
            Item item = targets.get(0);
            VanillaText.plainPara(element, Translation.msg("ui.socketStorage.confirm.title").arg("name", item.name()).text(), 0f,
                    item.rarity().color());
            VanillaText.plainPara(element, Translation.msg("ui.socketStorage.confirm.body").count(totalFeedstock).arg("count", totalFeedstock).text(),
                    HoloPanel.LINE_PAD * 2f, Misc.getTextColor());
            return;
        }
        VanillaText.plainPara(element, Translation.msg(texts.batchTitleKey()).arg("count", targets.size()).text(), 0f, Misc.getBasePlayerColor());
        addRarityBreakdown(element, targets);
        VanillaText.plainPara(element, Translation.msg("ui.socketStorage.confirm.batchBody").arg("count", totalFeedstock).text(), HoloPanel.LINE_PAD * 2f,
                Misc.getTextColor());
        if (texts.warnsAboutUniques() && targets.stream().anyMatch(item -> item.rarity() == ItemRarity.UNIQUE)) {
            VanillaText.plainPara(element, Translation.text("ui.socketStorage.confirm.includesUnique"), HoloPanel.LINE_PAD * 2f,
                    Misc.getNegativeHighlightColor());
        }
    }

    private static void addRarityBreakdown(TooltipMakerAPI element, List<Item> targets) {
        List<String> rarityCounts = new ArrayList<>();
        List<Color> rarityColors = new ArrayList<>();
        for (ItemRarity rarity : ItemRarity.values()) {
            long count = targets.stream().filter(item -> item.rarity() == rarity).count();
            if (count > 0) {
                rarityCounts.add(Translation.msg("ui.socketStorage.confirm.rarityCount").arg("count", count)
                        .arg("rarity", Translation.text("ui.socketStorage.rarity." + rarity.name().toLowerCase(Locale.ROOT))).text());
                rarityColors.add(rarity.color());
            }
        }
        String format = String.join(VanillaText.escapeFormat(Translation.text("ui.socketStorage.confirm.raritySeparator")),
                rarityCounts.stream().map(text -> "%s").toList());
        element.addPara(format, HoloPanel.LINE_PAD * 2f, rarityColors.toArray(new Color[0]), rarityCounts.toArray(new String[0]));
    }

    public String hint() {
        if (marked.isEmpty()) {
            return Translation.text(texts.hintKey());
        }
        return Translation.msg("ui.socketStorage.disassemblyMarked").arg("count", marked.size()).arg("feedstock", feedstockOf(marked)).text();
    }

    static float widestModeButton() {
        float widest = 0f;
        for (String modeKey : List.of("ui.socketStorage.disassemblyMode", "ui.socketStorage.exitDisassemblyMode", "ui.socketStorage.confirmDisassembly")) {
            widest = Math.max(widest, Global.getSettings().computeStringWidth(Translation.text(modeKey), Fonts.ORBITRON_20AA));
        }
        return widest + BUTTON_TEXT_PADDING;
    }

    public float addModeButton(TooltipMakerAPI element, Object buttonId, float buttonHeight, boolean enabled) {
        String modeKey = !active ? "ui.socketStorage.disassemblyMode"
                : marked.isEmpty() ? "ui.socketStorage.exitDisassemblyMode" : "ui.socketStorage.confirmDisassembly";
        String modeLabel = Translation.text(modeKey);
        float modeWidth = Global.getSettings().computeStringWidth(modeLabel, Fonts.ORBITRON_20AA) + BUTTON_TEXT_PADDING;
        ButtonAPI modeButton = element.addButton(modeLabel, buttonId, modeWidth, buttonHeight, 0f);
        modeButton.getPosition().inTR(0f, 0f);
        modeButton.setEnabled(active || enabled);
        if (active) {
            modeButton.highlight();
        }
        return modeWidth;
    }

    public StyledText cellLine(Item item) {
        int partCount = item.rarity().disassemblyFeedstock();
        String key = marked.contains(item) ? "ui.socketStorage.cell.unmark" : "ui.socketStorage.cell.mark";
        return Translation.msg(key).count(partCount).arg("count", partCount).styled();
    }

    public static StyledText disassembleHint(Item item) {
        int partCount = item.rarity().disassemblyFeedstock();
        return Translation.msg("ui.socketStorage.cell.disassemble").count(partCount).arg("count", partCount).styled();
    }

    public String disassemble(List<Item> targets, ToIntFunction<Item> disassembler, boolean leaveMode) {
        int totalFeedstock = 0;
        int disassembledCount = 0;
        Item lastDisassembled = null;
        for (Item item : targets) {
            int gainedFeedstock = disassembler.applyAsInt(item);
            if (gainedFeedstock > 0) {
                totalFeedstock += gainedFeedstock;
                disassembledCount++;
                lastDisassembled = item;
            }
        }
        marked.removeAll(targets);
        if (leaveMode) {
            leave();
        }
        if (disassembledCount == 1) {
            return Translation.msg("ui.socketStorage.disassembled").count(totalFeedstock).arg("name", lastDisassembled.name()).arg("count", totalFeedstock)
                    .text();
        }
        return disassembledCount > 1
                ? Translation.msg(texts.disassembledManyKey()).arg("count", disassembledCount).arg("feedstock", totalFeedstock).text() : null;
    }

    private static int feedstockOf(Collection<Item> items) {
        return items.stream().mapToInt(item -> item.rarity().disassemblyFeedstock()).sum();
    }
}
