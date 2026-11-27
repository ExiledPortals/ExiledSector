package exiledsector.ui.stardust;

import exiledsector.ui.node.NodeBeams;

import java.awt.Color;
import java.util.List;

final class StardustPalette {

    static final List<Color> HALO_TINTS = List.of(
            new Color(153, 0, 255),
            new Color(255, 40, 70),
            new Color(215, 25, 175),
            new Color(110, 30, 230));
    static final List<Color> CORE_TINTS = HALO_TINTS.stream().map(NodeBeams::whitened).toList();

    private StardustPalette() {
    }

    static int size() {
        return HALO_TINTS.size();
    }

    static Color halo(int tintIndex) {
        return HALO_TINTS.get(Math.floorMod(tintIndex, HALO_TINTS.size()));
    }

    static Color core(int tintIndex) {
        return CORE_TINTS.get(Math.floorMod(tintIndex, CORE_TINTS.size()));
    }
}
