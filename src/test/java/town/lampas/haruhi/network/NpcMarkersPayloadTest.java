package town.lampas.haruhi.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NpcMarkersPayloadTest {
    private static RegistryAccess registries;

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
    }

    @Test
    void roundTripsPortraitHumanoidCustomIconAndItemMarkers() {
        NpcMarkersPayload original = NpcMarkersPayload.ofEntries(List.of(
                new NpcMarkersPayload.Entry(
                        UUID.fromString("00000000-0000-0000-0000-000000000011"),
                        Identifier.fromNamespaceAndPath("haruhi", "town/clerk"),
                        Identifier.withDefaultNamespace("overworld"),
                        128.5,
                        71.0,
                        -44.25,
                        Component.literal("Guild Clerk").withStyle(ChatFormatting.GOLD),
                        Optional.of(Identifier.fromNamespaceAndPath("haruhi", "textures/portrait/clerk.png")),
                        Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/alex.png"),
                        true,
                        0xFFD27F,
                        Optional.of(Identifier.fromNamespaceAndPath("haruhi", "textures/gui/map_icon/guild.png")),
                        Optional.empty()),
                new NpcMarkersPayload.Entry(
                        UUID.fromString("00000000-0000-0000-0000-000000000012"),
                        Identifier.fromNamespaceAndPath("haruhi", "nether/guide"),
                        Identifier.withDefaultNamespace("the_nether"),
                        -15.0,
                        40.0,
                        92.0,
                        Component.literal("Guide"),
                        Optional.empty(),
                        Identifier.fromNamespaceAndPath("haruhi", "textures/entity/guide.png"),
                        false,
                        0x55D6BE,
                        Optional.empty(),
                        Optional.of(Identifier.withDefaultNamespace("emerald")))));

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        NpcMarkersPayload.STREAM_CODEC.encode(buf, original);
        NpcMarkersPayload decoded = NpcMarkersPayload.STREAM_CODEC.decode(buf);

        assertEquals(original, decoded);
        assertEquals(original.markers(), decoded.markers());
        assertEquals(0, buf.readableBytes());
    }

    @Test
    void deduplicatesSharedProfileAndDimensionTablesCompactly() {
        Identifier profileId = Identifier.fromNamespaceAndPath("lampas", "guild/receptionist");
        Identifier dimension = Identifier.withDefaultNamespace("overworld");
        List<NpcMarkersPayload.Entry> entries = java.util.stream.IntStream.range(0, 20)
                .mapToObj(i -> new NpcMarkersPayload.Entry(
                        new UUID(0L, i + 1L),
                        profileId,
                        dimension,
                        i * 100.0,
                        64.0,
                        -i * 50.0,
                        Component.literal("Guild Receptionist"),
                        Optional.of(Identifier.fromNamespaceAndPath("lampas", "textures/portrait/receptionist.png")),
                        Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/alex.png"),
                        true,
                        0xFFD27F,
                        Optional.empty(),
                        Optional.empty()))
                .toList();

        NpcMarkersPayload payload = NpcMarkersPayload.ofEntries(entries);
        assertEquals(1, payload.profiles().size());
        assertEquals(1, payload.dimensions().size());
        assertEquals(20, payload.placements().size());
        assertEquals(entries, payload.markers());

        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        NpcMarkersPayload.STREAM_CODEC.encode(buf, payload);
        int encodedBytes = buf.readableBytes();
        // Each placement is 16-byte UUID + 2 small varints + 3 doubles (42 bytes) plus 1 small profile/dim header.
        assertTrue(encodedBytes < 1100, "Expected compact wire payload, got " + encodedBytes + " bytes");
        assertEquals(payload, NpcMarkersPayload.STREAM_CODEC.decode(buf));
    }

    @Test
    void rejectsOutOfBoundsIndicesOnConstructionAndDecode() {
        NpcMarkersPayload.ProfileVisual profile = new NpcMarkersPayload.ProfileVisual(
                Identifier.fromNamespaceAndPath("haruhi", "town/clerk"),
                Component.literal("Clerk"),
                Optional.empty(),
                Identifier.fromNamespaceAndPath("minecraft", "textures/entity/player/wide/alex.png"),
                true,
                0xFFD27F,
                Optional.empty(),
                Optional.empty());
        Identifier dimension = Identifier.withDefaultNamespace("overworld");
        UUID id = UUID.fromString("00000000-0000-0000-0000-000000000099");

        assertThrows(
                IllegalArgumentException.class,
                () -> new NpcMarkersPayload(
                        List.of(profile), List.of(dimension), List.of(new NpcMarkersPayload.Placement(id, 1, 0, 0, 64, 0))));
        assertThrows(
                IllegalArgumentException.class,
                () -> new NpcMarkersPayload(
                        List.of(profile), List.of(dimension), List.of(new NpcMarkersPayload.Placement(id, 0, 1, 0, 64, 0))));

        RegistryFriendlyByteBuf malformed = new RegistryFriendlyByteBuf(Unpooled.buffer(), registries);
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, 1);
        Identifier.STREAM_CODEC.encode(malformed, profile.profileId());
        net.minecraft.network.chat.ComponentSerialization.STREAM_CODEC.encode(malformed, profile.label());
        net.minecraft.network.codec.ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(malformed, profile.portrait());
        Identifier.STREAM_CODEC.encode(malformed, profile.texture());
        net.minecraft.network.codec.ByteBufCodecs.BOOL.encode(malformed, profile.humanoid());
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, profile.color());
        net.minecraft.network.codec.ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(malformed, profile.icon());
        net.minecraft.network.codec.ByteBufCodecs.optional(Identifier.STREAM_CODEC).encode(malformed, profile.item());
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, 1);
        Identifier.STREAM_CODEC.encode(malformed, dimension);
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, 1);
        net.minecraft.core.UUIDUtil.STREAM_CODEC.encode(malformed, id);
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, 5);
        net.minecraft.network.codec.ByteBufCodecs.VAR_INT.encode(malformed, 0);
        net.minecraft.network.codec.ByteBufCodecs.DOUBLE.encode(malformed, 0.0);
        net.minecraft.network.codec.ByteBufCodecs.DOUBLE.encode(malformed, 64.0);
        net.minecraft.network.codec.ByteBufCodecs.DOUBLE.encode(malformed, 0.0);

        assertThrows(IllegalArgumentException.class, () -> NpcMarkersPayload.STREAM_CODEC.decode(malformed));
    }
}
