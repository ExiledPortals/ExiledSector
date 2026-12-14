package exiledsector.skills.npc.elite;

import exiledsector.skills.SkillType;
import exiledsector.skills.SkillTypeEffect;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.EffectBacking;
import exiledsector.skills.skilleffect.SimpleStatEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.StatTarget;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHitStatEffect;
import exiledsector.skills.skilleffect.weapon.CriticalHits;
import exiledsector.skills.skilleffect.weapon.WeaponScope;

import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;

public final class NpcCriticalStrikeNodes {

    private static final Set<CriticalHits.Stat> CHANCE_AND_MULTIPLIER = EnumSet.of(CriticalHits.Stat.CHANCE, CriticalHits.Stat.DAMAGE_BONUS,
            CriticalHits.Stat.CHANCE_AGAINST_HELPLESS);
    private static final Set<SkillEffect> STRIKECRAFT_CRITICAL_STRIKES = Set.of(FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_CHANCE_FLAT,
            FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_CHANCE_PERCENT, FighterSkillEffect.FIGHTER_CRITICAL_STRIKE_MULTIPLIER_FLAT);

    private NpcCriticalStrikeNodes() {
    }

    public static boolean servesFocus(SkillType type, Collection<NpcWeaponFamily> focusFamilies) {
        if (type == null) {
            return false;
        }
        for (SkillTypeEffect typeEffect : type.getEffects()) {
            if (typeEffect.magnitude() > 0f && servesFocus(typeEffect.effect(), focusFamilies)) {
                return true;
            }
        }
        return false;
    }

    private static boolean servesFocus(SkillEffect effect, Collection<NpcWeaponFamily> focusFamilies) {
        if (STRIKECRAFT_CRITICAL_STRIKES.contains(effect)) {
            return focusFamilies.contains(NpcWeaponFamily.STRIKECRAFT);
        }
        StatTarget.CriticalHit target = criticalStrikeTarget(effect);
        return target != null && familiesOf(target.scope()).stream().anyMatch(focusFamilies::contains);
    }

    private static Set<NpcWeaponFamily> familiesOf(WeaponScope scope) {
        return switch (scope) {
            case ALL -> EnumSet.complementOf(EnumSet.of(NpcWeaponFamily.STRIKECRAFT));
            case BALLISTIC -> EnumSet.of(NpcWeaponFamily.BALLISTIC);
            case MISSILE -> EnumSet.of(NpcWeaponFamily.MISSILE);
            case ENERGY -> EnumSet.of(NpcWeaponFamily.NON_BEAM_ENERGY, NpcWeaponFamily.BEAM);
            case NON_BEAM_ENERGY -> EnumSet.of(NpcWeaponFamily.NON_BEAM_ENERGY);
            case BEAM -> EnumSet.of(NpcWeaponFamily.BEAM);
        };
    }

    private static StatTarget.CriticalHit criticalStrikeTarget(SkillEffect effect) {
        EffectBacking backing = effect instanceof BackedSkillEffect backed ? backed.backing() : null;
        StatTarget target = null;
        if (backing instanceof CriticalHitStatEffect critical && !critical.lowerIsBetter()) {
            target = critical.target();
        } else if (backing instanceof SimpleStatEffect stat && !stat.lowerIsBetter()) {
            target = stat.target();
        }
        return target instanceof StatTarget.CriticalHit criticalHit && criticalHit.stat().dealerSide()
                && CHANCE_AND_MULTIPLIER.contains(criticalHit.stat()) ? criticalHit : null;
    }
}
