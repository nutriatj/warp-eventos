package evento.warp;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.command.argument.EntityArgumentType;
import net.minecraft.command.argument.Vec3ArgumentType;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayList;
import java.util.List;
import static net.minecraft.server.command.CommandManager.argument;
import static net.minecraft.server.command.CommandManager.literal;

public class WarpMod implements ModInitializer {
    private static final class Pending {
        final ServerPlayerEntity player; final Vec3d pos; int ticks = 70;
        Pending(ServerPlayerEntity player, Vec3d pos) { this.player = player; this.pos = pos; }
    }
    private final List<Pending> pending = new ArrayList<>();

    @Override public void onInitialize() {
        PayloadTypeRegistry.playS2C().register(WarpPayload.ID, WarpPayload.CODEC);
        CommandRegistrationCallback.EVENT.register((dispatcher, access, env) ->
            dispatcher.register(literal("eon").requires(s -> s.hasPermissionLevel(2))
                .then(literal("tp").then(argument("jugadores", EntityArgumentType.players())
                    .then(argument("destino", Vec3ArgumentType.vec3()).executes(ctx -> {
                        Vec3d pos = Vec3ArgumentType.getVec3(ctx, "destino");
                        var players = EntityArgumentType.getPlayers(ctx, "jugadores");
                        for (ServerPlayerEntity p : players) {
                            ServerPlayNetworking.send(p, new WarpPayload(0));
                            pending.add(new Pending(p, pos));
                        }
                        return players.size();
                    }))))
                .then(literal("negro").then(argument("jugadores", EntityArgumentType.players())
                    .executes(ctx -> negro(EntityArgumentType.getPlayers(ctx, "jugadores"), 1))
                    .then(literal("off")
                        .executes(ctx -> negro(EntityArgumentType.getPlayers(ctx, "jugadores"), 2)))))));
        ServerTickEvents.END_SERVER_TICK.register(server -> pending.removeIf(w -> {
            if (--w.ticks > 0) return false;
            if (!w.player.isDisconnected())
                w.player.teleport(w.player.getServerWorld(), w.pos.x, w.pos.y, w.pos.z, w.player.getYaw(), w.player.getPitch());
            return true;
        }));
    }

    private static int negro(java.util.Collection<ServerPlayerEntity> players, int mode) {
        for (ServerPlayerEntity p : players) ServerPlayNetworking.send(p, new WarpPayload(mode));
        return players.size();
    }
}
