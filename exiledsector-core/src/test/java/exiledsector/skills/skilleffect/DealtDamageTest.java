package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class DealtDamageTest {

    private static ApplyDamageResultAPI hit(float hullDamage, float empDamage) {
        ApplyDamageResultAPI result = mock(ApplyDamageResultAPI.class);
        when(result.getDamageToHull()).thenReturn(hullDamage);
        when(result.getEmpDamage()).thenReturn(empDamage);
        return result;
    }

    @Test
    void everyReceiverOfTheDealerHearsItsHits() {
        ShipAPI dealer = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        List<Float> heard = new ArrayList<>();
        DealtDamage router = new DealtDamage();
        router.add(dealer, (hitTarget, result) -> heard.add(result.getDamageToHull()));
        router.add(dealer, (hitTarget, result) -> heard.add(result.getDamageToHull() * 2f));

        router.reportDamageApplied(dealer, target, hit(100f, 0f));

        assertEquals(List.of(100f, 200f), heard);
    }

    @Test
    void hitsFromOtherDealersAreIgnored() {
        ShipAPI dealer = mock(ShipAPI.class);
        List<Float> heard = new ArrayList<>();
        DealtDamage router = new DealtDamage();
        router.add(dealer, (hitTarget, result) -> heard.add(result.getDamageToHull()));

        router.reportDamageApplied(mock(ShipAPI.class), mock(ShipAPI.class), hit(100f, 0f));
        router.reportDamageApplied(mock(CombatEntityAPI.class), mock(ShipAPI.class), hit(100f, 0f));

        assertEquals(List.of(), heard);
    }

    @Test
    void shipDamageReceiversHearOnlyTheirPartOfHitsOnShips() {
        ShipAPI dealer = mock(ShipAPI.class);
        ShipAPI target = mock(ShipAPI.class);
        List<Float> hull = new ArrayList<>();
        List<Float> emp = new ArrayList<>();
        DealtDamage router = new DealtDamage();
        router.add(dealer, DealtDamage.shipDamage(ApplyDamageResultAPI::getDamageToHull, (hitShip, damage) -> hull.add(damage)));
        router.add(dealer, DealtDamage.shipDamage(ApplyDamageResultAPI::getEmpDamage, (hitShip, damage) -> emp.add(damage)));

        router.reportDamageApplied(dealer, target, hit(100f, 0f));
        router.reportDamageApplied(dealer, target, hit(0f, 40f));
        router.reportDamageApplied(dealer, mock(CombatEntityAPI.class), hit(70f, 30f));

        assertEquals(List.of(100f), hull);
        assertEquals(List.of(40f), emp);
    }

    @Test
    void aCreditedDroneFeedsOnlyTheReceiversThatCountDrones() {
        ShipAPI firingShip = mock(ShipAPI.class);
        ShipAPI drone = mock(ShipAPI.class);
        List<String> heard = new ArrayList<>();
        DealtDamage router = new DealtDamage();
        router.add(firingShip, (hitTarget, result) -> heard.add("own only"));
        router.addCountingDrones(firingShip, (hitTarget, result) -> heard.add("with drones"));

        router.creditDrone(drone, firingShip);
        router.creditDrone(mock(ShipAPI.class), mock(ShipAPI.class));
        router.reportDamageApplied(drone, mock(ShipAPI.class), hit(100f, 0f));

        assertEquals(List.of("with drones"), heard);
    }
}
