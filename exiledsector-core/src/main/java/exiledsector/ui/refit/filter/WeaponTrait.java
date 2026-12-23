package exiledsector.ui.refit.filter;

enum WeaponTrait {

    BEAM,
    POINT_DEFENSE,
    AMMO;

    String messageKey(boolean withTrait) {
        return "pickerFilters.trait." + name() + (withTrait ? ".with" : ".without");
    }

    String tooltipKey(boolean withTrait) {
        return messageKey(withTrait) + "Tooltip";
    }
}
