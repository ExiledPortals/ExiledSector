package exiledsector.skills.npc.report;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import exiledsector.skills.npc.elite.NpcEliteShips;
import exiledsector.skills.npc.faction.NpcVolumeGrants;
import exiledsector.skills.npc.flux.NpcFluxBalance;
import exiledsector.skills.npc.flux.NpcFluxBand;
import exiledsector.skills.npc.identity.NpcBuildIdentity;
import exiledsector.skills.npc.identity.NpcDefenceLayer;
import exiledsector.skills.npc.identity.NpcLayerBalance;
import exiledsector.skills.npc.identity.NpcWeaponFamily;
import exiledsector.skills.npc.ship.NpcFastHulls;
import exiledsector.skills.npc.ship.NpcFreedOp;
import exiledsector.skills.npc.splash.NpcKindredWeapons;
import exiledsector.skills.npc.plan.NpcSlotBuild;
import exiledsector.skills.npc.plan.NpcShipSlot;
import exiledsector.skills.npc.weapon.NpcArmamentRules;
import exiledsector.skills.npc.weapon.NpcSlotArmament;
import exiledsector.skills.npc.weapon.NpcWeaponRange;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyFloat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.withSettings;

final class NpcPaperSwitches implements AutoCloseable {

    private static final String SHIELD_LAYER_FIRST_CLASS = "exiledsector.skills.npc.build.NpcShieldLayerFirst";
    private static final String SHIP_VARIETY_CLASS = "exiledsector.skills.npc.inflate.NpcShipVariety";

    private final List<AutoCloseable> overrides = new ArrayList<>();

    private NpcPaperSwitches() {
    }

    static NpcPaperSwitches open(NpcPaperFleets.Build build) {
        NpcPaperSwitches switches = new NpcPaperSwitches();
        Set<NpcPaperFleets.Switch> off = build.switchesOff();
        if (build.fluxLimit() != null) {
            switches.limitFluxBands(build.fluxLimit());
        }
        if (build.paidOpShare() != null) {
            float share = build.paidOpShare();
            switches.staticMock(NpcFreedOp.class).when(NpcFreedOp::paidNodeOpShare).thenReturn(share);
        }
        if (off.contains(NpcPaperFleets.Switch.RANGE_SPREAD) || off.contains(NpcPaperFleets.Switch.DAMAGE_MIX)
                || off.contains(NpcPaperFleets.Switch.MAIN_FAMILY)) {
            switches.relaxArmamentRules(off);
        }
        if (off.contains(NpcPaperFleets.Switch.SHIELD_FIRST)) {
            switches.skipConstruction(SHIELD_LAYER_FIRST_CLASS);
        }
        if (off.contains(NpcPaperFleets.Switch.KINDRED)) {
            switches.staticMock(NpcKindredWeapons.class).when(() -> NpcKindredWeapons.closest(any())).thenReturn(List.of());
        }
        if (off.contains(NpcPaperFleets.Switch.VARIETY)) {
            switches.skipConstruction(SHIP_VARIETY_CLASS);
        }
        if (off.contains(NpcPaperFleets.Switch.PHASE_ZERO)) {
            switches.staticMock(NpcBuildIdentity.class).when(() -> NpcBuildIdentity.focusOf(any(), any()))
                    .thenAnswer(call -> phaseBlind((NpcBuildIdentity) call.callRealMethod()));
        }
        if (off.contains(NpcPaperFleets.Switch.SPLIT_LAYER)) {
            switches.staticMock(NpcLayerBalance.class).when(() -> NpcLayerBalance.balanced(anyString())).thenReturn(false);
        }
        if (off.contains(NpcPaperFleets.Switch.GRANTS)) {
            switches.staticMock(NpcVolumeGrants.class).when(() -> NpcVolumeGrants.pick(any(), any(), anyFloat(), any(), any()))
                    .thenReturn(NpcVolumeGrants.Picks.NONE);
        }
        if (off.contains(NpcPaperFleets.Switch.FAST_HULLS)) {
            MockedStatic<NpcFastHulls> fastHulls = switches.staticMock(NpcFastHulls.class);
            fastHulls.when(() -> NpcFastHulls.fast(anyString())).thenReturn(false);
            fastHulls.when(() -> NpcFastHulls.fast(any(ShipHullSpecAPI.class))).thenReturn(false);
        }
        if (off.contains(NpcPaperFleets.Switch.ELITE_MODIFIERS)) {
            MockedStatic<NpcEliteShips> eliteShips = switches.staticMock(NpcEliteShips.class);
            eliteShips.when(() -> NpcEliteShips.pickBeforeFitting(any())).thenAnswer(call -> null);
            eliteShips.when(() -> NpcEliteShips.pickAtLevelling(any())).thenAnswer(call -> null);
        }
        return switches;
    }

