package exiledsector.skills.skilleffect.fighter;

import com.fs.starfarer.api.combat.ShipAPI;
import exiledsector.persistence.CombatData;
import exiledsector.skills.skilleffect.ExpiringStacks;

final class AccretionStacks {

    static final float STACK_SECONDS = 20f;
    static final int MAX_STACKS = 20;
    private static final String CUSTOM_DATA_KEY = "exiledSector_accretionStacks";

    private final ExpiringStacks<Void> lostStrikecraft = new ExpiringStacks<>(MAX_STACKS, STACK_SECONDS);

    static AccretionStacks of(ShipAPI carrier) {
        return CombatData.getOrCreate(carrier, CUSTOM_DATA_KEY, AccretionStacks.class, AccretionStacks::new);
    }

    void add(float now) {
        lostStrikecraft.add(now);
    }

    int activeAt(float now) {
        lostStrikecraft.dropExpired(now);
        return lostStrikecraft.size();
    }
}
