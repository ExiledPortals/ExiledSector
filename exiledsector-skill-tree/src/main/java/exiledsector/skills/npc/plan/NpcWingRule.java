package exiledsector.skills.npc.plan;

import com.fs.starfarer.api.loading.WingRole;

import java.util.List;

public record NpcWingRule(List<String> wingIds, String everyBayWingId, WingRole role) {

    public static final NpcWingRule NONE = new NpcWingRule(List.of(), null, null);

    public NpcWingRule {
        wingIds = List.copyOf(wingIds);
    }
}
