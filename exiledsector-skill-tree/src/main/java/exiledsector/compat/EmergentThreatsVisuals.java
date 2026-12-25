package exiledsector.compat;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.effectsource.phantom.PhantomHullModVisual;

import java.awt.Color;
import java.util.Map;
import java.util.Set;

public final class EmergentThreatsVisuals {

    static final String SPRITE_CATEGORY = "vice_ships";
    static final String CONVERTED_BRIDGE_HULL_MOD_ID = "vice_converted_bridge";
    static final Color PHASE_COILS_SHIMMER = new Color(225, 100, 255, 155);
    static final Color TEMPORAL_SHELL_SHIMMER = new Color(90, 165, 255, 155);
    private static final Set<String> BRILLIANT_HULL_IDS = Set.of("brilliant", "brilliant_default_D");
    private static final Set<String> RESPLENDENT_HULL_IDS = Set.of("vice_resplendent", "vice_resplendent_default_d");
    private static final float SHIMMER_INTENSITY = 1f;
    private static final int SHIMMER_COPIES = 10;
    private static final float SHIMMER_RANGE = 12f;

    private static final Map<String, PhantomHullModVisual> BY_HULL_MOD_ID = Map.of(
            "vice_adaptive_phase_coils", new HullShimmer(PHASE_COILS_SHIMMER),
            "vice_adaptive_temporal_shell", new HullShimmer(TEMPORAL_SHELL_SHIMMER),
            "vice_adaptive_drone_bay", new SpriteSwap(BRILLIANT_HULL_IDS, "brilliant_carrier", false),
            "vice_adaptive_flight_command", new SpriteSwap(RESPLENDENT_HULL_IDS, "resplendent_adaptive_flight_command", true),
            "vice_adaptive_gravity_drive", new SpriteSwap(RESPLENDENT_HULL_IDS, "resplendent_adaptive_gravity_drive", true));

    private EmergentThreatsVisuals() {
    }

    public static PhantomHullModVisual forHullMod(String hullModId) {
        return hullModId == null ? PhantomHullModVisual.NONE : BY_HULL_MOD_ID.getOrDefault(hullModId, PhantomHullModVisual.NONE);
    }

    private record HullShimmer(Color shimmerColour) implements PhantomHullModVisual {

        @Override
        public void advanceInCombat(ShipAPI ship, float amount) {
            if (!ship.isAlive() || ship.isPhased()) {
                return;
            }
            ship.setJitterUnder(ship, shimmerColour, SHIMMER_INTENSITY, SHIMMER_COPIES, SHIMMER_RANGE);
        }
    }

    private record SpriteSwap(Set<String> hullIds, String spriteId, boolean convertedBridgeKeepsSprite) implements PhantomHullModVisual {

        @Override
        public void afterShipCreation(ShipAPI ship) {
            if (!hullIds.contains(ship.getHullSpec().getHullId())
                    || (convertedBridgeKeepsSprite && ship.getVariant().hasHullMod(CONVERTED_BRIDGE_HULL_MOD_ID))) {
                return;
            }
            SpriteAPI currentSprite = ship.getSpriteAPI();
            SpriteAPI swappedSprite = Global.getSettings().getSprite(SPRITE_CATEGORY, spriteId);
            if (currentSprite.getTextureId() == swappedSprite.getTextureId()) {
                return;
            }
            float centreX = currentSprite.getCenterX();
            float centreY = currentSprite.getCenterY();
            float alphaMult = currentSprite.getAlphaMult();
            float angle = currentSprite.getAngle();
            Color colour = currentSprite.getColor();
            ship.setSprite(SPRITE_CATEGORY, spriteId);
            SpriteAPI newSprite = ship.getSpriteAPI();
            newSprite.setCenter(centreX, centreY);
            newSprite.setAlphaMult(alphaMult);
            newSprite.setAngle(angle);
            newSprite.setColor(colour);
        }
    }
}
