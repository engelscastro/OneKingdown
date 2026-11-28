package grouponekingdown.onekingdown.structure;

import grouponekingdown.onekingdown.Onekingdown;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class ProgressiveStructureBuilder {

    private static final List<ConstructionJob> ACTIVE_JOBS = new ArrayList<>();

    public static boolean startConstruction(ServerLevel level, BuildableStructure structure, BlockPos center, Rotation rotation, ServerPlayer builder) {
        Identifier structureId = Identifier.fromNamespaceAndPath(Onekingdown.MODID, structure.nbtName);
        Optional<StructureTemplate> templateOpt = level.getStructureTemplateManager().get(structureId);
        if (templateOpt.isEmpty()) {
            return false;
        }

        StructureTemplate template = templateOpt.get();
        Vec3i size = template.getSize();
        BlockPos adjustedCenter = center.offset(0, structure.yOffset, 0);
        BlockPos placeOrigin = new BlockPos(
                adjustedCenter.getX() - (size.getX() / 2),
                adjustedCenter.getY(),
                adjustedCenter.getZ() - (size.getZ() / 2)
        );

        int totalLayers = Math.max(1, size.getY());
        int totalTicks = Math.max(20, structure.buildTimeSeconds * 20);
        double ticksPerLayer = (double) totalTicks / totalLayers;

        ACTIVE_JOBS.add(new ConstructionJob(
                template,
                size,
                placeOrigin,
                rotation,
                structure.displayName,
                builder.getUUID(),
                ticksPerLayer
        ));
        return true;
    }

    public static void tick(ServerLevel level) {
        if (ACTIVE_JOBS.isEmpty()) return;

        Iterator<ConstructionJob> it = ACTIVE_JOBS.iterator();
        while (it.hasNext()) {
            ConstructionJob job = it.next();
            job.elapsedTicks++;

            int targetLayer = (int) Math.floor(job.elapsedTicks / job.ticksPerLayer);
            while (job.nextLayer <= targetLayer && job.nextLayer < job.size.getY()) {
                placeLayer(level, job, job.nextLayer);
                job.nextLayer++;
            }

            if (job.nextLayer >= job.size.getY()) {
                ServerPlayer player = level.getServer().getPlayerList().getPlayer(job.builderUuid);
                if (player != null) {
                    player.sendSystemMessage(Component.literal(
                            "§a[General] Construcao de §e" + job.displayName + "§a concluida!"
                    ));
                }
                it.remove();
            }
        }
    }

    private static void placeLayer(ServerLevel level, ConstructionJob job, int layerOffset) {
        int worldY = job.placeOrigin.getY() + layerOffset;
        int maxDim = Math.max(job.size.getX(), job.size.getZ()) + 4;

        // Restringe a colocacao apenas a fatia horizontal atual (worldY)
        BoundingBox sliceBox = new BoundingBox(
                job.placeOrigin.getX() - maxDim,
                worldY,
                job.placeOrigin.getZ() - maxDim,
                job.placeOrigin.getX() + maxDim * 2,
                worldY,
                job.placeOrigin.getZ() + maxDim * 2
        );

        StructurePlaceSettings settings = new StructurePlaceSettings()
                .setRotation(job.rotation)
                .setRotationPivot(new BlockPos(job.size.getX() / 2, 0, job.size.getZ() / 2))
                .setBoundingBox(sliceBox);

        job.template.placeInWorld(level, job.placeOrigin, job.placeOrigin, settings, level.getRandom(), Block.UPDATE_ALL);
    }

    private static class ConstructionJob {
        final StructureTemplate template;
        final Vec3i size;
        final BlockPos placeOrigin;
        final Rotation rotation;
        final String displayName;
        final UUID builderUuid;
        final double ticksPerLayer;

        int elapsedTicks = 0;
        int nextLayer = 0;

        ConstructionJob(StructureTemplate template, Vec3i size, BlockPos placeOrigin, Rotation rotation,
                        String displayName, UUID builderUuid, double ticksPerLayer) {
            this.template = template;
            this.size = size;
            this.placeOrigin = placeOrigin;
            this.rotation = rotation;
            this.displayName = displayName;
            this.builderUuid = builderUuid;
            this.ticksPerLayer = ticksPerLayer;
        }
    }
}