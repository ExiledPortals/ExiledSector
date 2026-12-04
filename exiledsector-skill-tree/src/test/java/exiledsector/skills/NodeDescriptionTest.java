package exiledsector.skills;

import exiledsector.i18n.StyledText;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;

class NodeDescriptionTest {

    private static final NodeDescription DESCRIPTION = new NodeDescription(
            List.of(new DescriptionLine(StyledText.of("effect"), true)),
            List.of(new DescriptionLine(StyledText.of("detail"), false)));

    @Test
    void trailingEffectsGoAfterTheExistingEffects() {
        NodeDescription extended = DESCRIPTION.withEffect(StyledText.of("one"))
                .withEffects(List.of(new DescriptionLine(StyledText.of("two"), true)));

        assertEquals(List.of("effect", "one", "two"), plain(extended.effects()));
        assertFalse(extended.effects().get(1).lowerIsBetter());
        assertEquals(DESCRIPTION.details(), extended.details());
    }

    @Test
    void leadingEffectsGoBeforeTheExistingEffectsInTheirOwnOrder() {
        NodeDescription extended = DESCRIPTION.withLeadingEffect(StyledText.of("cost"))
                .withLeadingEffects(List.of(StyledText.of("first"), StyledText.of("second")));

        assertEquals(List.of("first", "second", "cost", "effect"), plain(extended.effects()));
        assertEquals(DESCRIPTION.details(), extended.details());
    }

    @Test
    void detailsGoAfterTheExistingDetails() {
        NodeDescription extended = DESCRIPTION.withDetail(StyledText.of("tags"));

        assertEquals(List.of("detail", "tags"), plain(extended.details()));
        assertEquals(DESCRIPTION.effects(), extended.effects());
    }

    @Test
    void nothingToAddKeepsTheSameDescription() {
        assertSame(DESCRIPTION, DESCRIPTION.withEffect(null));
        assertSame(DESCRIPTION, DESCRIPTION.withEffects(List.of()));
        assertSame(DESCRIPTION, DESCRIPTION.withLeadingEffect(null));
        assertSame(DESCRIPTION, DESCRIPTION.withLeadingEffects(List.of()));
        assertSame(DESCRIPTION, DESCRIPTION.withDetail(null));
    }

    private static List<String> plain(List<DescriptionLine> lines) {
        return lines.stream().map(DescriptionLine::plain).toList();
    }
}
