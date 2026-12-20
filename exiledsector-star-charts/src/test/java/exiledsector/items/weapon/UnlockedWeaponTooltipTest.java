package exiledsector.items.weapon;

import exiledsector.i18n.StyledText;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class UnlockedWeaponTooltipTest {

    @Test
    void highlightedValuesBecomePlaceholdersAndLiteralPercentSignsAreEscaped() {
        UnlockedWeaponTooltip.Block block = UnlockedWeaponTooltip.blockOf(List.of(
                StyledText.parse("<hl>Rare</hl> DRM-unlocked weapon"),
                StyledText.parse("<good>8%</good> increased damage."),
                StyledText.of("Up to 50% more fun.")));

        assertEquals("%s DRM-unlocked weapon\n%s increased damage.\nUp to 50%% more fun.", block.text());
        assertEquals("Rare|8%", block.highlights());
        assertEquals("Rare DRM-unlocked weapon\n8% increased damage.\nUp to 50% more fun.", String.format(block.text(), (Object[]) block.highlights().split("\\|")));
    }
}
