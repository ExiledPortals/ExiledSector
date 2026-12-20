package exiledsector.harness;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

final class HarnessNpcFleet {

    enum Kind {
        NPC("npc", "npcFleet"),
        PIPELINE("pipeline", "pipelineFleet"),
        VANILLA("vanilla", "pipelineFleet with vanilla");

        private final String scenarioName;
        private final String madeBy;

        Kind(String scenarioName, String madeBy) {
            this.scenarioName = scenarioName;
            this.madeBy = madeBy;
        }

        String scenarioName() {
            return scenarioName;
        }

        String madeBy() {
            return madeBy;
        }

        static Kind named(String name) {
            for (Kind kind : values()) {
                if (kind.scenarioName.equals(name.toLowerCase(Locale.ROOT))) {
                    return kind;
                }
            }
            throw new IllegalArgumentException("fleet must be npc, pipeline or vanilla, not \"" + name + "\"");
        }
    }

    private static final Map<Kind, CampaignFleetAPI> LAST_FLEETS = new EnumMap<>(Kind.class);

    private HarnessNpcFleet() {
    }

    static void remember(Kind kind, CampaignFleetAPI npcFleet) {
        LAST_FLEETS.put(kind, npcFleet);
    }

    static CampaignFleetAPI last(Kind kind) {
        return LAST_FLEETS.get(kind);
    }
}
