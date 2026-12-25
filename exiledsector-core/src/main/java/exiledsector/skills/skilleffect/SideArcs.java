package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatEngineAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageType;
import com.fs.starfarer.api.combat.EmpArcEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.ModSounds;
import exiledsector.skills.skilleffect.damage.HitDamageRestorer;
import org.lwjgl.util.vector.Vector2f;

import java.awt.Color;

public final class SideArcs {

    public record Style(float maxRange, String impactSound, float thickness, Color fringe, Color core) {
    }

    private SideArcs() {
    }

    public static EmpArcEntityAPI strike(ShipAPI source, Vector2f from, CombatEntityAPI fromAnchor, CombatEntityAPI target,
                                         float energyDamage, float emp, Style style) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return null;
        }
        return HitDamageRestorer.whileDealingSideDamage(() -> engine.spawnEmpArc(source, from, fromAnchor, target, DamageType.ENERGY,
                energyDamage, emp, style.maxRange(), ModSounds.orSilent(style.impactSound()), style.thickness(), style.fringe(), style.core()));
    }

    public static EmpArcEntityAPI strikeThroughShields(ShipAPI source, Vector2f from, CombatEntityAPI fromAnchor, CombatEntityAPI target,
                                                       float energyDamage, float emp, Style style) {
        CombatEngineAPI engine = Global.getCombatEngine();
        if (engine == null) {
            return null;
        }
        return HitDamageRestorer.whileDealingSideDamage(() -> engine.spawnEmpArcPierceShields(source, from, fromAnchor, target, DamageType.ENERGY,
                energyDamage, emp, style.maxRange(), ModSounds.orSilent(style.impactSound()), style.thickness(), style.fringe(), style.core()));
    }
}
