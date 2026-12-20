package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.client.KingdomSoundManager;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record KingdomAudioPayload(
        String musicMode,   // "NONE", "CITY", "INVASION"
        String oneShotCue   // "", "HORN", "VICTORY"
) implements CustomPacketPayload {

    public static final Type<KingdomAudioPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "kingdom_audio")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, KingdomAudioPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8, KingdomAudioPayload::musicMode,
                    ByteBufCodecs.STRING_UTF8, KingdomAudioPayload::oneShotCue,
                    KingdomAudioPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(KingdomAudioPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> KingdomSoundManager.applyServerAudioState(
                payload.musicMode(),
                payload.oneShotCue()
        ));
    }
}
