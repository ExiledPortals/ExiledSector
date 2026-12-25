package exiledsector.testkit.paper;

public final class PaperRules {

    public static final float MAX_ARMOUR_DAMAGE_REDUCTION = 0.85f;
    public static final float MIN_ARMOUR_FRACTION = 0.05f;
    public static final float BEAM_HIT_STRENGTH_MULT = 0.5f;
    public static final float MIN_HIT_STRENGTH = 1f;
    public static final float INNER_CELL_SHARE = 1f / 15f;
    public static final float OUTER_CELL_SHARE = 1f / 30f;
    public static final float CELL_ARMOUR_SHARE = 1f / 15f;
    public static final float MIN_CELL_ARMOUR = 1f;
    public static final float MIN_CELL_SIZE = 15f;
    public static final float MAX_CELL_SIZE = 30f;
    public static final float CELLS_PER_SPRITE_HEIGHT = 10f;
    public static final int GRID_MARGIN_CELLS = 2;

    public static final float OVERLOAD_EXCESS_FLUX_PER_SECOND = 25f;
    public static final float MAX_OVERLOAD_BASE_SECONDS = 15f;
    public static final float OVERLOAD_DISSIPATION_MULT = 0.5f;
    public static final float VENT_DISSIPATION_MULT = 2f;
    public static final float WEAPON_FREEZE_SECONDS = 2f;
    public static final float MIN_REFIRE_DELAY = 0.05f;
    public static final float ZERO_FLUX_SPEED_BOOST = 50f;

    public static final float PHASE_TIME_MULT = 3f;
    public static final float PHASE_COOLDOWN_SECONDS = 3f;

    public static final float FIGHTER_RATE_CHANGE_PER_SECOND = 0.01f;
    public static final float MIN_FIGHTER_REPLACEMENT_RATE = 0.3f;
    public static final float FIGHTER_REARM_SECONDS = 0.55f;

    public static final float BEAM_CHARGE_DAMAGE_SHARE = 1f / 3f;
    public static final float BEAM_TICK_SECONDS = 0.1f;
    public static final float FRAME_SECONDS = 1f / 60f;
    public static final float ZERO_FLUX_BOOST_DELAY_SECONDS = 1f;
    public static final float DEFAULT_MISSILE_FLIGHT_SECONDS = 1f;

    public static final float FIRE_FLUX_MARGIN = 200f;
    public static final float INEFFICIENT_HOLD_FLUX_LEVEL = 0.4f;
    public static final float INEFFICIENT_FLUX_RATIO = 0.5f;
    public static final float INEFFICIENT_TARGET_FLUX_LEAD = 0.2f;
    public static final float INEFFICIENT_SOFT_FLUX_MARGIN = 0.1f;
    public static final float NO_TARGET_AUTOFIRE_FLUX_LEVEL = 0.95f;
    public static final float BACK_OFF_FLUX_LEVEL = 0.7f;
    public static final float BACK_OFF_AFTER_SECONDS = 7f;
    public static final float BACK_OFF_HARD_FLUX_LEVEL = 0.5f;
    public static final float ESSENTIAL_FLUX_SHARE_OF_DISSIPATION = 0.5f;
    public static final float VENT_MIN_FLUX_LEVEL = 0.1f;
    public static final float FRIGATE_VENT_SAFE_SECONDS = 5f;
    public static final float AI_HISTORY_SECONDS = 5f;
    public static final float SHIELD_DROP_BACK_OFF_SHARE = 0.95f;
    public static final float SHIELD_DROP_MIN_HARD_FLUX_LEVEL = 0.03f;
    public static final float SHIELD_DROP_HARD_FLUX_FALL_PER_SECOND = 0.02f;
    public static final float SHIELD_DROP_MIN_FLUX_LEVEL = 0.01f;
    public static final float SHIELD_DROP_OPENING_SPEED = 5f;
    public static final float SHIELD_DROP_DAMAGE_SHARE = 0.01f;
    public static final float SHIELD_DROP_ARMOURED_DAMAGE_SHARE = 0.01f;
    public static final float PHASE_VENT_HARD_FLUX_LEVEL = 0.3f;

    private PaperRules() {
    }
}
