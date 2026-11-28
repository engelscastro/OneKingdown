package grouponekingdown.onekingdown.client;

import grouponekingdown.onekingdown.structure.BuildableStructure;
import grouponekingdown.onekingdown.network.PlaceStructurePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class StructurePlacementManager {
    private static final DustParticleOptions BLUE_DUST = new DustParticleOptions(0x2288FF, 1.4f);

    private static BuildableStructure activeStructure = null;
    private static int rotationSteps = 0;
    private static BlockPos lastTargetPos = null;

    public static boolean isPlacing() {
        return activeStructure != null;
    }

    public static BuildableStructure getActiveStructure() {
        return activeStructure;
    }

    public static int getRotationDegrees() {
        return rotationSteps * 90;
    }

    public static void startPlacing(BuildableStructure structure) {
        activeStructure = structure;
        rotationSteps = 0;
    }

    public static void rotate() {
        if (!isPlacing()) return;
        rotationSteps = (rotationSteps + 1) % 4;
    }

    public static void cancel() {
        if (!isPlacing()) return;
        activeStructure = null;
        lastTargetPos = null;
    }

    public static boolean confirmPlacement() {
        if (!isPlacing() || lastTargetPos == null) return false;
        ClientPacketDistributor.sendToServer(new PlaceStructurePayload(
                activeStructure.ordinal(),
                lastTargetPos.getX(),
                lastTargetPos.getY(),
                lastTargetPos.getZ(),
                rotationSteps
        ));
        activeStructure = null;
        lastTargetPos = null;
        return true;
    }

    /**
     * Chamado a cada ClientTickEvent.Post para desenhar o quadrado azul do tamanho do NBT.
     */
    public static void onClientTick() {
        if (!isPlacing()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;

        HitResult hit = mc.player.pick(40.0, 0.0f, false);
        if (hit.getType() != HitResult.Type.BLOCK) {
            lastTargetPos = null;
            return;
        }

        BlockPos center = ((BlockHitResult) hit).getBlockPos();
        lastTargetPos = center;

        boolean swapped = (rotationSteps % 2) == 1;
        int sx = swapped ? activeStructure.sizeZ : activeStructure.sizeX;
        int sz = swapped ? activeStructure.sizeX : activeStructure.sizeZ;

        int minX = center.getX() - (sx / 2);
        int maxX = minX + sx;
        int minZ = center.getZ() - (sz / 2);
        int maxZ = minZ + sz;
        double y = center.getY() + 1.15;

        // Desenha as 4 bordas do quadrado azul no chao
        for (int x = minX; x <= maxX; x++) {
            mc.level.addParticle(BLUE_DUST, x, y, minZ, 0, 0, 0);
            mc.level.addParticle(BLUE_DUST, x, y, maxZ, 0, 0, 0);
        }
        for (int z = minZ; z <= maxZ; z++) {
            mc.level.addParticle(BLUE_DUST, minX, y, z, 0, 0, 0);
            mc.level.addParticle(BLUE_DUST, maxX, y, z, 0, 0, 0);
        }

        // Pilares azuis nos 4 cantos para dar nocao da altura
        int cornerHeight = Math.min(8, activeStructure.sizeY);
        for (int dy = 1; dy <= cornerHeight; dy += 2) {
            double py = y + dy;
            mc.level.addParticle(BLUE_DUST, minX, py, minZ, 0, 0, 0);
            mc.level.addParticle(BLUE_DUST, maxX, py, minZ, 0, 0, 0);
            mc.level.addParticle(BLUE_DUST, minX, py, maxZ, 0, 0, 0);
            mc.level.addParticle(BLUE_DUST, maxX, py, maxZ, 0, 0, 0);
        }
    }
}