package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.DeityPowerManager;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record TroopCommandPayload(String order, int groupSize, String targetType) implements CustomPacketPayload {

    public static final Type<TroopCommandPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "troop_command"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TroopCommandPayload> STREAM_CODEC =
            CustomPacketPayload.codec(
                    (p, buf) -> {
                        buf.writeUtf(p.order);
                        buf.writeInt(p.groupSize);
                        buf.writeUtf(p.targetType);
                    },
                    buf -> new TroopCommandPayload(buf.readUtf(), buf.readInt(), buf.readUtf())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(TroopCommandPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                ServerLevel overworld = player.level().getServer().overworld();
                if ("DEITY_POWER".equals(payload.order())) {
                    DeityPowerManager.activateEra4Power(overworld, player);
                    return;
                }
                if ("CALL_HERO".equals(payload.order())) {
                    KingdomManager manager = KingdomManager.get();
                    if (manager != null) {
                        KingdomData.Kingdom k = manager.getOrCreateKingdom(overworld, player);
                        DeityPowerManager.sendHeroStatus(overworld, player, k, true);
                    }
                    return;
                }
                KingdomNpcManager.executeTroopCommand(
                        overworld,
                        player,
                        payload.order(),
                        payload.groupSize(),
                        payload.targetType()
                );
            }
        });
    }
}
