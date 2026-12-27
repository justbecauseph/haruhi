package town.lampas.haruhi.content.model;

import com.google.gson.JsonObject;
import net.minecraft.resources.Identifier;

/** A dynamic text provider as written in the bundle. {@code args} must not be mutated. */
public record TextProviderSpec(Identifier type, JsonObject args) {}
