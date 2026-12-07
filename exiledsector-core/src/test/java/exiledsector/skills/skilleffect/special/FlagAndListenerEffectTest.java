package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.skills.skilleffect.BackedSkillEffect;
import exiledsector.skills.skilleffect.FlagEffect;
import exiledsector.skills.skilleffect.ListenerEffect;
import exiledsector.skills.skilleffect.SkillEffect;
import exiledsector.skills.skilleffect.aura.AuraSkillEffect;
import exiledsector.skills.skilleffect.battle.BattleSkillEffect;
import exiledsector.skills.skilleffect.defense.DefenseSkillEffect;
import exiledsector.skills.skilleffect.fighter.FighterSkillEffect;
import exiledsector.skills.skilleffect.flux.FluxSkillEffect;
import exiledsector.skills.skilleffect.logistics.LogisticsSkillEffect;
import exiledsector.skills.skilleffect.movement.MovementSkillEffect;
import exiledsector.skills.skilleffect.onhit.OnHitSkillEffect;
import exiledsector.skills.skilleffect.phase.PhaseSkillEffect;
import exiledsector.skills.skilleffect.readiness.ReadinessSkillEffect;
import exiledsector.skills.skilleffect.scar.ScarSkillEffect;
import exiledsector.skills.skilleffect.shield.ShieldSkillEffect;
import exiledsector.skills.skilleffect.shipsystem.ShipSystemSkillEffect;
import exiledsector.skills.skilleffect.stationmodule.StationModuleSkillEffect;
import exiledsector.skills.skilleffect.weapon.WeaponSkillEffect;
import exiledsector.testkit.TestGame;
import exiledsector.testkit.TestShip;
import exiledsector.testkit.TestStats;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class FlagAndListenerEffectTest {

    @RegisterExtension
    final TestGame game = TestGame.inCombat();

    @BeforeEach
    void setUp() {
        game.combat().listeners();
    }

    private static Stream<BackedSkillEffect> backedEffects() {
        return Stream.<SkillEffect[]>of(MovementSkillEffect.values(), FluxSkillEffect.values(), DefenseSkillEffect.values(),
                        ShieldSkillEffect.values(), PhaseSkillEffect.values(), ShipSystemSkillEffect.values(), WeaponSkillEffect.values(),
                        OnHitSkillEffect.values(), FighterSkillEffect.values(), AuraSkillEffect.values(), StationModuleSkillEffect.values(),
                        BattleSkillEffect.values(), ReadinessSkillEffect.values(), LogisticsSkillEffect.values(), SpecialSkillEffect.values(),
                        ScarSkillEffect.values())
                .flatMap(Arrays::stream)
                .filter(BackedSkillEffect.class::isInstance)
                .map(BackedSkillEffect.class::cast);
    }

    static Stream<BackedSkillEffect> flagEffects() {
        return backedEffects().filter(effect -> effect.backing() instanceof FlagEffect);
    }

    static Stream<BackedSkillEffect> listenerEffects() {
        return backedEffects().filter(effect -> effect.backing() != null && effect.backing().listenerType() != null
                && (effect.backing() instanceof ListenerEffect<?> || effect.backing() instanceof FlagEffect));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("flagEffects")
    void aFlagSwitchesItselfOnWhateverItsMagnitude(BackedSkillEffect effect) {
        MutableShipStatsAPI stats = TestStats.create();

        effect.apply(stats, "mod_id", 0f);

        assertEquals(1f, stats.getDynamic().getMod(((FlagEffect) effect.backing()).flagKey()).getFlatBonus());
        assertFalse(effect.supportsTemporaryGating());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("listenerEffects")
    void theEffectAttachesItsListenerOnceTheShipIsBuilt(BackedSkillEffect effect) {
        ShipAPI ship = TestShip.ship().build();
        Class<?> listenerType = effect.backing().listenerType();

        effect.applyAfterShipCreation(ship, "mod_id", 0f);

        assertEquals(1, ship.getListeners(listenerType).size());
    }
}
