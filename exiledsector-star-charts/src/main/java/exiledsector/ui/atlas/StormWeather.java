package exiledsector.ui.atlas;

import exiledsector.Seeds;
import exiledsector.ui.atlas.AtlasBodyPainter.Lighting;

public final class StormWeather {

    static final float FLASH_SHARE_OF_SLOT = 0.35f;
    static final float NO_BURST = -1f;
    static final float SCATTERED_FLASH_SECONDS = 1.4f;
    private static final int SLOT_OFFSET_SALT = 0x51ed27;

    private StormWeather() {
    }

    public static float pace(Lighting lighting) {
        return switch (lighting) {
            case LIT -> 1f;
            case AVAILABLE -> 0.55f;
            case DULL -> 0.3f;
        };
    }

    static float flashChance(Lighting lighting) {
        return switch (lighting) {
            case LIT -> 0.6f;
            case AVAILABLE -> 0.3f;
            case DULL -> 0.12f;
        };
    }

    static float cloudShare(Lighting lighting) {
        return switch (lighting) {
            case LIT -> 1f;
            case AVAILABLE -> 0.75f;
            case DULL -> 0.5f;
        };
    }

    static float flashShare(Lighting lighting) {
        return switch (lighting) {
            case LIT -> 1f;
            case AVAILABLE -> 0.65f;
            case DULL -> 0.45f;
        };
    }

    static int slotOf(int seed, float seconds, float slotSeconds) {
        return (int) Math.floor(slotPosition(seed, seconds, slotSeconds));
    }

    static float flash(int seed, float seconds, float slotSeconds, float chance) {
        float progress = burstProgress(seed, seconds, slotSeconds, chance, FLASH_SHARE_OF_SLOT);
        if (progress < 0f) {
            return 0f;
        }
        float fade = 1f - progress;
        return fade * fade;
    }

    static float burstProgress(int seed, float seconds, float slotSeconds, float chance, float burstShareOfSlot) {
        float position = slotPosition(seed, seconds, slotSeconds);
        int slot = (int) Math.floor(position);
        if (Seeds.unitHash(seed, slot, 0) >= chance) {
            return NO_BURST;
        }
        float progress = (position - slot) / Math.max(burstShareOfSlot, 0.01f);
        return progress >= 1f ? NO_BURST : progress;
    }

    static int pick(int seed, int slot, int count) {
        return count <= 0 ? 0 : Math.min(count - 1, (int) (Seeds.unitHash(seed, slot, 1) * count));
    }

    static float signedUnit(int seed, int slot, int salt) {
        return Seeds.unitHash(seed, slot, salt) * 2f - 1f;
    }

    private static float slotPosition(int seed, float seconds, float slotSeconds) {
        return seconds / Math.max(slotSeconds, 0.01f) + Seeds.unitHash(seed, SLOT_OFFSET_SALT, SLOT_OFFSET_SALT);
    }
}
