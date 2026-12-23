package exiledsector.ui.refit.filter;

enum TraitChoice {

    ANY,
    WITH,
    WITHOUT;

    boolean shows(boolean withTrait) {
        return this == ANY || (this == WITH) == withTrait;
    }

    TraitChoice afterClicking(boolean withTraitSide) {
        if (!shows(withTraitSide)) {
            return ANY;
        }
        return withTraitSide ? WITHOUT : WITH;
    }
}
