package town.lampas.haruhi.dialogue.presenter;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.dialog.ActionButton;
import net.minecraft.server.dialog.action.Action;
import net.minecraft.server.dialog.action.StaticAction;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import town.lampas.haruhi.content.model.ContentBundle;
import town.lampas.haruhi.content.model.DialogueNode;
import town.lampas.haruhi.dialogue.runtime.DialogueSession;
import town.lampas.haruhi.dialogue.runtime.PresentedNode;
import town.lampas.haruhi.dialogue.runtime.VisibleChoice;

class VanillaDialogsTest {

    /** Building a dialog needs the registries, so this class does not rely on another test having booted them. */
    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    private static VisibleChoice choice(int index, boolean enabled) {
        return new VisibleChoice(index, -1, Component.literal("Choice " + index), enabled,
                enabled ? Optional.empty() : Optional.of(Component.literal("Not yet")), List.of(), Optional.empty());
    }

    private static VisibleChoice provided(boolean enabled, String reason, String detail) {
        return new VisibleChoice(0, 0, Component.literal("Entry"), enabled,
                Optional.ofNullable(reason).map(Component::literal), List.of(), Optional.empty(),
                Optional.ofNullable(detail).map(Component::literal));
    }

    private static Optional<String> tooltipOf(VisibleChoice choice) {
        return VanillaDialogs.tooltip(choice, TextResolver.AS_WRITTEN).map(Component::getString);
    }

    @Test
    void theTooltipIsTheReasonWhenGrayedOutThenTheDetail() {
        assertEquals(Optional.of("Bring paper."), tooltipOf(provided(true, null, "Bring paper.")),
                "an enabled entry shows its detail");
        assertEquals(Optional.of("Full.\n\nBring paper."),tooltipOf(provided(false, "Full.", "Bring paper.")),
                "a grayed-out entry shows the reason, a blank line, then the detail");
        assertEquals(Optional.of("Full."), tooltipOf(provided(false, "Full.", null)), "a reason alone");
        assertEquals(Optional.empty(), tooltipOf(provided(true, "unused", null)),
                "an enabled entry with no detail has no tooltip, even with a reason");
    }

    private static ClickEvent.Custom clickOf(ActionButton button) {
        Action action = button.action().orElseThrow(
                () -> new AssertionError("a button with no action leaves the vanilla client waiting for a response"));
        return (ClickEvent.Custom) ((StaticAction) action).value();
    }

    @Test
    void everyChoiceButtonSendsTheChoiceClickWithItsSessionNodeAndIndex() {
        DialogueSession session = new DialogueSession(7, null, null, ContentBundle.EMPTY, null, null, 1, null);

        for (VisibleChoice choice : List.of(choice(0, true), choice(1, false))) {
            ClickEvent.Custom click = clickOf(VanillaDialogs.choiceButton(session, "menu", choice.choiceIndex(), choice,
                    TextResolver.AS_WRITTEN));

            assertEquals(VanillaDialogs.CHOICE_CLICK, click.id());
            CompoundTag payload = (CompoundTag) click.payload().orElseThrow();
            assertEquals(7, payload.getIntOr("session", -1), "the session id the server is showing");
            assertEquals("menu", payload.getStringOr("node", ""), "the node the client was sent");
            assertEquals(choice.choiceIndex(), payload.getIntOr("choice", -1), "the index in the shown entries");
        }
    }

    @Test
    void textResolverSendsProvidedNodeTextAsGivenAndResolvesStaticFallback() {
        TextResolver marking = TextResolver.of(text -> Component.literal("resolved " + text.getString()));
        DialogueNode node = new DialogueNode("hello", Optional.empty(), Optional.of(Component.literal("Fallback.")),
                Optional.empty(), Optional.empty(), List.of(), List.of(), Optional.empty(), List.of());
        Identifier graph = Identifier.fromNamespaceAndPath("haruhi", "test/graph");

        PresentedNode withDynamic = new PresentedNode(
                graph, node, Optional.of(Component.literal("Player said @a")), List.of());
        PresentedNode withFallback = new PresentedNode(graph, node, Optional.empty(), List.of());

        assertEquals("Player said @a", marking.nodeText(withDynamic).getString());
        assertEquals("resolved Fallback.", marking.nodeText(withFallback).getString());
    }
}
