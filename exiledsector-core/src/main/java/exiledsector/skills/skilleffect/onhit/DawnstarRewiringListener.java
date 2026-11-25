package exiledsector.skills.skilleffect.onhit;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.ShieldAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.impl.campaign.ids.Stats;
import exiledsector.ModSounds;
import exiledsector.skills.skilleffect.CombatQueries;
import exiledsector.skills.skilleffect.HitDamageRestorer;
import exiledsector.skills.skilleffect.ShipCombatListener;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

final class DawnstarRewiringListener extends ShipCombatListener implements AdvanceableListener {

    static final String BONUS_PERCENT_KEY = "exiledSector_dawnstarRewiringPercent";
    static final float PULSE_SECONDS = 1f;
    static final float PROTON_DAMAGE = 120f;
    static final float NEUTRON_DAMAGE = 30f;
    static final float ELECTRON_EMP = 150f;
    static final Set<String> IX_PARTICLE_BEAM_IDS = Set.of("dawnstar_lcpb_ix", "dawnstar_hcpb_ix", "daythorn_mapb_ix", "daythorn_tapb_ix");
    private static final float ELECTRON_ARC_DAMAGE = 1f;
    private static final float ELECTRON_ARC_RANGE = 100000f;
    private static final float ELECTRON_ARC_THICKNESS = 20f;
    private static final String ELECTRON_ARC_SOUND = "tachyon_lance_emp_impact";
    private static final Color ELECTRON_FRINGE = Color.BLUE;
    private static final Color ELECTRON_CORE = Color.WHITE;

    enum Mode {
        PROTON("ix_dawnstar_proton"),
        NEUTRON("ix_dawnstar_neutron"),
        ELECTRON("ix_dawnstar_electron");

        private final String hullModId;

        Mode(String hullModId) {
            this.hullModId = hullModId;
        }

        static Mode of(ShipVariantAPI variant) {
            if (variant == null) {
                return null;
            }
            for (Mode mode : values()) {
                if (variant.hasHullMod(mode.hullModId)) {
                    return mode;
                }
            }
            return null;
        }
    }

    private final Mode mode;
    private final Random random;
    private List<WeaponAPI> rewiredBeams;
    private float[] firingSeconds;

    DawnstarRewiringListener(ShipAPI ownerShip) {
        this(ownerShip, new Random());
    }

    DawnstarRewiringListener(ShipAPI ownerShip, Random random) {
        super(ownerShip);
        this.mode = Mode.of(ownerShip.getVariant());
        this.random = random;
    }

    static boolean isRewired(WeaponAPI weapon) {
        return weapon.isBeam() && !weapon.isBurstBeam() && !IX_PARTICLE_BEAM_IDS.contains(weapon.getId());
    }

    static float scaled(float baseValue, float bonusPercent) {
        return baseValue * bonusPercent / 100f;
    }

    @Override
    public void advance(float amount) {
        if (mode == null || !ownerIsAliveNotHulk()) {
            return;
        }
        if (rewiredBeams == null) {
            rewiredBeams = new ArrayList<>();
            for (WeaponAPI weapon : ownerShip.getAllWeapons()) {
                if (isRewired(weapon)) {
                    rewiredBeams.add(weapon);
                }
            }
            firingSeconds = new float[rewiredBeams.size()];
        }
        for (int i = 0; i < rewiredBeams.size(); i++) {
            BeamAPI beam = firstBeam(rewiredBeams.get(i));
            if (beam == null || beam.getBrightness() < 1f) {
                continue;
            }
            firingSeconds[i] += amount;
            if (firingSeconds[i] >= PULSE_SECONDS) {
                firingSeconds[i] -= PULSE_SECONDS;
                pulse(beam);
            }
        }
    }

    private static BeamAPI firstBeam(WeaponAPI weapon) {
        List<BeamAPI> beams = weapon.getBeams();
        return beams == null || beams.isEmpty() ? null : beams.get(0);
    }

    private void pulse(BeamAPI beam) {
        ShipAPI target = CombatQueries.hostileLiveShip(ownerShip, beam.getDamageTarget());
        CombatEngineAPI engine = Global.getCombatEngine();
        if (target == null || engine == null) {
            return;
        }
        Vector2f point = new Vector2f(beam.getRayEndPrevFrame());
        boolean shieldHit = isShieldHit(target, point);
        float bonusPercent = magnitude(BONUS_PERCENT_KEY);
        switch (mode) {
            case PROTON -> {
                if (!shieldHit) {
                    dealSideDamage(engine, target, point, scaled(PROTON_DAMAGE, bonusPercent), DamageType.HIGH_EXPLOSIVE);
                }
            }
            case NEUTRON -> {
                if (shieldHit) {
                    dealSideDamage(engine, target, point, scaled(NEUTRON_DAMAGE, bonusPercent), DamageType.KINETIC);
                }
            }
            case ELECTRON -> {
                if (!shieldHit || random.nextFloat() < electronPierceChance(target)) {
                    arc(engine, target, point, scaled(ELECTRON_EMP, bonusPercent));
                }
            }
        }
    }

    static boolean isShieldHit(ShipAPI target, Vector2f point) {
        ShieldAPI shield = target.getShield();
        return shield != null && shield.isOn() && shield.isWithinArc(point);
    }

    static float electronPierceChance(ShipAPI target) {
        return target.getHardFluxLevel() * target.getMutableStats().getDynamic().getValue(Stats.SHIELD_PIERCED_MULT);
    }

    private void dealSideDamage(CombatEngineAPI engine, ShipAPI target, Vector2f point, float damage, DamageType type) {
        HitDamageRestorer.whileDealingSideDamage(() -> {
            engine.applyDamage(target, point, damage, type, 0f, false, false, ownerShip);
            return null;
        });
    }

    private void arc(CombatEngineAPI engine, ShipAPI target, Vector2f point, float emp) {
        HitDamageRestorer.whileDealingSideDamage(() -> engine.spawnEmpArcPierceShields(ownerShip, point, target, target, DamageType.ENERGY,
                ELECTRON_ARC_DAMAGE, emp, ELECTRON_ARC_RANGE, ModSounds.orSilent(ELECTRON_ARC_SOUND), ELECTRON_ARC_THICKNESS, ELECTRON_FRINGE,
                ELECTRON_CORE));
    }
}
