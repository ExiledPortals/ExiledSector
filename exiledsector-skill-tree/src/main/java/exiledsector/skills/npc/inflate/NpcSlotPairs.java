package exiledsector.skills.npc.inflate;

import com.fs.starfarer.api.combat.ShipHullSpecAPI;
import com.fs.starfarer.api.combat.WeaponAPI.WeaponType;
import com.fs.starfarer.api.loading.WeaponSlotAPI;
import org.lwjgl.util.vector.Vector2f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public record NpcSlotPairs(List<Pair> pairs) {

    public static final NpcSlotPairs NONE = new NpcSlotPairs(List.of());
    static final float POSITION_TOLERANCE = 2f;
    static final float ANGLE_TOLERANCE = 2f;
    private static final float FULL_TURN = 360f;
    private static final float HALF_TURN = 180f;

    public record Pair(String firstSlotId, String secondSlotId) {
    }

    public NpcSlotPairs {
        pairs = List.copyOf(pairs);
    }

    public static NpcSlotPairs of(ShipHullSpecAPI hullSpec) {
        if (hullSpec == null || hullSpec.getAllWeaponSlotsCopy() == null) {
            return NONE;
        }
        List<WeaponSlotAPI> slots = new ArrayList<>();
        for (WeaponSlotAPI slot : hullSpec.getAllWeaponSlotsCopy()) {
            if (isFittable(slot)) {
                slots.add(slot);
            }
        }
        slots.sort(Comparator.comparing(WeaponSlotAPI::getId));
        List<Pair> pairs = new ArrayList<>();
        Set<String> pairedSlotIds = new HashSet<>();
        for (WeaponSlotAPI slot : slots) {
            if (pairedSlotIds.contains(slot.getId())) {
                continue;
            }
            WeaponSlotAPI partner = closestMirror(slot, slots, pairedSlotIds);
            if (partner != null) {
                pairs.add(new Pair(slot.getId(), partner.getId()));
                pairedSlotIds.add(slot.getId());
                pairedSlotIds.add(partner.getId());
            }
        }
        return new NpcSlotPairs(pairs);
    }

    public String partnerOf(String slotId) {
        for (Pair pair : pairs) {
            if (pair.firstSlotId().equals(slotId)) {
                return pair.secondSlotId();
            }
            if (pair.secondSlotId().equals(slotId)) {
                return pair.firstSlotId();
            }
        }
        return null;
    }

    public static boolean isFittable(WeaponSlotAPI slot) {
        return slot != null && slot.getId() != null && slot.getLocation() != null && !slot.isBuiltIn() && !slot.isDecorative()
                && !slot.isSystemSlot() && !slot.isStationModule() && slot.getWeaponType() != WeaponType.LAUNCH_BAY;
    }

    private static WeaponSlotAPI closestMirror(WeaponSlotAPI slot, List<WeaponSlotAPI> slots, Set<String> pairedSlotIds) {
        WeaponSlotAPI closest = null;
        float closestMismatch = Float.MAX_VALUE;
        for (WeaponSlotAPI candidate : slots) {
            if (candidate == slot || pairedSlotIds.contains(candidate.getId()) || !sameMount(slot, candidate)) {
                continue;
            }
            float mismatch = mirrorMismatch(slot, candidate);
            if (mismatch < closestMismatch) {
                closest = candidate;
                closestMismatch = mismatch;
            }
        }
        return closest;
    }

    private static boolean sameMount(WeaponSlotAPI slot, WeaponSlotAPI candidate) {
        return slot.getSlotSize() == candidate.getSlotSize() && slot.getWeaponType() == candidate.getWeaponType()
                && slot.isHardpoint() == candidate.isHardpoint() && slot.isTurret() == candidate.isTurret() && slot.isHidden() == candidate.isHidden();
    }

    private static float mirrorMismatch(WeaponSlotAPI slot, WeaponSlotAPI candidate) {
        Vector2f location = slot.getLocation();
        Vector2f candidateLocation = candidate.getLocation();
        if (Math.abs(location.y) <= POSITION_TOLERANCE) {
            return Float.MAX_VALUE;
        }
        float lengthwise = Math.abs(location.x - candidateLocation.x);
        float sideways = Math.abs(location.y + candidateLocation.y);
        float turn = angleBetween(slot.getAngle(), -candidate.getAngle());
        if (lengthwise > POSITION_TOLERANCE || sideways > POSITION_TOLERANCE || turn > ANGLE_TOLERANCE) {
            return Float.MAX_VALUE;
        }
        return lengthwise + sideways + turn;
    }

    private static float angleBetween(float firstAngle, float secondAngle) {
        float difference = Math.abs(firstAngle - secondAngle) % FULL_TURN;
        return difference > HALF_TURN ? FULL_TURN - difference : difference;
    }
}
