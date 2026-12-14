package exiledsector.skills.npc.flux;

import com.fs.starfarer.api.loading.WeaponSpecAPI;
import org.junit.jupiter.api.Test;

import java.lang.ref.WeakReference;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NpcFluxFitTest {

    private static final Set<Class<?>> PLAIN_DATA = Set.of(boolean.class, int.class, float.class, String.class, Float.class, Integer.class,
            WeaponSpecAPI.class);
    private static final Set<Class<?>> CONTAINERS = Set.of(List.class, Map.class, Set.class);

    @Test
    void aPendingFitHoldsOnlyPlainDataSoItCannotKeepAFleetAlive() {
        List<String> strongCampaignReferences = new ArrayList<>();

        collectStrongReferences(NpcFluxFit.class, NpcFluxFit.class.getSimpleName(), strongCampaignReferences);

        assertEquals(List.of(), strongCampaignReferences);
    }

    private static void collectStrongReferences(Type type, String path, List<String> strongReferences) {
        if (type instanceof ParameterizedType parameterized) {
            Class<?> raw = (Class<?>) parameterized.getRawType();
            if (raw == WeakReference.class) {
                return;
            }
            if (!CONTAINERS.contains(raw)) {
                strongReferences.add(path + ": " + type.getTypeName());
                return;
            }
            for (Type argument : parameterized.getActualTypeArguments()) {
                collectStrongReferences(argument, path + "<>", strongReferences);
            }
            return;
        }
        Class<?> plain = (Class<?>) type;
        if (plain.isRecord()) {
            for (RecordComponent component : plain.getRecordComponents()) {
                collectStrongReferences(component.getGenericType(), path + "." + component.getName(), strongReferences);
            }
        } else if (!plain.isEnum() && !PLAIN_DATA.contains(plain)) {
            strongReferences.add(path + ": " + plain.getName());
        }
    }
}
