package exiledsector.ui.stardust;

import exiledsector.skills.SkillNode;
import exiledsector.skills.SkillTier;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static exiledsector.Seeds.unitHash;
import static exiledsector.ui.infestation.InfestationHash.TWO_PI;
import static exiledsector.ui.infestation.InfestationHash.between;
import static exiledsector.ui.infestation.InfestationHash.direction;

final class StardustLayout {

    static final String STARGAZER_VOLUME = "stargazer";
    static final int FEWEST_SMALL_NODE_MOTES = 5;
    static final int FEWEST_LARGE_NODE_MOTES = 7;
    static final int EXTRA_MOTES = 1;
    static final float MIN_ORBIT_SHARE = 1.2f;
    static final float MAX_ORBIT_SHARE = 1.6f;
    static final float MIN_DRIFT_SHARE = 0.04f;
    static final float MAX_DRIFT_SHARE = 0.12f;
    static final float MIN_SIZE_SHARE = 0.07f;
    static final float MAX_SIZE_SHARE = 0.13f;
    private static final float PHASE_JITTER_SHARE = 0.6f;
    private static final float CONTRARY_MOTE_SHARE = 0.25f;
    private static final float MIN_ORBIT_SECONDS = 11f;
    private static final float EXTRA_ORBIT_SECONDS = 9f;
    private static final float MIN_DRIFT_RATE = 0.35f;
    private static final float EXTRA_DRIFT_RATE = 0.6f;
    private static final float MAX_SWAY_RADIANS = 0.35f;
    private static final float MIN_SWAY_RATE = 0.2f;
    private static final float EXTRA_SWAY_RATE = 0.4f;
    private static final float MIN_TWINKLE_RATE = 1.2f;
    private static final float EXTRA_TWINKLE_RATE = 2.2f;
    private static final float MIN_FLASH_SECONDS = 7f;
    private static final float EXTRA_FLASH_SECONDS = 9f;
    private static final int SALT = 0x57A6;

    private StardustLayout() {
    }

    static boolean isStargazer(SkillNode node) {
        return node != null && node.getTier() != SkillTier.ROOT && node.getTags().contains(STARGAZER_VOLUME);
    }

    static int moteCount(SkillTier tier, float share) {
        int fewest = tier == SkillTier.SMALL ? FEWEST_SMALL_NODE_MOTES : FEWEST_LARGE_NODE_MOTES;
        return fewest + Math.min(EXTRA_MOTES, (int) (share * (EXTRA_MOTES + 1)));
    }

    static Map<String, StardustCloud> cloudsOf(Iterable<SkillNode> nodes) {
        Map<String, StardustCloud> clouds = new HashMap<>();
        for (SkillNode node : nodes) {
            if (isStargazer(node)) {
                clouds.put(node.getId(), new StardustCloud(motesFor(node)));
            }
        }
        return clouds;
    }

    static List<StardustMote> motesFor(SkillNode node) {
        int nodeSeed = node.getId().hashCode();
        int count = moteCount(node.getTier(), unitHash(nodeSeed, 0, SALT));
        float sharedDirection = direction(unitHash(nodeSeed, 0, SALT + 1));
        List<StardustMote> motes = new ArrayList<>(count);
        for (int moteIndex = 0; moteIndex < count; moteIndex++) {
            float spreadPhase = TWO_PI * (moteIndex + PHASE_JITTER_SHARE * unitHash(nodeSeed, moteIndex, SALT + 2)) / count;
            boolean contrary = unitHash(nodeSeed, moteIndex, SALT + 3) < CONTRARY_MOTE_SHARE;
            motes.add(new StardustMote(
                    between(MIN_ORBIT_SHARE, MAX_ORBIT_SHARE, unitHash(nodeSeed, moteIndex, SALT + 4)),
                    MIN_ORBIT_SECONDS + EXTRA_ORBIT_SECONDS * unitHash(nodeSeed, moteIndex, SALT + 5),
                    contrary ? -sharedDirection : sharedDirection,
                    spreadPhase,
                    between(MIN_DRIFT_SHARE, MAX_DRIFT_SHARE, unitHash(nodeSeed, moteIndex, SALT + 6)),
                    MIN_DRIFT_RATE + EXTRA_DRIFT_RATE * unitHash(nodeSeed, moteIndex, SALT + 7),
                    TWO_PI * unitHash(nodeSeed, moteIndex, SALT + 8),
                    MAX_SWAY_RADIANS * unitHash(nodeSeed, moteIndex, SALT + 9),
                    MIN_SWAY_RATE + EXTRA_SWAY_RATE * unitHash(nodeSeed, moteIndex, SALT + 10),
                    TWO_PI * unitHash(nodeSeed, moteIndex, SALT + 11),
                    between(MIN_SIZE_SHARE, MAX_SIZE_SHARE, unitHash(nodeSeed, moteIndex, SALT + 12)),
                    (int) (unitHash(nodeSeed, moteIndex, SALT + 13) * StardustPalette.size()),
                    MIN_TWINKLE_RATE + EXTRA_TWINKLE_RATE * unitHash(nodeSeed, moteIndex, SALT + 14),
                    TWO_PI * unitHash(nodeSeed, moteIndex, SALT + 15),
                    MIN_FLASH_SECONDS + EXTRA_FLASH_SECONDS * unitHash(nodeSeed, moteIndex, SALT + 16),
                    unitHash(nodeSeed, moteIndex, SALT + 17)));
        }
        return List.copyOf(motes);
    }
}
