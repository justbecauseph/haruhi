package town.lampas.haruhi.dialogue.api;

import com.google.gson.JsonObject;
import com.mojang.serialization.DataResult;

/** Parses a text provider's JSON arguments at validation time. See {@link ConditionType}. */
@FunctionalInterface
public interface TextProviderType {
    DataResult<TextProvider> parse(JsonObject args, ParseContext context);
}
