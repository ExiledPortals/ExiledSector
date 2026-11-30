package exiledsector.harness;

import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipEngineControllerAPI;
import exiledsector.skills.npc.record.NpcTreeTag;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class ModuleShakeTally {

    enum Phase {
        ADVANCE,
        RENDER
    }

    static final class PhaseTrack {

        private boolean sampled;
        private float lastLocalX;
        private float lastLocalY;
        private float lastRelativeFacing;
        private float jumpSum;
        private float maxJump;
        private float maxFacingJump;
        private int jumps;

        void sample(float localX, float localY, float relativeFacing) {
            if (sampled) {
                float jump = (float) Math.hypot(localX - lastLocalX, localY - lastLocalY);
                jumpSum += jump;
                maxJump = Math.max(maxJump, jump);
                maxFacingJump = Math.max(maxFacingJump, Math.abs(angleBetween(relativeFacing, lastRelativeFacing)));
                jumps++;
            }
            sampled = true;
            lastLocalX = localX;
            lastLocalY = localY;
            lastRelativeFacing = relativeFacing;
        }

        float meanJump() {
            return jumps == 0 ? 0f : jumpSum / jumps;
        }

        JSONObject toJson() throws JSONException {
            return new JSONObject().put("meanJump", meanJump()).put("maxJump", maxJump).put("maxFacingJump", maxFacingJump).put("samples", jumps);
        }
    }

    static final class ModuleTrack {

        private final ShipAPI parent;
        private final ShipAPI module;
        private final Map<Phase, PhaseTrack> phases = new LinkedHashMap<>();
        private boolean referenced;
        private float referenceX;
        private float referenceY;
        private float referenceFacing;
        private float maxDeviation;
        private float maxFacingDeviation;
        private float maxModuleSpeed;
        private float minModuleTimeMult = Float.MAX_VALUE;
        private float maxModuleTimeMult;
        private float minParentTimeMult = Float.MAX_VALUE;
        private float maxParentTimeMult;
        private int parentEngineState = -1;
        private int moduleEngineState = -1;
        private int parentEngineFlips;
        private int moduleEngineFlips;

        ModuleTrack(ShipAPI parent, ShipAPI module) {
            this.parent = parent;
            this.module = module;
            for (Phase phase : Phase.values()) {
                phases.put(phase, new PhaseTrack());
            }
        }

        boolean attached() {
            return module.isAlive() && !module.isHulk() && module.getStationSlot() != null && module.getParentStation() == parent && parent.isAlive();
        }

        void sample(Phase phase) {
            float dx = module.getLocation().x - parent.getLocation().x;
            float dy = module.getLocation().y - parent.getLocation().y;
            double radians = Math.toRadians(-parent.getFacing());
            float localX = (float) (dx * Math.cos(radians) - dy * Math.sin(radians));
            float localY = (float) (dx * Math.sin(radians) + dy * Math.cos(radians));
            float relativeFacing = angleBetween(module.getFacing(), parent.getFacing());
            phases.get(phase).sample(localX, localY, relativeFacing);
            if (phase != Phase.ADVANCE) {
                return;
            }
            if (!referenced) {
                referenced = true;
                referenceX = localX;
                referenceY = localY;
                referenceFacing = relativeFacing;
            }
            maxDeviation = Math.max(maxDeviation, (float) Math.hypot(localX - referenceX, localY - referenceY));
            maxFacingDeviation = Math.max(maxFacingDeviation, Math.abs(angleBetween(relativeFacing, referenceFacing)));
            maxModuleSpeed = Math.max(maxModuleSpeed, module.getVelocity().length());
            float moduleTimeMult = module.getMutableStats().getTimeMult().getModifiedValue();
            float parentTimeMult = parent.getMutableStats().getTimeMult().getModifiedValue();
            minModuleTimeMult = Math.min(minModuleTimeMult, moduleTimeMult);
            maxModuleTimeMult = Math.max(maxModuleTimeMult, moduleTimeMult);
            minParentTimeMult = Math.min(minParentTimeMult, parentTimeMult);
            maxParentTimeMult = Math.max(maxParentTimeMult, parentTimeMult);
            int parentState = engineState(parent.getEngineController());
            int moduleState = engineState(module.getEngineController());
            if (parentEngineState >= 0 && parentState != parentEngineState) {
                parentEngineFlips++;
            }
            if (moduleEngineState >= 0 && moduleState != moduleEngineState) {
                moduleEngineFlips++;
            }
            parentEngineState = parentState;
            moduleEngineState = moduleState;
        }

        float shake() {
            return Math.max(phases.get(Phase.ADVANCE).meanJump(), phases.get(Phase.RENDER).meanJump());
        }

        String describe() {
            return module.getHullSpec().getHullId() + " on " + CombatShips.describe(parent);
        }

        JSONObject toJson(float combatSeconds) throws JSONException {
            JSONObject json = new JSONObject().put("parent", CombatShips.describe(parent)).put("module", module.getHullSpec().getHullId())
                    .put("shake", shake()).put("maxDeviation", maxDeviation).put("maxFacingDeviation", maxFacingDeviation)
                    .put("maxModuleSpeed", maxModuleSpeed)
                    .put("moduleTimeMult", new JSONArray().put(minModuleTimeMult).put(maxModuleTimeMult))
                    .put("parentTimeMult", new JSONArray().put(minParentTimeMult).put(maxParentTimeMult))
                    .put("moduleMass", module.getMass()).put("parentMass", parent.getMass())
                    .put("parentEngineFlipsPerSecond", combatSeconds > 0f ? parentEngineFlips / combatSeconds : 0f)
                    .put("moduleEngineFlipsPerSecond", combatSeconds > 0f ? moduleEngineFlips / combatSeconds : 0f);
            for (Map.Entry<Phase, PhaseTrack> phase : phases.entrySet()) {
                json.put(phase.getKey().name().toLowerCase(Locale.ROOT), phase.getValue().toJson());
            }
            String tree = NpcTreeTag.find(parent.getVariant());
            json.put("parentTree", tree == null ? JSONObject.NULL : tree);
            return json;
        }

        private static int engineState(ShipEngineControllerAPI engines) {
            if (engines == null) {
                return 0;
            }
            int state = 0;
            state |= engines.isAccelerating() ? 1 : 0;
            state |= engines.isAcceleratingBackwards() ? 2 : 0;
            state |= engines.isDecelerating() ? 4 : 0;
            state |= engines.isStrafingLeft() ? 8 : 0;
            state |= engines.isStrafingRight() ? 16 : 0;
            state |= engines.isTurningLeft() ? 32 : 0;
            state |= engines.isTurningRight() ? 64 : 0;
            return state;
        }
    }

    private final Map<ShipAPI, ModuleTrack> tracks = new LinkedHashMap<>();

    void sample(CombatEngineAPI engine, Phase phase) {
        for (ShipAPI ship : engine.getShips()) {
            if (ship.isAlive() && !ship.isHulk() && ship.getParentStation() == null) {
                for (ShipAPI module : ship.getChildModulesCopy()) {
                    tracks.computeIfAbsent(module, attachedModule -> new ModuleTrack(ship, attachedModule));
                }
            }
        }
        for (ModuleTrack track : tracks.values()) {
            if (track.attached()) {
                track.sample(phase);
            }
        }
    }

    List<ModuleTrack> byShake() {
        List<ModuleTrack> sorted = new ArrayList<>(tracks.values());
        sorted.sort(Comparator.comparingDouble(ModuleTrack::shake).reversed());
        return sorted;
    }

    JSONObject toJson(float combatSeconds) throws JSONException {
        JSONArray modules = new JSONArray();
        for (ModuleTrack track : byShake()) {
            modules.put(track.toJson(combatSeconds));
        }
        return new JSONObject().put("combatSeconds", combatSeconds).put("modules", modules);
    }

    static float angleBetween(float first, float second) {
        float difference = (first - second) % 360f;
        if (difference > 180f) {
            difference -= 360f;
        } else if (difference < -180f) {
            difference += 360f;
        }
        return difference;
    }
}
