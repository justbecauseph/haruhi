package town.lampas.haruhi.dialogue.api;

import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * Supplies dynamic body text for a dialogue node each time the node is presented. Returning {@link Optional#empty()}
 * falls back to the node's static {@code text}.
 *
 * <p>The returned component is sent as given: unlike bundle text, it is never resolved for the player as a selector,
 * score or NBT component, because a provider may build it from player-authored text. Resolve any dynamic components
 * inside the provider at a permission of your choosing if they need it.
 */
@FunctionalInterface
public interface TextProvider {
    Optional<Component> resolve(DialogueContext context);
}
