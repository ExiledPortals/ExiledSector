package exiledsector.ui;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.campaign.TextPanelAPI;
import com.fs.starfarer.api.ui.LabelAPI;
import exiledsector.skills.skilleffect.render.FallbackSupport;
import org.apache.log4j.Logger;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SierraLines {

    static final String SIERRA_TEXT_COLOR_KEY = "sierraTextColor";
    static final Color FALLBACK_SIERRA_TEXT_COLOR = new Color(205, 155, 255);
    private static final Pattern QUOTE = Pattern.compile("[\"“][^\"”]*[\"”]");
    private static final Logger LOG = Logger.getLogger(SierraLines.class);

    private SierraLines() {
    }

    public static void add(TextPanelAPI text, String line) {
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

    public static String[] quotes(String line) {
        List<String> quotes = new ArrayList<>();
        Matcher matcher = QUOTE.matcher(line);
        while (matcher.find()) {
            quotes.add(matcher.group());
        }
        return quotes.toArray(new String[0]);
    }

    public static Color sierraTextColor() {
        return FallbackSupport.getOrFallback(() -> Global.getSettings().getColor(SIERRA_TEXT_COLOR_KEY), FALLBACK_SIERRA_TEXT_COLOR, LOG,
                "Failed to read settings colour " + SIERRA_TEXT_COLOR_KEY);
    }
}
