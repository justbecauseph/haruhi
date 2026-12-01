package town.lampas.haruhi.dialogue.api;

import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;

/**
 * One choice a {@link ChoiceProvider} produced. Its {@code text}, {@code unavailableReason} and {@code detail} are sent
 * as given: unlike bundle text, they are not resolved for the player, because a provider may build them from
 * player-made text such as an item's custom name. Resolve them in the provider, at a permission of your choosing, if
 * they need it.
 *
 * @param enabled false shows the choice grayed out with {@code unavailableReason}
 * @param onChoose runs when the player picks it, after the server re-runs the provider and finds the same choice
 *     still enabled at the same position
 * @param next the node to move to afterwards; empty ends the conversation unless {@code onChoose} moved or ended it
 * @param detail more about the choice, shown when the player hovers it, enabled or not; under the reason on a
 *     grayed-out choice. It is not part of the text a pick is matched by.
 */
public record ProvidedChoice(
        Component text,
        boolean enabled,
        Optional<Component> unavailableReason,
        DialogueAction onChoose,
        Optional<String> next,
        Optional<Component> detail) {

    /** Null fails here, in the provider that made the choice, not later when the node is sent. */
    public ProvidedChoice {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(unavailableReason, "unavailableReason");
        Objects.requireNonNull(onChoose, "onChoose");
        Objects.requireNonNull(next, "next");
        Objects.requireNonNull(detail, "detail");
    }

    /** A choice with no detail. */
    public ProvidedChoice(
            Component text,
            boolean enabled,
            Optional<Component> unavailableReason,
            DialogueAction onChoose,
            Optional<String> next) {
        this(text, enabled, unavailableReason, onChoose, next, Optional.empty());
    }
}
