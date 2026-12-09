package exiledsector.skills.skilleffect.weapon;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static exiledsector.skills.skilleffect.StatMode.FLAT;
import static exiledsector.skills.skilleffect.StatMode.MULT;
import static exiledsector.skills.skilleffect.StatMode.PERCENT;
import static exiledsector.skills.skilleffect.StatTarget.bonus;
import static exiledsector.skills.skilleffect.StatTarget.liveBonus;
import static exiledsector.skills.skilleffect.StatTarget.liveStat;
import static exiledsector.skills.skilleffect.StatTarget.stat;
import static exiledsector.skills.skilleffect.weapon.WeaponScope.ALL;
import static exiledsector.skills.skilleffect.weapon.WeaponScope.BEAM;
import static exiledsector.skills.skilleffect.weapon.WeaponScope.MISSILE;
import static exiledsector.skills.skilleffect.weapon.WeaponScope.NON_BEAM_ENERGY;

public enum WeaponStatFamily {

    DAMAGE(true, EnumSet.allOf(StatMode.class),
            Targets.typed(liveStat(MutableShipStatsAPI::getBallisticWeaponDamageMult),
                            liveStat(MutableShipStatsAPI::getMissileWeaponDamageMult),
                            liveStat(MutableShipStatsAPI::getEnergyWeaponDamageMult))
                    .with(BEAM, liveStat(MutableShipStatsAPI::getBeamWeaponDamageMult))
                    .with(NON_BEAM_ENERGY, new StatTarget.Compensated(liveStat(MutableShipStatsAPI::getEnergyWeaponDamageMult),
                            liveStat(MutableShipStatsAPI::getBeamWeaponDamageMult), EnumSet.allOf(StatMode.class)))),
    RANGE(true, EnumSet.allOf(StatMode.class),
            Targets.typed(liveBonus(MutableShipStatsAPI::getBallisticWeaponRangeBonus),
                            liveBonus(MutableShipStatsAPI::getMissileWeaponRangeBonus),
                            liveBonus(MutableShipStatsAPI::getEnergyWeaponRangeBonus))
                    .with(BEAM, liveBonus(MutableShipStatsAPI::getBeamWeaponRangeBonus))
                    .with(NON_BEAM_ENERGY, new StatTarget.Compensated(liveBonus(MutableShipStatsAPI::getEnergyWeaponRangeBonus),
                            liveBonus(MutableShipStatsAPI::getBeamWeaponRangeBonus), EnumSet.allOf(StatMode.class)))),
    FLUX_COST(true, EnumSet.of(PERCENT, MULT),
            Targets.typed(liveBonus(MutableShipStatsAPI::getBallisticWeaponFluxCostMod),
                            liveBonus(MutableShipStatsAPI::getMissileWeaponFluxCostMod),
                            liveBonus(MutableShipStatsAPI::getEnergyWeaponFluxCostMod))
                    .with(BEAM, StatTarget.limitedTo(liveStat(MutableShipStatsAPI::getBeamWeaponFluxCostMult), EnumSet.of(MULT)))
                    .with(NON_BEAM_ENERGY, new StatTarget.Compensated(liveBonus(MutableShipStatsAPI::getEnergyWeaponFluxCostMod),
                            liveStat(MutableShipStatsAPI::getBeamWeaponFluxCostMult), EnumSet.of(MULT)))),
    RATE_OF_FIRE(true, EnumSet.of(PERCENT, MULT),
            Targets.typed(liveStat(MutableShipStatsAPI::getBallisticRoFMult),
                    liveStat(MutableShipStatsAPI::getMissileRoFMult),
                    liveStat(MutableShipStatsAPI::getEnergyRoFMult))) {
        @Override
        public StyledText description(List<WeaponScope> scopes, StatMode mode, float magnitude) {
            StyledText text = super.description(scopes, mode, magnitude);
            boolean reachesBeams = scopes.contains(ALL) || scopes.contains(WeaponScope.ENERGY);
            return reachesBeams ? withNote(text, "weapon.note.burstBeam") : text;
        }
    },
    AMMO(true, EnumSet.allOf(StatMode.class),
            Targets.typed(bonus(MutableShipStatsAPI::getBallisticAmmoBonus),
                            bonus(MutableShipStatsAPI::getMissileAmmoBonus),
                            bonus(MutableShipStatsAPI::getEnergyAmmoBonus))
                    .with(BEAM, new StatTarget.PerWeaponAmmo(BEAM, false))
                    .with(NON_BEAM_ENERGY, new StatTarget.PerWeaponAmmo(NON_BEAM_ENERGY, false))),
    AMMO_REGEN(true, EnumSet.of(PERCENT, MULT),
            Targets.typed(stat(MutableShipStatsAPI::getBallisticAmmoRegenMult),
                            stat(MutableShipStatsAPI::getMissileAmmoRegenMult),
                            stat(MutableShipStatsAPI::getEnergyAmmoRegenMult))
                    .with(BEAM, new StatTarget.PerWeaponAmmo(BEAM, true))
                    .with(NON_BEAM_ENERGY, new StatTarget.PerWeaponAmmo(NON_BEAM_ENERGY, true))),
    PROJECTILE_SPEED(true, EnumSet.of(PERCENT, MULT),
            Targets.typed(liveStat(MutableShipStatsAPI::getBallisticProjectileSpeedMult),
                            liveBonus(MutableShipStatsAPI::getMissileMaxSpeedBonus),
                            new StatTarget.Composite(List.of(liveStat(MutableShipStatsAPI::getEnergyProjectileSpeedMult),
                                    liveBonus(MutableShipStatsAPI::getBeamSpeedMod))))
                    .with(NON_BEAM_ENERGY, liveStat(MutableShipStatsAPI::getEnergyProjectileSpeedMult))
                    .with(BEAM, liveBonus(MutableShipStatsAPI::getBeamSpeedMod))),
    TURN_RATE(true, EnumSet.of(PERCENT, MULT),
            Targets.allOnly(new StatTarget.Composite(List.of(bonus(MutableShipStatsAPI::getWeaponTurnRateBonus),
                            bonus(MutableShipStatsAPI::getBeamWeaponTurnRateBonus))))
                    .with(BEAM, bonus(MutableShipStatsAPI::getBeamWeaponTurnRateBonus))),
    DURABILITY(true, EnumSet.of(PERCENT, MULT),
            Targets.allOnly(bonus(MutableShipStatsAPI::getWeaponHealthBonus))),
    RECOIL(true, EnumSet.of(PERCENT, MULT),
            Targets.allOnly(new StatTarget.Composite(List.of(liveStat(MutableShipStatsAPI::getMaxRecoilMult),
                    liveStat(MutableShipStatsAPI::getRecoilPerShotMult), liveStat(MutableShipStatsAPI::getRecoilDecayMult))))),
    RANGE_FALLOFF(true, EnumSet.of(PERCENT, MULT),
            Targets.allOnly(stat(MutableShipStatsAPI::getWeaponRangeMultPastThreshold))),
    RANGE_THRESHOLD(false, EnumSet.of(FLAT),
            Targets.allOnly(stat(MutableShipStatsAPI::getWeaponRangeThreshold))),
    AUTOFIRE_ACCURACY(false, EnumSet.of(PERCENT),
            Targets.allOnly(new StatTarget.PercentagePoints(MutableShipStatsAPI::getAutofireAimAccuracy))),
    FLIGHT_ACCELERATION(false, EnumSet.of(PERCENT, MULT),
            Targets.missileOnly(bonus(MutableShipStatsAPI::getMissileAccelerationBonus))),
    FLIGHT_TURN_RATE(false, EnumSet.of(PERCENT, MULT),
            Targets.missileOnly(bonus(MutableShipStatsAPI::getMissileMaxTurnRateBonus))),
    FLIGHT_TURN_ACCELERATION(false, EnumSet.of(PERCENT, MULT),
            Targets.missileOnly(bonus(MutableShipStatsAPI::getMissileTurnAccelerationBonus))),
    FLIGHT_MANEUVERABILITY(false, EnumSet.of(PERCENT, MULT),
            Targets.missileOnly(new StatTarget.Composite(List.of(bonus(MutableShipStatsAPI::getMissileAccelerationBonus),
                    bonus(MutableShipStatsAPI::getMissileMaxTurnRateBonus), bonus(MutableShipStatsAPI::getMissileTurnAccelerationBonus))))),
    GUIDANCE(false, EnumSet.of(FLAT),
            Targets.missileOnly(stat(MutableShipStatsAPI::getMissileGuidance))) {
        @Override
        public StyledText description(List<WeaponScope> scopes, StatMode mode, float magnitude) {
            return mode == FLAT ? Translation.styled("weapon.guidanceImproved") : super.description(scopes, mode, magnitude);
        }
    },
    ECCM_CHANCE(false, EnumSet.of(PERCENT),
            Targets.missileOnly(new StatTarget.PercentagePoints(MutableShipStatsAPI::getEccmChance))),
    HEALTH(false, EnumSet.of(PERCENT, MULT),
            Targets.missileOnly(bonus(MutableShipStatsAPI::getMissileHealthBonus)));

