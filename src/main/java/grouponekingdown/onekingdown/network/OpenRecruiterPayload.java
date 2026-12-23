package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.client.gui.RecruiterScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record OpenRecruiterPayload(
        String recruiterRole,
        int ores,
        int wood,
        int food,
        int structureLevel,
        boolean canUpgrade,
        String upgradeLabel,
        int upgradeWood,
        int upgradeStone,
        int upgradeGold
) implements CustomPacketPayload {

    public static final Type<OpenRecruiterPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "open_recruiter")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenRecruiterPayload> STREAM_CODEC =
            CustomPacketPayload.codec(OpenRecruiterPayload::write, OpenRecruiterPayload::read);

    private static void write(OpenRecruiterPayload p, RegistryFriendlyByteBuf buf) {
        buf.writeUtf(p.recruiterRole);
        buf.writeVarInt(p.ores);
        buf.writeVarInt(p.wood);
        buf.writeVarInt(p.food);
        buf.writeVarInt(p.structureLevel);
        buf.writeBoolean(p.canUpgrade);
        buf.writeUtf(p.upgradeLabel != null ? p.upgradeLabel : "");
        buf.writeVarInt(p.upgradeWood);
        buf.writeVarInt(p.upgradeStone);
        buf.writeVarInt(p.upgradeGold);
    }

    private static OpenRecruiterPayload read(RegistryFriendlyByteBuf buf) {
        return new OpenRecruiterPayload(
                buf.readUtf(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readBoolean(),
                buf.readUtf(),
                buf.readVarInt(),
                buf.readVarInt(),
                buf.readVarInt()
        );
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnClient(OpenRecruiterPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            Minecraft.getInstance().setScreenAndShow(new RecruiterScreen(
                    payload.recruiterRole(),
                    payload.ores(),
                    payload.wood(),
                    payload.food(),
                    payload.structureLevel(),
                    payload.canUpgrade(),
                    payload.upgradeLabel(),
                    payload.upgradeWood(),
                    payload.upgradeStone(),
                    payload.upgradeGold()
            ));
        });
    }
}
