package exiledsector.harness;

import com.fs.starfarer.api.combat.ArmorGridAPI;
import com.fs.starfarer.api.combat.BeamAPI;
import com.fs.starfarer.api.combat.CombatEntityAPI;
import com.fs.starfarer.api.combat.DamageAPI;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.WeaponAPI;
import com.fs.starfarer.api.combat.listeners.DamageDealtModifier;
import exiledsector.skills.skilleffect.weapon.HelixBeams;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.lwjgl.util.vector.Vector2f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

final class HelixStrandTally implements DamageDealtModifier {

    static final int STRANDS = 2;

    private static final class StrandHits {
        private int hits;
        private float damage;
        private float shieldDamage;
        private final Set<String> armorCells = new HashSet<>();
    }

    private record StrandKey(String weaponId, int strand) {
    }

    private final ShipAPI firingShip;
    private final Map<StrandKey, StrandHits> hitsByStrand = new HashMap<>();
    private float splitDroneDamage;

    HelixStrandTally(ShipAPI firingShip) {
        this.firingShip = firingShip;
    }

    @Override
    public String modifyDamageDealt(Object param, CombatEntityAPI target, DamageAPI damage, Vector2f point, boolean shieldHit) {
        if (!(param instanceof BeamAPI beam) || beam.getWeapon() == null) {
            return null;
        }
        WeaponAPI weapon = beam.getWeapon();
        float dealt = damage.getDamage() * (damage.isDps() ? damage.getDpsDuration() : 1f);
        ShipAPI weaponShip = weapon.getShip();
        if (weaponShip != firingShip) {
            if (weaponShip != null && weaponShip.getHullSpec() != null
                    && RecordHelixBeamsStep.SPLIT_BEAM_DRONE_HULL_ID.equals(weaponShip.getHullSpec().getHullId())) {
                splitDroneDamage += dealt;
            }
            return null;
        }
        StrandHits strandHits = hitsByStrand.computeIfAbsent(new StrandKey(label(weapon), HelixBeams.strandOf(beam).index()), key -> new StrandHits());
        strandHits.hits++;
        strandHits.damage += dealt;
        if (shieldHit) {
            strandHits.shieldDamage += dealt;
        } else if (target instanceof ShipAPI targetShip && point != null) {
            ArmorGridAPI armorGrid = targetShip.getArmorGrid();
            int[] cell = armorGrid == null ? null : armorGrid.getCellAtLocation(point);
            if (cell != null) {
                strandHits.armorCells.add(targetShip.getId() + ":" + cell[0] + "," + cell[1]);
            }
        }
        return null;
    }

    static String label(WeaponAPI weapon) {
        return weapon.getSlot() == null ? weapon.getId() : weapon.getSlot().getId() + " " + weapon.getId();
    }

    float damage(String weaponId, int strand) {
        StrandHits strandHits = hitsByStrand.get(new StrandKey(weaponId, strand));
        return strandHits == null ? 0f : strandHits.damage;
    }

    int armorCells(String weaponId, int strand) {
        StrandHits strandHits = hitsByStrand.get(new StrandKey(weaponId, strand));
        return strandHits == null ? 0 : strandHits.armorCells.size();
    }

    float splitDroneDamage() {
        return splitDroneDamage;
    }

    JSONArray toJson(String weaponId) throws JSONException {
        JSONArray strands = new JSONArray();
        for (int strand = 0; strand < STRANDS; strand++) {
            StrandHits strandHits = hitsByStrand.get(new StrandKey(weaponId, strand));
            JSONObject strandJson = new JSONObject().put("strand", strand);
            if (strandHits != null) {
                strandJson.put("hits", strandHits.hits).put("damage", Math.round(strandHits.damage)).put("shieldDamage", Math.round(strandHits.shieldDamage))
                        .put("armorCells", strandHits.armorCells.size());
            }
            strands.put(strandJson);
        }
        return strands;
    }
}
