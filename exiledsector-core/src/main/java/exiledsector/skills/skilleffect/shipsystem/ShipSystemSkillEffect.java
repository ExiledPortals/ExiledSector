package exiledsector.skills.skilleffect.shipsystem;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI.HullSize;
import exiledsector.compat.EmergentThreatsSubsystems;
import exiledsector.compat.LostSectorCompat;
import exiledsector.compat.NightcrossStardust;
import exiledsector.compat.SecretsOfTheFrontierCompat;
import exiledsector.i18n.StyledText;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.DescribeContext;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.EffectText;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMods;

import java.util.Set;

import static exiledsector.skills.skilleffect.Backings.listener;
import static exiledsector.skills.skilleffect.Backings.statEffect;
import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.dynamicMod;
import static exiledsector.skills.skilleffect.StatTarget.dynamicStat;

public enum ShipSystemSkillEffect implements BackedSkillEffect {

    SYSTEM_CHARGES_FLAT(statEffect(FLAT, bonus(MutableShipStatsAPI::getSystemUsesBonus), "stat.systemCharges", false)),
    SYSTEM_COOLDOWN_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getSystemCooldownBonus), "stat.shipSystemCooldown", true)),
    SYSTEM_COOLDOWN_MULT(statEffect(MULT, bonus(MutableShipStatsAPI::getSystemCooldownBonus), "stat.shipSystemCooldown", true)),
    SYSTEM_CHARGE_REGEN_PERCENT(statEffect(PERCENT, bonus(MutableShipStatsAPI::getSystemRegenBonus), "stat.shipSystemChargeRegeneration", false)),
    REPLACE_SYSTEM_WITH_CONCORD_SHIFT(new SystemSwapBacking(SecretsOfTheFrontierCompat.CONCORD_SHIFT_SYSTEM_ID, ConcordAfterimages::attach)),
    REPLACE_SYSTEM_WITH_FLEET_JUMP(new SystemSwapBacking(EmergentThreatsSubsystems.FLEET_JUMP_SYSTEM_ID)),
    SYSTEM_ACTIVATION_TIMEFLOW_PERCENT(listener(TemporalExhaustListener.TIMEFLOW_PERCENT_KEY, TemporalExhaustListener.class,
            TemporalExhaustListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return description(magnitude, DescribeContext.NONE);
        }

        @Override
        public StyledText description(float magnitude, DescribeContext context) {
            return EffectText.msg(this).arg("value", magnitude)
                    .arg("seconds", TemporalExhaustListener.taperSeconds(context.magnitudeOf(SYSTEM_ACTIVATION_TIMEFLOW_TAPER_SECONDS_FLAT)))
                    .arg("damage", TemporalExhaustListener.RIFT_DAMAGE).arg("cooldown", TemporalExhaustListener.COOLDOWN_SECONDS).styled();
        }
    },
    SYSTEM_ACTIVATION_TIMEFLOW_TAPER_SECONDS_FLAT(listener(TemporalExhaustListener.ADDITIONAL_TAPER_SECONDS_KEY, TemporalExhaustListener.class,
            TemporalExhaustListener::new)) {
        /*
         * @sps ship-system-skill-effect.taper-description
         * @what Format the localized description for additional timeflow taper duration.
         * @params magnitude - Additional taper seconds shown in the description.
         * @sideEffects Translation can cache the template and log a missing key once per catalogue.
         * @returns Styled text using the rounded magnitude for plural selection and the original magnitude for the value.
         */
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).count(Math.round(magnitude)).arg("value", magnitude).styled();
        }

        @Override
        public Set<SkillEffect> refines() {
            return Set.of(SYSTEM_ACTIVATION_TIMEFLOW_PERCENT);
        }
    },
    AUGMENTED_SYSTEM_REGEN_PERCENT {
        @Override
        public void apply(MutableShipStatsAPI stats, String modId, float magnitude) {
            StatMods.setPercent(stats.getSystemRegenBonus(), modId, LostSectorCompat.hasAugmentedSystems(stats.getVariant()) ? magnitude : 0f);
        }

        @Override
        public StyledText description(float magnitude) {
            return LostSectorCompat.isModEnabled() ? EffectText.templated(this, magnitude) : null;
        }
    },
    FRAGMENT_SWARM_SIZE_PERCENT(statEffect(PERCENT, dynamicMod(FragmentSwarms.SIZE_MOD_ID), "stat.fragmentSwarmSize", false)),
    FRAGMENT_REPLACEMENT_RATE_PERCENT(statEffect(PERCENT, dynamicStat("fragment_swarm_respawn_rate_mult"), "stat.fragmentReplacementRate", false)),
    STARDUST_CAPACITY_PERCENT(statEffect(PERCENT, dynamicStat(NightcrossStardust.CAPACITY_STAT), "stat.stardustCapacity", false)),
    STARDUST_REGENERATION_PERCENT(statEffect(PERCENT, dynamicStat(NightcrossStardust.REGENERATION_STAT), "stat.stardustRegeneration", false)),
    STARDUST_NEBULA_MOTES_FLAT(listener(StardustNebulaListener.MOTES_KEY, StardustNebulaListener.class, StardustNebulaListener::new)),
    STARDUST_NEBULA_REGENERATION_FLAT(listener(StardustNebulaListener.REGENERATION_PER_MINUTE_KEY, StardustNebulaListener.class,
            StardustNebulaListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("crewed", StardustNebulaListener.CREWED_REGENERATION_LESS_PERCENT)
                    .arg("phased", StardustNebulaListener.PHASED_REGENERATION_LESS_PERCENT).styled();
        }
    },
    FLUX_DISSIPATION_PER_STARDUST_MOTE_FLAT(listener(CosmicShuntListener.DISSIPATION_PER_MOTE_KEY, CosmicShuntListener.class,
            CosmicShuntListener::new)),
    HULL_PER_STARDUST_MOTE_SPENT_FLAT(listener(DreamEaterListener.HULL_PER_MOTE_KEY, DreamEaterListener.class, DreamEaterListener::new)),
    FLUX_LEVEL_STARDUST_REGENERATION_PERCENT(listener(RageFueledListener.FLUX_LEVEL_REGENERATION_PERCENT_KEY, RageFueledListener.class,
            RageFueledListener::new)),
    MISSING_HULL_STARDUST_REGENERATION_PERCENT(listener(RageFueledListener.MISSING_HULL_REGENERATION_PERCENT_KEY, RageFueledListener.class,
            RageFueledListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("threshold", RageFueledListener.FULL_EFFECT_HULL_LEVEL_PERCENT).styled();
        }
    },
    ENERGY_MISSILE_WEAPON_DAMAGE_PERCENT_PER_STARDUST_MOTE(listener(SoulStealerListener.DAMAGE_PERCENT_PER_MOTE_KEY,
            SoulStealerListener.class, SoulStealerListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("max", SoulStealerListener.MAX_DAMAGE_PERCENT).styled();
        }
    },
    STARDUST_MOTES_ON_KILL_FLAT(listener(SoulStealerListener.MOTES_PER_KILL_KEY, SoulStealerListener.class, SoulStealerListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("frigate", magnitude * SoulStealerListener.killMultiple(HullSize.FRIGATE))
                    .arg("destroyer", magnitude * SoulStealerListener.killMultiple(HullSize.DESTROYER))
                    .arg("cruiser", magnitude * SoulStealerListener.killMultiple(HullSize.CRUISER))
                    .arg("capital", magnitude * SoulStealerListener.killMultiple(HullSize.CAPITAL_SHIP)).styled();
        }
    },
    STARDUST_MOTES_PER_HULL_LOST_FLAT(listener(StardustFromHullDamageListener.MOTES_KEY, StardustFromHullDamageListener.class,
            StardustFromHullDamageListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("percent", StardustFromHullDamageListener.HULL_PERCENT_PER_STEP).styled();
        }
    },
    STARDUST_MOTES_ON_NEARBY_DESTRUCTION_FLAT(listener(StardustFromNearbyDestructionListener.MOTES_KEY,
            StardustFromNearbyDestructionListener.class, StardustFromNearbyDestructionListener::new)) {
        @Override
        public StyledText description(float magnitude) {
            return EffectText.msg(this).arg("value", magnitude).arg("range", StardustFromNearbyDestructionListener.RANGE).styled();
        }
    };

    private final EffectBacking backing;

    ShipSystemSkillEffect() {
        this(null);
    }

    ShipSystemSkillEffect(EffectBacking backing) {
        this.backing = backing;
    }

    @Override
    public EffectBacking backing() {
        return backing;
    }
}
