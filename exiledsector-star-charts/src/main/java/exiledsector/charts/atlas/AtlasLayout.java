package exiledsector.charts.atlas;

import exiledsector.charts.layout.ChartShape;

public record AtlasLayout(float weight, ChartShape shape) {

    public AtlasLayout {
        weight = Math.max(0f, weight);
        shape = shape == null ? ChartShape.ANY : shape;
    }
}
