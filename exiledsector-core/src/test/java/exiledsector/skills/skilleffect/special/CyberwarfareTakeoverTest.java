package exiledsector.skills.skilleffect.special;

import com.fs.starfarer.api.characters.PersonAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CyberwarfareTakeoverTest {

    private static ShipAPI captainedBy(String... skills) {
        PersonAPI captain = mock(PersonAPI.class, RETURNS_DEEP_STUBS);
        for (String skill : skills) {
            when(captain.getStats().getSkillLevel(skill)).thenReturn(1f);
        }
        ShipAPI ship = mock(ShipAPI.class);
        when(ship.getCaptain()).thenReturn(captain);
        return ship;
    }

    @Test
    void takenOverAttacksAreKeptWhileTheCaptainStillHasCyberwarfare() {
        CyberwarfareTakeover takeover = new CyberwarfareTakeover(captainedBy(CyberwarfareTakeover.CYBERWARFARE_SKILL));

        assertFalse(takeover.handsBack(CyberwarfareAttack.SHIP_INTRUSION));
        assertFalse(takeover.handsBack(CyberwarfareAttack.FIGHTER_OVERRIDE));
    }

    @Test
    void takenOverAttacksAreHandedBackWhenTheCaptainLosesCyberwarfare() {
        CyberwarfareTakeover takeover = new CyberwarfareTakeover(captainedBy());

        assertTrue(takeover.handsBack(CyberwarfareAttack.SHIP_INTRUSION));
        assertTrue(takeover.handsBack(CyberwarfareAttack.FIGHTER_OVERRIDE));
    }

    @Test
    void aJubilantTechSirenCaptainGetsSotfsOwnHacksBack() {
        CyberwarfareTakeover takeover = new CyberwarfareTakeover(
                captainedBy(CyberwarfareTakeover.CYBERWARFARE_SKILL, CyberwarfareTakeover.JUBILANT_TECH_SIREN_SKILL));

        assertTrue(takeover.handsBack(CyberwarfareAttack.SHIP_INTRUSION));
    }

    @Test
    void aBreachingWarpRefreshIsConsumedOnce() {
        ShipAPI ship = captainedBy(CyberwarfareTakeover.CYBERWARFARE_SKILL);
        Map<String, Object> customData = new HashMap<>();
        customData.put(CyberwarfareTakeover.COOLDOWN_REFRESH_KEY, true);
        when(ship.getCustomData()).thenReturn(customData);

        assertTrue(CyberwarfareTakeover.consumeCooldownRefresh(ship));
        assertFalse(CyberwarfareTakeover.consumeCooldownRefresh(ship));
    }

    @Test
    void theMakeshiftSuiteIsNeverHandedBack() {
        assertFalse(new CyberwarfareTakeover(captainedBy()).handsBack(CyberwarfareAttack.MAKESHIFT_SUITE));
    }
}
