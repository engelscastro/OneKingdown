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
        int[] bannerOrdinals,
        int[] deityOrdinals,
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
                        buf.writeInt(p.bannerOrdinals.length);
                        for (int b : p.bannerOrdinals) buf.writeInt(b);
                        buf.writeInt(p.deityOrdinals.length);
                        for (int d : p.deityOrdinals) buf.writeInt(d);
                        buf.writeInt(p.npcSlots.length);
                        for (boolean n : p.npcSlots) buf.writeBoolean(n);
                        buf.writeBoolean(p.mapOpen);
                        buf.writeInt(p.kingdomSpacing);
                    },
                    buf -> {
                        int maxPlayers = buf.readInt();
                        int bLen = buf.readInt();
                        int[] banners = new int[bLen];
                        for (int i = 0; i < bLen; i++) banners[i] = buf.readInt();
                        int dLen = buf.readInt();
                        int[] deities = new int[dLen];
                        for (int i = 0; i < dLen; i++) deities[i] = buf.readInt();
                        int nLen = buf.readInt();
                        boolean[] npcs = new boolean[nLen];
                        for (int i = 0; i < nLen; i++) npcs[i] = buf.readBoolean();
                        boolean mapOpen = buf.readBoolean();
                        int spacing = buf.readInt();
                        return new ConfirmRoomSetupPayload(maxPlayers, banners, deities, npcs, mapOpen, spacing);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(ConfirmRoomSetupPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            KingdomManager.applyRoomSetup(
                    player,
                    payload.maxPlayers(),
                    payload.bannerOrdinals(),
                    payload.deityOrdinals(),
                    payload.npcSlots(),
                    payload.mapOpen(),
                    payload.kingdomSpacing()
            );
        });
    }
}