    private final String statKey;
    private final boolean qualifiedByScope;
    private final Set<StatMode> modes;
    private final Map<WeaponScope, StatTarget> targets;

    WeaponStatFamily(boolean qualifiedByScope, Set<StatMode> modes, Targets targets) {
        this.statKey = "weapon.stat." + name();
        this.qualifiedByScope = qualifiedByScope;
        this.modes = Collections.unmodifiableSet(modes);
        this.targets = targets.build();
    }

    public boolean lowerIsBetter() {
        return this == FLUX_COST || this == RECOIL;
    }

    public StatTarget target(WeaponScope scope) {
        return targets.get(scope);
    }

    boolean supports(WeaponScope scope, StatMode mode) {
        StatTarget target = targets.get(scope);
        return target != null && modes.contains(mode) && target.supports(mode);
    }

    public final StyledText description(WeaponScope scope, StatMode mode, float magnitude) {
        return description(List.of(scope), mode, magnitude);
    }

    public StyledText description(List<WeaponScope> scopes, StatMode mode, float magnitude) {
        String stat = qualifiedByScope ? WeaponScope.qualify(scopes, statKey) : Translation.text(statKey);
        StyledText text = mode.description(magnitude, stat);
        boolean perWeapon = scopes.stream().anyMatch(scope -> targets.get(scope) instanceof StatTarget.PerWeaponAmmo);
        return perWeapon ? withNote(text, "weapon.note.perWeapon") : text;
    }

    boolean qualifiedByScope() {
        return qualifiedByScope;
    }

    private static StyledText withNote(StyledText text, String noteKey) {
        return Translation.msg("format.sentences").arg("a", text).arg("b", Translation.styled(noteKey)).styled();
    }

    private static final class Targets {

        private final Map<WeaponScope, StatTarget> byScope = new EnumMap<>(WeaponScope.class);

        static Targets typed(StatTarget ballistic, StatTarget missile, StatTarget energy) {
            return new Targets()
                    .with(WeaponScope.BALLISTIC, ballistic)
                    .with(MISSILE, missile)
                    .with(WeaponScope.ENERGY, energy)
                    .with(ALL, new StatTarget.Composite(List.of(ballistic, missile, energy)));
        }

        static Targets allOnly(StatTarget all) {
            return new Targets().with(ALL, all);
        }

        static Targets missileOnly(StatTarget missile) {
            return new Targets().with(MISSILE, missile);
        }

        Targets with(WeaponScope scope, StatTarget target) {
            byScope.put(scope, target);
            return this;
        }

        Map<WeaponScope, StatTarget> build() {
            return Collections.unmodifiableMap(new EnumMap<>(byScope));
        }
    }
}
