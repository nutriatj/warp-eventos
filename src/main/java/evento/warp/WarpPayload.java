package evento.warp;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record WarpPayload(int mode) implements CustomPayload {
    public static final Id<WarpPayload> ID = new Id<>(Identifier.of("warpfx", "start"));
    public static final PacketCodec<RegistryByteBuf, WarpPayload> CODEC = PacketCodec.tuple(
        net.minecraft.network.codec.PacketCodecs.VAR_INT, WarpPayload::mode, WarpPayload::new);
    @Override public Id<WarpPayload> getId() { return ID; }
}