    private <T> MockedStatic<T> staticMock(Class<T> type) {
        MockedStatic<T> mocked = Mockito.mockStatic(type, withSettings().stubOnly().defaultAnswer(CALLS_REAL_METHODS));
        overrides.add(mocked);
        return mocked;
    }

    private void limitFluxBands(float limit) {
        staticMock(NpcFluxBand.class).when(() -> NpcFluxBand.of(any(), any(), anyBoolean(), any(), any())).thenAnswer(call -> {
            NpcFluxBand band = (NpcFluxBand) call.callRealMethod();
            return band.balances() ? new NpcFluxBand(limit) : band;
        });
    }

    private void relaxArmamentRules(Set<NpcPaperFleets.Switch> off) {
        staticMock(NpcFluxBalance.class).when(() -> NpcFluxBalance.armamentRulesOf(any(), any(), any())).thenAnswer(call -> {
            FleetMemberAPI member = call.getArgument(0);
            Set<NpcWeaponFamily> focusFamilies = call.getArgument(1);
            boolean damageMixOff = off.contains(NpcPaperFleets.Switch.DAMAGE_MIX);
            String jobId = damageMixOff ? null : call.getArgument(2);
            NpcWeaponRange range = NpcWeaponRange.UNMODIFIED;
            if (member.getStats() != null && member.getVariant() != null) {
                member.updateStats();
                range = NpcWeaponRange.fromHullModsOf(member.getStats(), member.getVariant());
            }
            NpcSlotBuild slot = NpcShipSlot.of(member);
            NpcArmamentRules.ShipFacts ship = NpcArmamentRules.ShipFacts.of(member);
            NpcArmamentRules rules = slot == null ? NpcArmamentRules.of(focusFamilies, jobId, range, ship)
                    : NpcArmamentRules.forSlot(focusFamilies, damageMixOff ? withoutDamageNeeds(slot.armament()) : slot.armament(), range, ship);
            if (!off.contains(NpcPaperFleets.Switch.RANGE_SPREAD) && !off.contains(NpcPaperFleets.Switch.MAIN_FAMILY)) {
                return rules;
            }
            NpcArmamentRules relaxed = mock(NpcArmamentRules.class, withSettings().spiedInstance(rules).defaultAnswer(CALLS_REAL_METHODS).stubOnly());
            if (off.contains(NpcPaperFleets.Switch.RANGE_SPREAD)) {
                doReturn(0f).when(relaxed).spreadExcess(any());
                doReturn(0f).when(relaxed).distanceFromWindow(any(), anyFloat());
            }
            if (off.contains(NpcPaperFleets.Switch.MAIN_FAMILY)) {
                doReturn(1f).when(relaxed).focusShare(any());
                doReturn(0f).when(relaxed).offSlotWeight(any());
                doReturn(false).when(relaxed).isOffSlot(any());
            }
            return relaxed;
        });
    }

    private void skipConstruction(String className) {
        try {
            overrides.add(Mockito.mockConstruction(Class.forName(className), withSettings().stubOnly()));
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    private static NpcBuildIdentity phaseBlind(NpcBuildIdentity identity) {
        Answer<Object> answer = call -> {
            if ("serves".equals(call.getMethod().getName()) && call.getArgument(1) == NpcDefenceLayer.PHASE
                    && !((NpcBuildIdentity) call.getMock()).layers().contains(NpcDefenceLayer.PHASE)) {
                return false;
            }
            Object result = call.callRealMethod();
            return result instanceof NpcBuildIdentity derived && result != call.getMock() ? phaseBlind(derived) : result;
        };
        return mock(NpcBuildIdentity.class, withSettings().spiedInstance(identity).defaultAnswer(answer).stubOnly());
    }

    @Override
    public void close() {
        List<AutoCloseable> closing = new ArrayList<>(overrides);
        Collections.reverse(closing);
        for (AutoCloseable override : closing) {
            try {
                override.close();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private static NpcSlotArmament withoutDamageNeeds(NpcSlotArmament armament) {
        return new NpcSlotArmament(armament.groups(), Set.of(), Set.of(), armament.minAnchor(), armament.maxAnchor(), armament.weaponRules());
    }
}
