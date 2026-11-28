package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import grouponekingdown.onekingdown.structure.ProgressiveStructureBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PlaceStructurePayload(
        int structureOrdinal,
        int x,
        int y,
        int z,
        int rotationSteps
) implements CustomPacketPayload {

    public static final Type<PlaceStructurePayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "place_structure"));

    public static final StreamCodec<FriendlyByteBuf, PlaceStructurePayload> STREAM_CODEC =
            StreamCodec.of(
                    (buf, p) -> {
                        buf.writeInt(p.structureOrdinal);
                        buf.writeInt(p.x);
                        buf.writeInt(p.y);
                        buf.writeInt(p.z);
                        buf.writeInt(p.rotationSteps);
                    },
                    buf -> new PlaceStructurePayload(
                            buf.readInt(),
                            buf.readInt(),
                            buf.readInt(),
                            buf.readInt(),
                            buf.readInt()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(PlaceStructurePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            BlockPos targetPos = new BlockPos(payload.x(), payload.y(), payload.z());
            BuildableStructure structure = BuildableStructure.byOrdinal(payload.structureOrdinal());
            Rotation rotation = switch (Math.floorMod(payload.rotationSteps(), 4)) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };

            ServerLevel overworld = player.level().getServer().overworld();
            boolean started = ProgressiveStructureBuilder.startConstruction(overworld, structure, targetPos, rotation, player);

            if (started) {
                player.sendSystemMessage(Component.literal(
                        "§e[General] Iniciando construcao de §f" + structure.displayName
                                + " §7(" + structure.buildTimeSeconds + "s)..."
                ));
            } else {
                player.sendSystemMessage(Component.literal(
                        "§c[General] Nao foi possivel encontrar o arquivo NBT: " + structure.nbtName
                ));
            }
        });
    }
}