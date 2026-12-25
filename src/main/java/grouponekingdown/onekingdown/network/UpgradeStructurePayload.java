package grouponekingdown.onekingdown.network;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.kingdom.KingdomManager;
import grouponekingdown.onekingdown.kingdom.KingdomNpcManager;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import grouponekingdown.onekingdown.structure.ProgressiveStructureBuilder;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

public record UpgradeStructurePayload(String targetCategory) implements CustomPacketPayload {

    public static final Type<UpgradeStructurePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "upgrade_structure")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, UpgradeStructurePayload> STREAM_CODEC =
            CustomPacketPayload.codec(
                    (p, buf) -> buf.writeUtf(p.targetCategory),
                    buf -> new UpgradeStructurePayload(buf.readUtf())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handleOnServer(UpgradeStructurePayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;

            KingdomManager manager = KingdomManager.get();
            if (manager == null) return;

            Optional<KingdomData.Kingdom> kingdomOpt = manager.getKingdomByPlayer(player.getUUID());
            if (kingdomOpt.isEmpty()) return;

            KingdomData.Kingdom kingdom = kingdomOpt.get();
            ServerLevel overworld = player.level().getServer().overworld();
            String cat = payload.targetCategory().toUpperCase();

            if ("REPAIR".equals(cat)) {
                StructureHealthManager.requestRepair(overworld, player, kingdom);
                return;
            }

            if ("WALL".equals(cat)) {
                handleWallUpgrade(overworld, player, kingdom, manager);
                return;
            }

            String keyword = switch (cat) {
                case "CASTLE" -> "castelo";
                case "GUARD", "BARRACKS" -> "quartel";
                case "MINE" -> "mina";
                case "FARM" -> "fazenda";
                case "CARPENTER" -> "carpintaria";
                case "CLERIC", "CHURCH" -> "igreja";
                case "HOUSE" -> "casa";
                case "WATCHTOWER" -> "vigia";
                case "STABLE" -> "estábulo";
                default -> "";
            };

            if (keyword.isEmpty()) {
                player.sendSystemMessage(Component.literal("§c[Construtor] Estrutura nao suportada para evolucao."));
                return;
            }

            StructureHealthManager.ensureCoreStructures(kingdom);
            BlockPos refPos = KingdomNpcManager.getLastInteractedNpcPos(player.getUUID());
            if (refPos == null) {
                refPos = player.blockPosition();
            }
            KingdomData.OccupiedArea area = KingdomNpcManager.findNearestStructureByKeyword(kingdom, keyword, refPos);
            if (area == null) {
                player.sendSystemMessage(Component.literal("§c[Construtor] Nenhuma estrutura desse tipo encontrada no reino para evoluir."));
                return;
            }

            int currentLevel = Math.max(1, area.level);
            BuildableStructure currentStruct = BuildableStructure.forCategoryAndLevel(cat, currentLevel);
            BuildableStructure nextStruct = currentStruct != null ? currentStruct.getNextLevel() : null;
            if (nextStruct == null) {
                player.sendSystemMessage(Component.literal("§e[Construtor] §f" + area.name + " §eja esta no nivel maximo!"));
                return;
            }

            int tier = Math.max(1, kingdom.currentTier);
            if (!player.isCreative() && !nextStruct.isUnlockedFor(tier)) {
                player.sendSystemMessage(Component.literal(
                        "§c[Construtor] Evoluir para §f" + nextStruct.displayName
                                + "§c exige a §eEra " + nextStruct.requiredTier
                                + "§c (seu reino esta na Era " + tier + ")."
                ));
                return;
            }
            double discount = kingdom.getDeity().getStructureCostMultiplier(tier, false);
            int woodCost = nextStruct.getUpgradeWoodCost(currentStruct);
            int stoneCost = nextStruct.getUpgradeStoneCost(currentStruct);
            int goldCost = nextStruct.getUpgradeGoldCost(currentStruct);
            if (woodCost > 0) woodCost = Math.max(1, (int) Math.round(woodCost * discount));
            if (stoneCost > 0) stoneCost = Math.max(1, (int) Math.round(stoneCost * discount));
            if (goldCost > 0) goldCost = Math.max(1, (int) Math.round(goldCost * discount));

            if (!player.isCreative()) {
                int availWood = KingdomNpcManager.countHybridWood(overworld, player, kingdom);
                int availStone = KingdomNpcManager.countHybridStone(overworld, player, kingdom);
                int availGold = KingdomNpcManager.countHybridGold(overworld, player, kingdom);

                if (availWood < woodCost || availStone < stoneCost || availGold < goldCost) {
                    StringBuilder req = new StringBuilder();
                    if (woodCost > 0) req.append("§e").append(woodCost).append(" Mad ");
                    if (stoneCost > 0) req.append("§7").append(stoneCost).append(" Ped ");
                    if (goldCost > 0) req.append("§6").append(goldCost).append(" Ouro ");
                    player.sendSystemMessage(Component.literal(
                            "§c[Construtor] Recursos insuficientes para evoluir para §f" + nextStruct.displayName
                                    + "§c! Necessario: " + req.toString().trim()
                                    + " §7(Disp: " + availWood + " Mad / " + availStone + " Ped / " + availGold + " Ouro)."
                    ));
                    return;
                }

                if (!KingdomNpcManager.consumeHybridResources(overworld, player, kingdom, woodCost, stoneCost, goldCost)) {
                    player.sendSystemMessage(Component.literal("§c[Construtor] Falha ao descontar os recursos da evolucao."));
                    return;
                }
            }

            BlockPos center = area.coreStructure ? switch (cat) {
                case "CASTLE" -> kingdom.getCenterPos();
                case "GUARD", "BARRACKS" -> kingdom.getBarracksPos();
                case "MINE" -> kingdom.getMinePos();
                case "FARM" -> kingdom.getFarmPos();
                case "CARPENTER" -> kingdom.getCarpenterPos();
                default -> new BlockPos(area.getCenterX(), area.baseY, area.getCenterZ());
            } : new BlockPos(area.getCenterX(), area.baseY, area.getCenterZ());

            net.minecraft.core.Direction fixedFront;
            if (area.coreStructure) {
                fixedFront = switch (cat) {
                    case "CASTLE" -> net.minecraft.core.Direction.SOUTH;
                    case "MINE" -> net.minecraft.core.Direction.EAST;
                    case "GUARD", "BARRACKS" -> net.minecraft.core.Direction.WEST;
                    case "FARM" -> net.minecraft.core.Direction.SOUTH;
                    case "CARPENTER" -> net.minecraft.core.Direction.NORTH;
                    default -> null;
                };
            } else {
                int dx = refPos.getX() - center.getX();
                int dz = refPos.getZ() - center.getZ();
                if (Math.abs(dx) >= Math.abs(dz)) {
                    fixedFront = (dx >= 0) ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST;
                } else {
                    fixedFront = (dz >= 0) ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH;
                }
            }

            boolean started = ProgressiveStructureBuilder.startUpgrade(overworld, kingdom, nextStruct, center, fixedFront, player);
            if (!started) {
                player.sendSystemMessage(Component.literal("§c[Construtor] Nao foi possivel encontrar o arquivo NBT: " + nextStruct.nbtName));
                return;
            }

            area.level = nextStruct.structureLevel;
            int newMaxHp = KingdomData.Kingdom.computeDefaultStructureHp(area.name, area.level);
            int hpDiff = Math.max(0, newMaxHp - area.maxHp);
            area.maxHp = newMaxHp;
            area.hp = Math.min(area.maxHp, area.hp + hpDiff);

            manager.saveToDisk();
            manager.sendHudSnapshot(overworld, player, kingdom, false);

            player.sendSystemMessage(Component.literal(
                    "§a[Construtor] Evoluindo §e" + area.name + " §apara §6Nv." + area.level
                            + " §7(Sangue: " + area.hp + "/" + area.maxHp + ")!"
            ));
            PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                    KingDialoguePose.COMMAND,
                    "EVOLUÇÃO INICIADA!",
                    "Construtor Real enviado para evoluir " + area.name + " para o Nível " + area.level + "!",
                    90
            ));
        });
    }

    private static void handleWallUpgrade(ServerLevel overworld, ServerPlayer player,
                                          KingdomData.Kingdom kingdom, KingdomManager manager) {
        if (ProgressiveStructureBuilder.isBuildingWallFor(kingdom.ownerUuid)) {
            player.sendSystemMessage(Component.literal("§e[Construtor] Ja existe uma obra de muralha em andamento!"));
            return;
        }

        int currentLevel = Math.max(0, kingdom.wallLevel);
        BuildableStructure currentStruct = currentLevel > 0 ? BuildableStructure.forCategoryAndLevel("WALL", currentLevel) : null;
        BuildableStructure nextStruct = currentStruct == null ? BuildableStructure.WOOD_WALL : currentStruct.getNextLevel();
        if (nextStruct == null) {
            player.sendSystemMessage(Component.literal("§e[Construtor] A Muralha ja esta no nivel maximo (Nv.4)!"));
            return;
        }

        int tier = Math.max(1, kingdom.currentTier);
        if (!player.isCreative() && !nextStruct.isUnlockedFor(tier)) {
            player.sendSystemMessage(Component.literal(
                    "§c[Construtor] Evoluir para §f" + nextStruct.displayName
                            + "§c exige a §eEra " + nextStruct.requiredTier
                            + "§c (seu reino esta na Era " + tier + ")."
            ));
            return;
        }
        double discount = kingdom.getDeity().getStructureCostMultiplier(tier, true);
        int woodCost = nextStruct.getUpgradeWoodCost(currentStruct);
        int stoneCost = nextStruct.getUpgradeStoneCost(currentStruct);
        int goldCost = nextStruct.getUpgradeGoldCost(currentStruct);
        if (woodCost > 0) woodCost = Math.max(1, (int) Math.round(woodCost * discount));
        if (stoneCost > 0) stoneCost = Math.max(1, (int) Math.round(stoneCost * discount));
        if (goldCost > 0) goldCost = Math.max(1, (int) Math.round(goldCost * discount));

        if (!player.isCreative()) {
            int availWood = KingdomNpcManager.countHybridWood(overworld, player, kingdom);
            int availStone = KingdomNpcManager.countHybridStone(overworld, player, kingdom);
            if (availWood < woodCost || availStone < stoneCost) {
                player.sendSystemMessage(Component.literal(
                        "§c[Construtor] Recursos insuficientes para " + nextStruct.displayName
                                + "! Necessario: §e" + woodCost + " Mad §7/ " + stoneCost + " Ped."
                ));
                return;
            }
            if (!KingdomNpcManager.consumeHybridResources(overworld, player, kingdom, woodCost, stoneCost, goldCost)) {
                return;
            }
        }

        boolean started = ProgressiveStructureBuilder.startConstruction(
                overworld, kingdom, nextStruct, kingdom.getCenterPos(), Rotation.NONE, player
        );
        if (started) {
            kingdom.wallLevel = nextStruct.structureLevel;
            manager.saveToDisk();
            manager.sendHudSnapshot(overworld, player, kingdom, false);
            player.sendSystemMessage(Component.literal("§a[Construtor] Evoluindo Muralha para §e" + nextStruct.displayName + "§a!"));
        }
    }
}