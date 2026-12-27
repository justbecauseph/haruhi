package town.lampas.haruhi.dialogue.runtime;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import town.lampas.haruhi.content.model.DialogueNode;

/**
 * A node the server has shown: its source, any dynamic text produced by its {@code text_provider}, and the entries
 * presented on it. An empty entry list means a single continue control.
 *
 * @param providedText dynamic body text from the node's text provider, sent as given without selector/score resolution;
 *     empty falls back to the node's static {@code text}
 */
public record PresentedNode(
        Identifier graphId, DialogueNode node, Optional<Component> providedText, List<VisibleChoice> choices) {
    public PresentedNode {
        Objects.requireNonNull(providedText, "providedText");
        choices = List.copyOf(choices);
    }

    public PresentedNode(Identifier graphId, DialogueNode node, List<VisibleChoice> choices) {
        this(graphId, node, Optional.empty(), choices);
    }
}
