package town.lampas.haruhi.content.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.Test;

class NpcNameplateTest {

    @Test
    void visibilityParsesExactLowercaseNames() {
        assertEquals(Optional.of(NpcNameplate.Visibility.DEFAULT), NpcNameplate.Visibility.parse("default"));
        assertEquals(Optional.of(NpcNameplate.Visibility.ALWAYS), NpcNameplate.Visibility.parse("always"));
        assertEquals(Optional.of(NpcNameplate.Visibility.HOVER), NpcNameplate.Visibility.parse("hover"));
        assertEquals(Optional.of(NpcNameplate.Visibility.HIDDEN), NpcNameplate.Visibility.parse("hidden"));
        assertTrue(NpcNameplate.Visibility.parse("ALWAYS").isEmpty());
        assertTrue(NpcNameplate.Visibility.parse("nearby").isEmpty());
    }

    @Test
    void rejectsOutOfRangeColors() {
        assertThrows(
                IllegalArgumentException.class,
                () -> new NpcNameplate(
                        NpcNameplate.Visibility.DEFAULT, Optional.empty(), true, OptionalInt.of(-1)));
        assertThrows(
                IllegalArgumentException.class,
                () -> new NpcNameplate(
                        NpcNameplate.Visibility.DEFAULT, Optional.empty(), true, OptionalInt.of(0x1_000000)));
    }

    @Test
    void profileFallsBackToDefaultNameplateWhenAbsent() {
        NpcProfile base = new NpcProfile(
                Identifier.fromNamespaceAndPath("haruhi", "greeter"),
                Component.literal("Greeter"),
                Optional.empty(),
                Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/steve.png"),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                1.0F);
        assertEquals(NpcNameplate.DEFAULT, base.effectiveNameplate());

        NpcNameplate custom = new NpcNameplate(
                NpcNameplate.Visibility.ALWAYS,
                Optional.of(Component.literal("Merchant")),
                true,
                OptionalInt.of(0x55FF55));
        NpcProfile withPlate = new NpcProfile(
                base.id(),
                base.name(),
                base.model(),
                base.texture(),
                base.animations(),
                base.portrait(),
                base.dialogue(),
                base.scale(),
                Optional.empty(),
                Optional.of(custom));
        assertEquals(custom, withPlate.effectiveNameplate());
    }
}
