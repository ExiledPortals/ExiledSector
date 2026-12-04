package exiledsector.skills;

import exiledsector.i18n.StyledText;

import java.util.ArrayList;
import java.util.List;

public record NodeDescription(List<DescriptionLine> effects, List<DescriptionLine> details) {

    public List<DescriptionLine> all() {
        List<DescriptionLine> all = new ArrayList<>(effects);
        all.addAll(details);
        return all;
    }

    public NodeDescription withEffect(StyledText line) {
        return line == null ? this : withEffects(List.of(plain(line)));
    }

    public NodeDescription withEffects(List<DescriptionLine> trailingLines) {
        if (trailingLines.isEmpty()) {
            return this;
        }
        List<DescriptionLine> combined = new ArrayList<>(effects.size() + trailingLines.size());
        combined.addAll(effects);
        combined.addAll(trailingLines);
        return new NodeDescription(combined, details);
    }

    public NodeDescription withLeadingEffect(StyledText line) {
        return line == null ? this : withLeadingEffects(List.of(line));
    }

    public NodeDescription withLeadingEffects(List<StyledText> leadingLines) {
        if (leadingLines.isEmpty()) {
            return this;
        }
        List<DescriptionLine> combined = new ArrayList<>(leadingLines.size() + effects.size());
        leadingLines.forEach(line -> combined.add(plain(line)));
        combined.addAll(effects);
        return new NodeDescription(combined, details);
    }

    public NodeDescription withDetail(StyledText line) {
        if (line == null) {
            return this;
        }
        List<DescriptionLine> combined = new ArrayList<>(details.size() + 1);
        combined.addAll(details);
        combined.add(plain(line));
        return new NodeDescription(effects, combined);
    }

    private static DescriptionLine plain(StyledText line) {
        return new DescriptionLine(line, false);
    }
}
