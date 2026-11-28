package exiledsector.ui.anchor;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.InteractionDialogAPI;
import com.fs.starfarer.api.campaign.SpecialItemData;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.AddRemoveCommodity;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.ui.LabelAPI;
import com.fs.starfarer.api.util.Misc;
import exiledsector.PlayerFleet;
import exiledsector.compat.SecretsOfTheFrontierVolumes;
import exiledsector.i18n.Translation;
import exiledsector.items.ItemData;
import exiledsector.items.ItemDefinition;
import exiledsector.items.ItemDefinitions;
import exiledsector.items.anchor.WormholeAnchorDefinitions;
import exiledsector.loot.LootTaken;
import exiledsector.skills.SkillTreeSetting;
import exiledsector.skills.skilleffect.render.FallbackSupport;
import exiledsector.ui.VanillaText;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.BooleanSupplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class ExiledSectorSierraTinker extends BaseCommandPlugin {

    public static final String ANCHOR_ID = "wormhole_anchor_melodic";
    static final String GIVE = "give";
    static final List<String> TOPICS = List.of("pledge", "vow", "raphael", "musing");
    static final String SIERRA_TEXT_COLOR_KEY = "sierraTextColor";
    static final Color FALLBACK_SIERRA_TEXT_COLOR = new Color(205, 155, 255);
    private static final Pattern QUOTE = Pattern.compile("[\"“][^\"”]*[\"”]");
    private static final Logger LOG = Logger.getLogger(ExiledSectorSierraTinker.class);
    private final Random random;
    private final BooleanSupplier melodicEnabled;

    public ExiledSectorSierraTinker() {
        this(new Random(), SecretsOfTheFrontierVolumes::isModEnabled);
    }

    ExiledSectorSierraTinker(Random random, BooleanSupplier melodicEnabled) {
        this.random = random;
        this.melodicEnabled = melodicEnabled;
    }

    @Override
    public boolean execute(String ruleId, InteractionDialogAPI dialog, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        if (!available()) {
            return false;
        }
        if (params == null || params.isEmpty()) {
            return true;
        }
        if (dialog == null || params.size() < 2 || !GIVE.equals(params.get(0).getString(memoryMap))) {
            return false;
        }
        String topic = params.get(1).getString(memoryMap);
        CampaignFleetAPI playerFleet = PlayerFleet.orNull();
        if (!TOPICS.contains(topic) || playerFleet == null) {
            return false;
        }
        addSierraLine(dialog.getTextPanel(), Translation.gameText("socketable.anchor.sierra." + topic));
        give(dialog.getTextPanel(), playerFleet);
        return true;
    }

    boolean available() {
        ItemDefinition anchor = ItemDefinitions.get(ANCHOR_ID);
        return anchor != null && SkillTreeSetting.enabled() && melodicEnabled.getAsBoolean() && WormholeAnchorDefinitions.volumeActive(ANCHOR_ID);
    }

    private void give(TextPanelAPI text, CampaignFleetAPI playerFleet) {
        ItemData given = ItemData.rolled(ItemDefinitions.get(ANCHOR_ID), random.nextLong());
        SpecialItemData special = given.toSpecialItem();
        playerFleet.getCargo().addSpecial(special, 1f);
        AddRemoveCommodity.addItemGainText(special, 1, text);
        WormholeAnchorDefinitions.recordFound(List.of(given), Global.getSector(), "given by Sierra");
        LootTaken.report();
    }

    static void addSierraLine(TextPanelAPI text, String line) {
        LabelAPI label = VanillaText.plainPara(text, line);
        String[] quotes = quotes(line);
        if (label == null || quotes.length == 0) {
            return;
        }
        Color[] colors = new Color[quotes.length];
        Arrays.fill(colors, sierraTextColor());
        label.setHighlight(quotes);
        label.setHighlightColors(colors);
    }

    static String[] quotes(String line) {
        List<String> quotes = new ArrayList<>();
        Matcher matcher = QUOTE.matcher(line);
        while (matcher.find()) {
            quotes.add(matcher.group());
        }
        return quotes.toArray(new String[0]);
    }

    private static Color sierraTextColor() {
        return FallbackSupport.getOrFallback(() -> Global.getSettings().getColor(SIERRA_TEXT_COLOR_KEY), FALLBACK_SIERRA_TEXT_COLOR, LOG,
                "Failed to read settings colour " + SIERRA_TEXT_COLOR_KEY);
    }
}
