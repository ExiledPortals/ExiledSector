package exiledsector.charts.anomaly.listeningpost;

import com.fs.starfarer.api.campaign.FactionAPI;
import exiledsector.i18n.I18n;
import exiledsector.i18n.Translation;

import java.util.ArrayList;
import java.util.List;

final class PostText {

    static final float PERCENT_SCALE = 100f;

    private PostText() {
    }

    static int percent(float share) {
        return Math.round(share * PERCENT_SCALE);
    }

    static String factionPrefix(FactionAPI faction) {
        if (faction == null) {
            return "";
        }
        String prefix = faction.getPersonNamePrefix();
        return prefix == null || prefix.isBlank() ? faction.getDisplayName() : prefix;
    }

    static List<String> lines(PostState state, PostScript script) {
        List<String> lines = new ArrayList<>();
        if (state.taken()) {
            lines.add(Translation.gameText(state.clean() ? "chart.anomaly.listening_post.status.takenClean" : "chart.anomaly.listening_post.status.taken"));
            return lines;
        }
        int lookouts = script == null ? 0 : script.livingLookouts().size();
        if (state.alarm()) {
            int vault = percent(state.vaultShare());
            lines.add(I18n.forGameText(() -> Translation.msg("chart.anomaly.listening_post.status.alarm").arg("value", vault).text()));
            if (script != null && script.lookoutsGathering()) {
                lines.add(Translation.gameText("chart.anomaly.listening_post.status.guarded"));
            }
            if (script != null && script.purgeHeld()) {
                lines.add(Translation.gameText("chart.anomaly.listening_post.status.fortified"));
            }
            if (script != null && script.hunted()) {
                lines.add(Translation.gameText("chart.anomaly.listening_post.status.hunting"));
            }
            return lines;
        }
        int suspicion = percent(state.suspicion());
        lines.add(I18n.forGameText(() -> Translation.msg("chart.anomaly.listening_post.status.quiet").count(lookouts).arg("suspicion", suspicion).text()));
        if (script != null && script.reportDaysLeft() >= 0f) {
            lines.add(Translation.gameText("chart.anomaly.listening_post.status.reporting"));
        }
        return lines;
    }

    static String status(PostState state, PostScript script) {
        return String.join(" ", lines(state, script));
    }
}
