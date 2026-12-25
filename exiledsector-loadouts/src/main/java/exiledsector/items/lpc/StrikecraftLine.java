package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.combat.WeaponAPI;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.SkillTreeHullMod;
import exiledsector.items.weapon.UnlockedWeaponCombatLine;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatMode;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.aura.OwnStrikecraftReach;
import exiledsector.skills.skilleffect.defense.ArmorCells;
import exiledsector.skills.skilleffect.fighter.AffinityStrikecraft;

import java.util.HashSet;
import java.util.Set;

public interface StrikecraftLine {

    void apply(ShipAPI strikecraft, ShipAPI carrier, String modId, float value);

    static StrikecraftLine launched(SkillEffect treeEffect) {
        return (strikecraft, carrier, modId, value) -> treeEffect.applyToFighterSpawnedByShip(strikecraft, carrier, modId, value);
    }

    static StrikecraftLine launchedReduction(SkillEffect treeEffect) {
        return (strikecraft, carrier, modId, value) -> treeEffect.applyToFighterSpawnedByShip(strikecraft, carrier, modId, -value);
    }

    static StrikecraftLine stat(StatMode mode, StatTarget target) {
        return (strikecraft, carrier, modId, value) -> target.apply(strikecraft.getMutableStats(), modId, mode, value);
    }

    static StrikecraftLine reduction(StatTarget target) {
        return (strikecraft, carrier, modId, value) -> target.apply(strikecraft.getMutableStats(), modId, StatMode.MULT, -value);
    }

    static StrikecraftLine armor(StatMode mode) {
        return (strikecraft, carrier, modId, value) -> {
            StatBonus armor = strikecraft.getMutableStats().getArmorBonus();
            float baseArmor = strikecraft.getHullSpec().getArmorRating();
            float before = armor.computeEffective(baseArmor);
            StatTarget.bonus(MutableShipStatsAPI::getArmorBonus).apply(strikecraft.getMutableStats(), modId, mode, value);
            if (before > 0f) {
                ArmorCells.scale(strikecraft.getArmorGrid(), armor.computeEffective(baseArmor) / before);
            }
        };
    }

    static StrikecraftLine hullPercent() {
        return (strikecraft, carrier, modId, value) -> {
            StatBonus hull = strikecraft.getMutableStats().getHullBonus();
            float baseHull = strikecraft.getHullSpec().getHitpoints();
            float before = hull.computeEffective(baseHull);
            hull.modifyPercent(modId, value);
            if (before > 0f) {
                float hullRatio = hull.computeEffective(baseHull) / before;
                strikecraft.setMaxHitpoints(strikecraft.getMaxHitpoints() * hullRatio);
                strikecraft.setHitpoints(strikecraft.getHitpoints() * hullRatio);
            }
        };
    }

    static StrikecraftLine local(SkillEffect treeEffect) {
        return (strikecraft, carrier, modId, value) -> {
            treeEffect.apply(strikecraft.getMutableStats(), modId, value);
            treeEffect.applyToFighterSpawnedByShip(strikecraft, carrier, modId, value);
        };
    }

    static StrikecraftLine localFlag(SkillEffect treeEffect) {
        return (strikecraft, carrier, modId, value) -> {
            treeEffect.apply(strikecraft.getMutableStats(), modId, 1f);
            treeEffect.applyToFighterSpawnedByShip(strikecraft, carrier, modId, 1f);
        };
    }

    static StrikecraftLine carrierAurasAtAnyDistance() {
        StrikecraftLine flag = localFlag(AuraSkillEffect.AURAS_COVER_OWN_STRIKECRAFT_AT_ANY_DISTANCE);
        return (strikecraft, carrier, modId, value) -> {
            flag.apply(strikecraft, carrier, modId, value);
            if (carrier != null) {
                OwnStrikecraftReach.markCarrier(carrier);
            }
        };
    }

    static StrikecraftLine carrierAffinity() {
        return (strikecraft, carrier, modId, value) -> {
            ResolvedTree carrierTree = carrier == null ? null : SkillTreeHullMod.combatTreeOf(carrier);
            if (carrierTree != null) {
                AffinityStrikecraft.applyGranted(strikecraft, carrierTree.contributions());
            }
        };
    }

    static StrikecraftLine listener(Class<?> listenerClass, ListenerFactory factory) {
        return (strikecraft, carrier, modId, value) -> {
            if (value > 0f && strikecraft.getWing() != null && !strikecraft.hasListenerOfClass(listenerClass)) {
                strikecraft.addListener(factory.create(strikecraft, carrier, value));
            }
        };
    }

    static StrikecraftLine everyWeapon(UnlockedWeaponCombatLine weaponLine) {
        return (strikecraft, carrier, modId, value) -> {
            Set<String> installedWeaponIds = new HashSet<>();
            for (WeaponAPI weapon : strikecraft.getAllWeapons()) {
                if (installedWeaponIds.add(weapon.getId())) {
                    weaponLine.install(strikecraft, weapon, value);
                }
            }
        };
    }

    interface ListenerFactory {

        Object create(ShipAPI strikecraft, ShipAPI carrier, float value);
    }
}
