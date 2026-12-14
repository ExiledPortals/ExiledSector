package exiledsector.skills.npc.elite;

import exiledsector.skills.SkillTier;
import exiledsector.skills.SkillType;
import exiledsector.skills.TestTrees;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NpcCriticalStrikeNodesTest {

    private static final Set<NpcWeaponFamily> BALLISTIC_SHIP = Set.of(NpcWeaponFamily.BALLISTIC);
    private static final Set<NpcWeaponFamily> BEAM_SHIP = Set.of(NpcWeaponFamily.BEAM);
    private static final Set<NpcWeaponFamily> CARRIER = Set.of(NpcWeaponFamily.STRIKECRAFT);
    private static final Set<NpcWeaponFamily> EVERY_FAMILY = EnumSet.allOf(NpcWeaponFamily.class);

    private static SkillType typeWith(SkillEffect effect, float magnitude) {
        return TestTrees.typeWithEffect(effect.name().toLowerCase(), effect.name(), SkillTier.SMALL, effect, magnitude);
    }

    @Test
    void chanceAndMultiplierNodesOnAllWeaponsServeEveryGunship() {
        SkillType chance = typeWith(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT, 20f);
        SkillType multiplier = typeWith(WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_FLAT, 4f);

        assertTrue(NpcCriticalStrikeNodes.servesFocus(chance, BALLISTIC_SHIP));
        assertTrue(NpcCriticalStrikeNodes.servesFocus(multiplier, BEAM_SHIP));
    }

    @Test
    void allWeaponNodesDoNotServeACarrierBecauseItsWingsRollTheirOwnCriticalStrikes() {
        assertFalse(NpcCriticalStrikeNodes.servesFocus(typeWith(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT, 20f), CARRIER));
        assertFalse(NpcCriticalStrikeNodes.servesFocus(typeWith(WeaponSkillEffect.CRITICAL_STRIKE_MULTIPLIER_FLAT, 4f), CARRIER));
    }

    @Test
    void scopedNodesServeOnlyTheirOwnWeaponFamily() {
        SkillType beamChance = typeWith(WeaponSkillEffect.BEAM_WEAPON_CRITICAL_STRIKE_CHANCE_FLAT, 5f);
        SkillType strikecraftChance = typeWith(FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT, 5f);

        assertTrue(NpcCriticalStrikeNodes.servesFocus(beamChance, BEAM_SHIP));
        assertFalse(NpcCriticalStrikeNodes.servesFocus(beamChance, BALLISTIC_SHIP));
        assertTrue(NpcCriticalStrikeNodes.servesFocus(strikecraftChance, CARRIER));
        assertFalse(NpcCriticalStrikeNodes.servesFocus(strikecraftChance, BALLISTIC_SHIP));
    }

    @Test
    void defensiveAndPenaltyNodesAreNotCriticalStrikeNodes() {
        assertFalse(NpcCriticalStrikeNodes.servesFocus(typeWith(DefenseSkillEffect.CRITICAL_STRIKE_EXTRA_DAMAGE_TAKEN_PERCENT, -20f), EVERY_FAMILY));
        assertFalse(NpcCriticalStrikeNodes.servesFocus(typeWith(WeaponSkillEffect.CRITICAL_STRIKE_CHANCE_PERCENT, -10f), EVERY_FAMILY));
        assertFalse(NpcCriticalStrikeNodes.servesFocus(typeWith(WeaponSkillEffect.CRITICAL_STRIKE_AMMO_RELOAD_FLAT, 1f), EVERY_FAMILY));
    }
}
