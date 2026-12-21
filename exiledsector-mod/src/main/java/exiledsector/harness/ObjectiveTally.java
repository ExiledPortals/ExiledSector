package exiledsector.harness;

import com.fs.starfarer.api.combat.BattleObjectiveAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.List;

final class ObjectiveTally {

    private static final float NOT_WATCHED = -1f;

    private float lastElapsed = NOT_WATCHED;
    private int objectiveCount;
    private int playerSideHeld;
    private int enemySideHeld;
    private float playerSideHeldSeconds;
    private float enemySideHeldSeconds;
    private float neutralSeconds;

    void watch(CombatEngineAPI engine) {
        watch(engine.getObjectives(), engine.getTotalElapsedTime(false));
    }

    void watch(List<BattleObjectiveAPI> objectives, float elapsed) {
        float frameSeconds = lastElapsed == NOT_WATCHED ? 0f : Math.max(0f, elapsed - lastElapsed);
        lastElapsed = elapsed;
        objectiveCount = Math.max(objectiveCount, objectives.size());
        playerSideHeld = 0;
        enemySideHeld = 0;
        for (int objectiveIndex = 0; objectiveIndex < objectives.size(); objectiveIndex++) {
            int owner = objectives.get(objectiveIndex).getOwner();
            if (owner == CombatShips.PLAYER_SIDE) {
                playerSideHeld++;
            } else if (owner == CombatShips.ENEMY_SIDE) {
                enemySideHeld++;
            }
        }
        playerSideHeldSeconds += playerSideHeld * frameSeconds;
        enemySideHeldSeconds += enemySideHeld * frameSeconds;
        neutralSeconds += (objectives.size() - playerSideHeld - enemySideHeld) * frameSeconds;
    }

    JSONObject toJson(float combatSeconds) throws JSONException {
        float objectiveSeconds = objectiveCount * combatSeconds;
        return new JSONObject().put("count", objectiveCount).put("playerSideHeldAtEnd", playerSideHeld).put("enemySideHeldAtEnd", enemySideHeld)
                .put("playerSideHeldSeconds", playerSideHeldSeconds).put("enemySideHeldSeconds", enemySideHeldSeconds).put("neutralSeconds", neutralSeconds)
                .put("playerSideShare", objectiveSeconds > 0f ? playerSideHeldSeconds / objectiveSeconds : 0f)
                .put("enemySideShare", objectiveSeconds > 0f ? enemySideHeldSeconds / objectiveSeconds : 0f);
    }
}
