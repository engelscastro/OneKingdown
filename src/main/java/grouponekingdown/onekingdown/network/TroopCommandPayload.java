package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TroopCommandPayload(String order, int groupSize) implements CustomPacketPayload {

    public static final Type<TroopCommandPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "troop_command"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TroopCommandPayload> STREAM_CODEC =
            CustomPacketPayload.codec(
                    (p, buf) -> {
                        buf.writeUtf(p.order);
                        buf.writeInt(p.groupSize);
                    },
                    buf -> new TroopCommandPayload(buf.readUtf(), buf.readInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(TroopCommandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                KingdomNpcManager.executeTroopCommand(
                        player.level().getServer().overworld(),
                        player,
                        payload.order(),
                        payload.groupSize()
                );
            }
        });
    }
}