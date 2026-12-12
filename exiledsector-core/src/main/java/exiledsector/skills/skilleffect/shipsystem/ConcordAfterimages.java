package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineLayers;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipSystemAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.graphics.SpriteAPI;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.skills.skilleffect.SkillEffectSupport;
import org.lwjgl.util.vector.Vector2f;
import org.magiclib.util.MagicRender;

import java.awt.Color;

public final class ConcordAfterimages implements AdvanceableListener {

    static final float SECONDS_BETWEEN_AFTERIMAGES = 0.35f;
    static final Color SIERRA_AFTERIMAGE_COLOR = new Color(205, 155, 255, 75);
    static final String NO_AFTERIMAGES_HULL_TAG = "sotf_no_afterimages";
    private static final float FULL_STRENGTH_SECONDS = 0.1f;
    private static final float FADE_OUT_SECONDS = 0.5f;

    private final ShipAPI ship;
    private float secondsSinceLastAfterimage;

    ConcordAfterimages(ShipAPI ship) {
        this.ship = ship;
    }

    public static void attach(ShipAPI ship) {
        if (!hasConcordShift(ship) || drawsOwnAfterimages(ship)) {
            return;
        }
        SkillEffectSupport.ensureListener(ship, ConcordAfterimages.class, ConcordAfterimages::new);
    }

    private static boolean hasConcordShift(ShipAPI ship) {
        ShipSystemAPI shipSystem = ship.getSystem();
        return shipSystem != null && SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID.equals(shipSystem.getId());
    }

    private static boolean drawsOwnAfterimages(ShipAPI ship) {
        ShipVariantAPI variant = ship.getVariant();
        return ship.getHullSpec().hasTag(NO_AFTERIMAGES_HULL_TAG)
                || variant != null && SecretsOfTheFrontierCompat.drawsSierraAfterimages(variant::hasHullMod);
    }

    @Override
    public void advance(float amount) {
        secondsSinceLastAfterimage += amount;
        if (secondsSinceLastAfterimage < SECONDS_BETWEEN_AFTERIMAGES || !ship.isPhased()) {
            return;
        }
        secondsSinceLastAfterimage = 0f;
        leaveAfterimage();
    }

    private void leaveAfterimage() {
        SpriteAPI shipSprite = ship.getSpriteAPI();
        float spriteWidth = shipSprite.getWidth();
        float spriteHeight = shipSprite.getHeight();
        float offsetX = spriteWidth / 2f - shipSprite.getCenterX();
        float offsetY = spriteHeight / 2f - shipSprite.getCenterY();
        double spriteAngle = Math.toRadians(ship.getFacing() - 90f);
        float rotatedOffsetX = (float) (Math.cos(spriteAngle) * offsetX - Math.sin(spriteAngle) * offsetY);
        float rotatedOffsetY = (float) (Math.sin(spriteAngle) * offsetX + Math.cos(spriteAngle) * offsetY);

        MagicRender.battlespace(
                Global.getSettings().getSprite(ship.getHullSpec().getSpriteName()),
                new Vector2f(ship.getLocation().getX() + rotatedOffsetX, ship.getLocation().getY() + rotatedOffsetY),
                new Vector2f(),
                new Vector2f(spriteWidth, spriteHeight),
                new Vector2f(),
                ship.getFacing() - 90f,
                0f,
                SIERRA_AFTERIMAGE_COLOR,
                false,
                0f, 0f, 0f, 0f, 0f,
                0f,
                FULL_STRENGTH_SECONDS,
                FADE_OUT_SECONDS,
                CombatEngineLayers.BELOW_SHIPS_LAYER);
    }
}
