package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import grouponekingdown.onekingdown.structure.ProgressiveStructureBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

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

            KingdomManager manager = KingdomManager.get();
            if (manager == null) return;

            Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(player.getUUID());
            if (kingdomOpt.isEmpty()) {
                player.sendSystemMessage(Component.literal("§c[General] Voce precisa de um reino ativo para construir!"));
                return;
            }
            KingdomData.Kingdom kingdom = kingdomOpt.get();

            BuildableStructure structure = BuildableStructure.byOrdinal(payload.structureOrdinal());
            int tier = Math.max(1, kingdom.currentTier);

            if (!player.isCreative() && !structure.isUnlockedFor(tier)) {
                player.sendSystemMessage(Component.literal(
                        "§c[General] A estrutura §f" + structure.displayName
                                + "§c exige a §eEra " + structure.requiredTier
                                + "§c (seu reino esta na Era " + tier + ")."
                ));
                return;
            }

            ServerLevel overworld = player.level().getServer().overworld();

            if (structure.perimeterWall && ProgressiveStructureBuilder.isBuildingWallFor(kingdom.ownerUuid)) {
                player.sendSystemMessage(Component.literal("§e[General] O Construtor ja esta erguendo uma muralha no perimetro!"));
                return;
            }

            BlockPos targetPos = new BlockPos(payload.x(), payload.y(), payload.z());
            Rotation rotation = switch (Math.floorMod(payload.rotationSteps(), 4)) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            };

            int areaMinX = 0, areaMaxX = 0, areaMinZ = 0, areaMaxZ = 0;

            if (!structure.perimeterWall) {
                Identifier structureId = Identifier.fromNamespaceAndPath(Onekingdown.MODID, structure.nbtName);
                Optional<StructureTemplate> templateOpt = overworld.getStructureTemplateManager().get(structureId);
                if (templateOpt.isEmpty()) {
                    player.sendSystemMessage(Component.literal(
                            "§c[General] Nao foi possivel encontrar o arquivo NBT: " + structure.nbtName
                    ));
                    return;
                }

                Vec3i size = templateOpt.get().getSize();
                boolean rotated90 = (rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90);
                int effSizeX = rotated90 ? size.getZ() : size.getX();
                int effSizeZ = rotated90 ? size.getX() : size.getZ();

                areaMinX = targetPos.getX() - (effSizeX / 2);
                areaMaxX = areaMinX + effSizeX - 1;
                areaMinZ = targetPos.getZ() - (effSizeZ / 2);
                areaMaxZ = areaMinZ + effSizeZ - 1;

                if (kingdom.isAreaOccupied(areaMinX, areaMaxX, areaMinZ, areaMaxZ)) {
                    player.sendSystemMessage(Component.literal(
                            "§c[Construtor] Ja existe uma construcao nesse local! Escolha outro espaco livre."
                    ));
                    return;
                }
            }

            // Aplica descontos de Divindade (Mystra Era 2: -20% obras; Torm Era 2: -25% muralhas)
            double deityDiscount = kingdom.getDeity().getStructureCostMultiplier(tier, structure.perimeterWall);
            int baseWood = structure.getWoodCost(tier);
            int baseOre = structure.getOreCost(tier);
            int woodCost = baseWood > 0 ? Math.max(1, (int) Math.round(baseWood * deityDiscount)) : 0;
            int oreCost = baseOre > 0 ? Math.max(1, (int) Math.round(baseOre * deityDiscount)) : 0;

            if (!player.isCreative()) {
                int availWood = KingdomNpcManager.countHybridWood(overworld, player, kingdom);
                int availOres = KingdomNpcManager.countHybridOres(overworld, player, kingdom);

                if (availWood < woodCost || availOres < oreCost) {
                    String requiredText = oreCost > 0
                            ? "§e" + woodCost + " Madeira§c e §b" + oreCost + " Minerios"
                            : "§e" + woodCost + " Madeira§c";
                    player.sendSystemMessage(Component.literal(
                            "§c[General] Recursos insuficientes (Era " + tier + ") para §f" + structure.displayName
                                    + "§c! Necessario: " + requiredText
                                    + " §7(Disponivel: " + availWood + " Mad / " + availOres + " Min)."
                    ));
                    return;
                }

                if (!KingdomNpcManager.consumeHybridResources(overworld, player, kingdom, woodCost, oreCost)) {
                    player.sendSystemMessage(Component.literal("§c[General] Falha ao descontar os recursos da obra."));
                    return;
                }
                manager.sendHudSnapshot(overworld, player, kingdom);
            }

            boolean started = ProgressiveStructureBuilder.startConstruction(overworld, kingdom, structure, targetPos, rotation, player);

            if (started) {
                if (!structure.perimeterWall) {
                    kingdom.registerOccupiedArea(structure.displayName, areaMinX, areaMaxX, areaMinZ, areaMaxZ);

                    if ("house_nv1".equalsIgnoreCase(structure.nbtName)
                            || "house_nv1.nbt".equalsIgnoreCase(structure.nbtName)) {
                        kingdom.bonusCitizens += 5;
                        player.sendSystemMessage(Component.literal(
                                "§a[Reino] Casa construida! Limite de cidadaos aumentado em §e+5 §a("
                                        + kingdom.getTotalCitizens() + "/" + kingdom.getMaxCitizens() + ")."
                        ));
                    }

                    manager.saveToDisk();
                    manager.sendHudSnapshot(overworld, player, kingdom);
                }

                String costTag = player.isCreative()
                        ? "§7(Criativo)"
                        : (oreCost > 0
                        ? "§7(-" + woodCost + " Mad, -" + oreCost + " Min)"
                        : "§7(-" + woodCost + " Mad)");
                player.sendSystemMessage(Component.literal(
                        "§e[General] Construtor Real enviado para erguer §f" + structure.displayName + " " + costTag + "!"
                ));
                PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                        KingDialoguePose.COMMAND,
                        "OBRA AUTORIZADA!",
                        "Construtor Real a caminho! Erguendo " + structure.displayName + " de baixo para cima!",
                        80
                ));
            }
        });
    }
}
