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

    /*
     * @sps ordered-option-command.first-param-is
     * @what Compare the first resolved rule parameter to an exact command word.
     * @params word - Case-sensitive command word to match.
     * @params params - Rule tokens in order, which may be null or empty.
     * @params memoryMap - Rule memory passed to the first token for string resolution.
     * @pre For a nonempty list, the word and first token must be non-null.
     * @sideEffects Reads rule memory as required by the token.
     * @returns True only when the first token resolves to the word. Missing parameters return false.
     */
    static boolean firstParamIs(String word, List<Misc.Token> params, Map<String, MemoryAPI> memoryMap) {
        return params != null && !params.isEmpty() && word.equals(params.get(0).getString(memoryMap));
    }
}
