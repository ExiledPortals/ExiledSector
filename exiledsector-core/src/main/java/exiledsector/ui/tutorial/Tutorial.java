package exiledsector.ui.tutorial;

import java.util.List;

public record Tutorial(String id, int version, List<TutorialStep> steps) {
}
