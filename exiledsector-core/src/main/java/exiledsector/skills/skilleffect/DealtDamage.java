package exiledsector.skills.skilleffect;

import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.listeners.ApplyDamageResultAPI;
import com.fs.starfarer.api.combat.listeners.DamageListener;
import exiledsector.LiveCombat;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToDoubleFunction;

public final class DealtDamage implements DamageListener {

    @FunctionalInterface
    public interface Receiver {
        void onDamageDealt(CombatEntityAPI target, ApplyDamageResultAPI result);
    }

    @FunctionalInterface
    public interface ShipDamageReceiver {
        void onDamageDealt(ShipAPI target, float damage);
    }

    private record Registration(Receiver receiver, boolean countsDrones) {
    }

    private final Map<ShipAPI, List<Registration>> registrationsByDealer = new IdentityHashMap<>();

    public static void register(ShipAPI dealer, Receiver receiver) {
        registerInCombat(dealer, new Registration(receiver, false));
    }

    public static void registerCountingDrones(ShipAPI dealer, Receiver receiver) {
        registerInCombat(dealer, new Registration(receiver, true));
    }

    public static void onHullDamage(ShipAPI dealer, ShipDamageReceiver receiver) {
        register(dealer, shipDamage(ApplyDamageResultAPI::getDamageToHull, receiver));
    }

    public static void onEmpDamage(ShipAPI dealer, ShipDamageReceiver receiver) {
        register(dealer, shipDamage(ApplyDamageResultAPI::getEmpDamage, receiver));
    }

    public static void creditDroneTo(ShipAPI drone, ShipAPI firingShip) {
        DealtDamage router = LiveCombat.engineOrNull() == null ? null : SkillEffectSupport.existingEngineListener(DealtDamage.class);
        if (router != null) {
            router.creditDrone(drone, firingShip);
        }
    }

    static Receiver shipDamage(ToDoubleFunction<ApplyDamageResultAPI> damageOf, ShipDamageReceiver receiver) {
        return (target, result) -> {
            float damage = (float) damageOf.applyAsDouble(result);
            if (target instanceof ShipAPI targetShip && damage > 0f) {
                receiver.onDamageDealt(targetShip, damage);
            }
        };
    }

    private static void registerInCombat(ShipAPI dealer, Registration registration) {
        if (LiveCombat.engineOrNull() != null) {
            SkillEffectSupport.ensureEngineListener(DealtDamage.class, DealtDamage::new).add(dealer, registration);
        }
    }

    void add(ShipAPI dealer, Receiver receiver) {
        add(dealer, new Registration(receiver, false));
    }

    void addCountingDrones(ShipAPI dealer, Receiver receiver) {
        add(dealer, new Registration(receiver, true));
    }

    private void add(ShipAPI dealer, Registration registration) {
        registrationsByDealer.computeIfAbsent(dealer, ship -> new ArrayList<>(2)).add(registration);
    }

    void creditDrone(ShipAPI drone, ShipAPI firingShip) {
        List<Registration> firingShipRegistrations = registrationsByDealer.get(firingShip);
        if (firingShipRegistrations == null) {
            return;
        }
        for (Registration registration : firingShipRegistrations) {
            if (registration.countsDrones()) {
                add(drone, registration);
            }
        }
    }

    @Override
    public void reportDamageApplied(Object source, CombatEntityAPI target, ApplyDamageResultAPI result) {
        List<Registration> registrations = source instanceof ShipAPI dealer ? registrationsByDealer.get(dealer) : null;
        if (registrations == null) {
            return;
        }
        for (Registration registration : registrations) {
            registration.receiver().onDamageDealt(target, result);
        }
    }
}
