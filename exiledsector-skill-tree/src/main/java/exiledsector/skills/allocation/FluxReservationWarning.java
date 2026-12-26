package exiledsector.skills.allocation;

import com.fs.starfarer.api.combat.ShipVariantAPI;
import exiledsector.effectsource.AuraOverflow;
import exiledsector.effectsource.ResolvedTree;
import exiledsector.i18n.Style;
import exiledsector.i18n.StyledText;
import exiledsector.i18n.Translation;
import exiledsector.skills.shiptree.ShipSkillData;
import exiledsector.skills.skilleffect.aura.FluxReservation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class FluxReservationWarning {

    private FluxReservationWarning() {
    }

    public static StyledText of(ResolvedTree resolvedTree, ShipSkillData shipData, ShipVariantAPI variant) {
        if (resolvedTree == null || !resolvedTree.auraOverflow().overLimit()) {
            return null;
        }
        AuraOverflow overflow = resolvedTree.auraOverflow();
        boolean fragments = FluxReservation.reservesFragments(resolvedTree.permanentTotals(), variant);
        float shownPercent = Math.round(overflow.requestedPercent() * 10f) / 10f;
        Set<String> uniqueNames = new LinkedHashSet<>();
        for (AuraOverflow.SwitchedOffAura switchedOff : overflow.switchedOffAuras()) {
            String sourceName = switchedOff.sourceName(shipData);
            uniqueNames.add(sourceName == null ? Translation.text("flux.overReserved.unnamedSource") : sourceName);
        }
        List<StyledText> sourceNames = new ArrayList<>();
        uniqueNames.forEach(name -> sourceNames.add(StyledText.styled(name, Style.HIGHLIGHT)));
        String pool = fragments ? "fragments" : "flux";
        if (sourceNames.isEmpty()) {
            return Translation.msg("flux.overReserved." + pool + ".nothingDisabled").arg("percent", shownPercent).styled();
        }
        return Translation.msg("flux.overReserved." + pool).arg("percent", shownPercent).arg("sources", Translation.list(sourceNames)).styled();
    }
}
