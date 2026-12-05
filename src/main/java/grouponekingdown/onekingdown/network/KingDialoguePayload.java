package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.client.gui.KingDialogueOverlay;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record KingDialoguePayload(
        int poseOrdinal,
        String title,
        String message,
        int durationTicks
) implements CustomPacketPayload {

    public static final Type<KingDialoguePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "king_dialogue"));

    public static final StreamCodec<FriendlyByteBuf, KingDialoguePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeVarInt(p.poseOrdinal);
                        buf.writeUtf(p.title);
                        buf.writeUtf(p.message);
                        buf.writeVarInt(p.durationTicks);
                    },
                    buf -> new KingDialoguePayload(
                            buf.readVarInt(),
                            buf.readUtf(),
                            buf.readUtf(),
                            buf.readVarInt()
                    )
            );

    public KingDialogueDialogueHelper createHelper() {
        return new KingDialogueDialogueHelper(KingDialoguePose.byOrdinal(poseOrdinal), title, message, durationTicks);
    }

    public record KingDialogueDialogueHelper(KingDialoguePose pose, String title, String message, int durationTicks) {}

    public static KingDialoguePayload of(KingDialoguePose pose, String title, String message, int durationTicks) {
        return new KingDialoguePayload(pose.ordinal(), title, message, durationTicks);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(KingDialoguePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> KingDialogueOverlay.show(
                KingDialoguePose.byOrdinal(payload.poseOrdinal()),
                payload.title(),
                payload.message(),
                payload.durationTicks()
        ));
    }
}