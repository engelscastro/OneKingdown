package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record ConfirmRoomSetupPayload(
        int maxPlayers,
        int[] themeOrdinals,
        int[] bannerOrdinals,
        boolean[] npcSlots,
        boolean mapOpen,
        int kingdomSpacing
) implements CustomPacketPayload {

    public static final Type<ConfirmRoomSetupPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "confirm_room_setup"));

    public static final StreamCodec<FriendlyByteBuf, ConfirmRoomSetupPayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeInt(p.maxPlayers);
                        buf.writeVarIntArray(p.themeOrdinals);
                        buf.writeVarIntArray(p.bannerOrdinals);
                        buf.writeVarInt(p.npcSlots.length);
                        for (boolean b : p.npcSlots) {
                            buf.writeBoolean(b);
                        }
                        buf.writeBoolean(p.mapOpen);
                        buf.writeInt(p.kingdomSpacing);
                    },
                    buf -> {
                        int max = buf.readInt();
                        int[] themes = buf.readVarIntArray();
                        int[] banners = buf.readVarIntArray();
                        int npcLen = buf.readVarInt();
                        boolean[] npcs = new boolean[npcLen];
                        for (int i = 0; i < npcLen; i++) {
                            npcs[i] = buf.readBoolean();
                        }
                        boolean mapOpen = buf.readBoolean();
                        int spacing = buf.readInt();
                        return new ConfirmRoomSetupPayload(max, themes, banners, npcs, mapOpen, spacing);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(ConfirmRoomSetupPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) {
                KingdomManager.applyRoomSetup(
                        player,
                        payload.maxPlayers(),
                        payload.themeOrdinals(),
                        payload.bannerOrdinals(),
                        payload.npcSlots(),
                        payload.mapOpen(),
                        payload.kingdomSpacing()
                );
            }
        });
    }
}