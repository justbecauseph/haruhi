package town.lampas.haruhi.client;

import net.minecraft.client.KeyMapping;
import town.lampas.haruhi.Haruhi;

/** Shared client keybinding category so Haruhi client modules never register the same category twice. */
public final class HaruhiClientKeys {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(Haruhi.id("haruhi"));

    private HaruhiClientKeys() {}
}
