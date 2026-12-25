package exiledsector.items.lpc;

import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.ShipVariantAPI;
import com.fs.starfarer.api.combat.listeners.AdvanceableListener;
import com.fs.starfarer.api.loading.FighterWingSpecAPI;
import exiledsector.ExiledSector;
import exiledsector.combat.LiveCombat;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.effectsource.ShipEffectContext;
import exiledsector.effectsource.ShipEffectSource;
import exiledsector.items.ItemType;
import exiledsector.items.unlocked.UnlockedItemLines;
import exiledsector.items.unlocked.UnlockedItemLoan;
import exiledsector.combat.TickTimer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class UnlockedLpcCombat implements ShipEffectSource {

    public static final UnlockedLpcCombat INSTANCE = new UnlockedLpcCombat();
    static final String LINES_KEY = "exiledSector_unlockedLpcLines";
    static final String MOD_ID_PREFIX = "exiledSector_unlockedLpc_";
    static final float RANGE_REFRESH_SECONDS = 0.5f;

    private UnlockedLpcCombat() {
    }

    @Override
    public void afterShipCreation(ShipAPI ship, ResolvedTree resolvedTree) {
        rescaleRanges(ship);
    }

    @Override
    public void afterModuleCreation(ShipEffectContext parentContext, ShipAPI module) {
        rescaleRanges(module);
    }

    @Override
    public void applyToFighter(ShipAPI fighter, ShipAPI ship) {
        applyLines(fighter, ship, lpcUid -> UnlockedItemLoan.ownedByUid(UnlockedLpc.class, lpcUid));
    }

    @Override
    public void applyToModuleFighter(ShipEffectContext parentContext, ShipAPI fighter, ShipAPI module) {
        applyLines(fighter, module, lpcUid -> UnlockedItemLoan.ownedByUid(UnlockedLpc.class, lpcUid));
    }

    static void rescaleRanges(ShipAPI carrier) {
        if (carrier == null || !ExiledSector.domainEnabledFor(ItemType.LPC) || !rescaleOnce(carrier)) {
            return;
        }
        if (LiveCombat.engineOrNull() != null && !carrier.hasListenerOfClass(RangeRefresh.class)) {
            carrier.addListener(new RangeRefresh(carrier));
        }
    }

    static boolean rescaleOnce(ShipAPI carrier) {
        ShipVariantAPI variant = carrier.getVariant();
        List<String> wingIds = variant == null ? null : variant.getWings();
        boolean rescaled = false;
        for (int wingIndex = 0; wingIds != null && wingIndex < wingIds.size(); wingIndex++) {
            String wingId = variant.getWingId(wingIndex);
            WingSpecEdit.WingRange wingRange = UnlockedLpcSpecs.wingRange(wingId);
            FighterWingSpecAPI spec = wingRange.rescales() ? UnlockedLpcSpecs.spec(UnlockedLpcSpecs.uidOf(wingId)) : null;
            if (spec != null) {
                spec.setRange(wingRange.rangeFor(carrier.getMutableStats()));
                rescaled = true;
            }
        }
        return rescaled;
    }

    static void applyLines(ShipAPI fighter, ShipAPI carrier, Function<String, UnlockedLpc> lpcsByUid) {
        String wingId = fighter == null || fighter.getWing() == null ? null : fighter.getWing().getWingId();
        String lpcUid = UnlockedLpcSpecs.uidOf(wingId);
        if (lpcUid == null || carrier == null || !ExiledSector.domainEnabledFor(ItemType.LPC)) {
            return;
        }
        for (UnlockedItemLines.ModifierLine<UnlockedLpcModifier> line : linesOf(carrier, lpcUid, lpcsByUid)) {
            StrikecraftLine strikecraftLine = line.modifier().strikecraftLine();
            if (strikecraftLine != null) {
                strikecraftLine.apply(fighter, carrier, MOD_ID_PREFIX + line.modifier().name(), line.value());
            }
        }
    }

    // unchecked: only this class writes the carrier's line cache, always as a map of uid to lines
    @SuppressWarnings("unchecked")
    private static List<UnlockedItemLines.ModifierLine<UnlockedLpcModifier>> linesOf(ShipAPI carrier, String lpcUid,
            Function<String, UnlockedLpc> lpcsByUid) {
        Map<String, List<UnlockedItemLines.ModifierLine<UnlockedLpcModifier>>> linesByUid;
        if (carrier.getCustomData().get(LINES_KEY) instanceof Map<?, ?> cached) {
            linesByUid = (Map<String, List<UnlockedItemLines.ModifierLine<UnlockedLpcModifier>>>) cached;
        } else {
            linesByUid = new HashMap<>();
            carrier.setCustomData(LINES_KEY, linesByUid);
        }
        return linesByUid.computeIfAbsent(lpcUid, uid -> {
            UnlockedLpc lpc = lpcsByUid.apply(uid);
            return lpc == null ? List.of() : UnlockedItemLines.of(lpc, UnlockedLpcModifier.class);
        });
    }

    static final class RangeRefresh implements AdvanceableListener {

        private final ShipAPI carrier;
        private final TickTimer refreshTimer = new TickTimer(RANGE_REFRESH_SECONDS);

        RangeRefresh(ShipAPI carrier) {
            this.carrier = carrier;
        }

        @Override
        public void advance(float amount) {
            if (refreshTimer.advance(amount)) {
                rescaleOnce(carrier);
            }
        }
    }
}
