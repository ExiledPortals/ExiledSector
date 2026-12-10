package exiledsector.ui.chart;

import com.fs.starfarer.api.campaign.rules.MemoryAPI;
import com.fs.starfarer.api.impl.campaign.rulecmd.BaseCommandPlugin;
import com.fs.starfarer.api.util.Misc;

import java.util.List;
import java.util.Map;

public abstract class OrderedOptionCommand extends BaseCommandPlugin {

    private final int optionOrder;

    protected OrderedOptionCommand(int optionOrder) {
        this.optionOrder = optionOrder;
    }

    @Override
    public boolean doesCommandAddOptions() {
        return true;
    }

    @Override
    public int getOptionOrder(List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        return optionOrder;
    }

    static boolean firstParamIs(String word, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        return params != null && !params.isEmpty() && word.equals(params.get(0).getString(memoryMap));
    }
}
