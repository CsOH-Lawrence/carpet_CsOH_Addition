package csoh.addition;

import carpet.api.settings.CarpetRule;
import carpet.api.settings.Rule;
import carpet.api.settings.RuleCategory;
import carpet.api.settings.Validator;
import net.minecraft.commands.CommandSourceStack;

import java.util.Map;

/**
 * Carpet rules exposed by Carpet CsOH Addition.
 */
public final class CsOHSettings {
    public static final String CATEGORY = "csoh";

    @Rule(
            categories = {RuleCategory.COMMAND, RuleCategory.CREATIVE, CATEGORY},
            options = {"50", "100", "200", "500"},
            strict = false,
            validators = MaxBatchSizeValidator.class
    )
    public static int csohMaxBatchSize = 100;

    private CsOHSettings() { }

    public static final class MaxBatchSizeValidator extends Validator<Integer> {
        @Override
        public Integer validate(CommandSourceStack source, CarpetRule<Integer> rule, Integer newValue, String string) {
            if (newValue == null || newValue < 1 || newValue > 500) {
                return null;
            }
            return newValue;
        }

        @Override
        public String description() {
            return "Must be an integer between 1 and 500";
        }
    }

    static Map<String, String> translations(String lang) {
        if ("zh_cn".equalsIgnoreCase(lang)) {
            return Map.of(
                    "carpet.category." + CATEGORY, "CsOH扩展",
                    "carpet.rule.csohMaxBatchSize.name", "单次批量假人上限",
                    "carpet.rule.csohMaxBatchSize.desc", "控制 /player 区间、/playerbatch 和 /playerline 单次最多可操作的假人数量（1~500）"
            );
        }
        return Map.of(
                "carpet.category." + CATEGORY, "csoh",
                "carpet.rule.csohMaxBatchSize.name", "CsOH Max Batch Size",
                "carpet.rule.csohMaxBatchSize.desc", "Maximum number of fake players per /player range, /playerbatch, or /playerline invocation (1..500)"
        );
    }
}
