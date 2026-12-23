package grouponekingdown.onekingdown.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.network.PlaceStructurePayload;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.SubmitCustomGeometryEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class StructurePlacementManager {
    private static BuildableStructure activeStructure = null;
    private static int rotationSteps = 0;
    private static BlockPos lastTargetPos = null;

    // Cache da geometria externa de cada arquivo .nbt
    private static final Map<String, CachedStructure> STRUCTURE_CACHE = new HashMap<>();

    private record ExposedBlock(int x, int y, int z, int faceMask) {}

    private record CachedStructure(int sizeX, int sizeY, int sizeZ, List<ExposedBlock> blocks) {}

    // Bits de faces expostas
    private static final int FACE_UP    = 1;
    private static final int FACE_DOWN  = 1 << 1;
    private static final int FACE_NORTH = 1 << 2; // -Z
    private static final int FACE_SOUTH = 1 << 3; // +Z
    private static final int FACE_WEST  = 1 << 4; // -X
    private static final int FACE_EAST  = 1 << 5; // +X

    public static boolean isPlacing() {
        return activeStructure != null;
    }

    public static BuildableStructure getActiveStructure() {
        return activeStructure;
    }

    public static int getRotationDegrees() {
        return computeEffectiveRotationSteps(activeStructure) * 90;
    }

    private static Direction getNativeFront(BuildableStructure structure) {
        if (structure == null) return Direction.SOUTH;
        return switch (structure) {
            case BARRACKS_NV1, BARRACKS_NV2, BARRACKS_NV3,
                 FARM_NV1, FARM_NV2, FARM_NV3,
                 MINA_NV1, MINA_NV2, MINA_NV3,
                 CARPENTER_NV1, CARPENTER_NV2, CARPENTER_NV3,
                 HOUSE_NV1, HOUSE_NV2,
                 IGREJA_NV1, IGREJA_NV2,
                 TORRE_MAGO -> Direction.NORTH;
            default -> Direction.SOUTH;
        };
    }

    private static int dirIndex(Direction dir) {
        return switch (dir) {
            case SOUTH -> 0;
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
    }

    private static int computeEffectiveRotationSteps(BuildableStructure structure) {
        if (structure == null) return 0;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return rotationSteps;

        Direction desiredFront = mc.player.getDirection().getOpposite();
        Direction nativeFront = getNativeFront(structure);
        return Math.floorMod(dirIndex(desiredFront) - dirIndex(nativeFront), 4);
    }

    public static void startPlacing(BuildableStructure structure) {
        activeStructure = structure;
        rotationSteps = 0;
        if (structure != null && structure.nbtName != null && !structure.nbtName.isEmpty()) {
            getOrLoadStructure(structure);
        }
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
                computeEffectiveRotationSteps(activeStructure)
        ));
        activeStructure = null;
        lastTargetPos = null;
        return true;
    }

    /**
     * Atualiza a posicao miravel no chao a cada ClientTickEvent.Post (sem particulas).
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

        lastTargetPos = ((BlockHitResult) hit).getBlockPos();
    }

    /**
     * Renderiza o holograma 3D azul exato da estrutura no mundo.
     */
    public static void onSubmitCustomGeometry(SubmitCustomGeometryEvent event) {
        if (!isPlacing() || lastTargetPos == null) return;

        BuildableStructure structure = activeStructure;
        BlockPos center = lastTargetPos;
        int rot = computeEffectiveRotationSteps(structure);

        CachedStructure cached = getOrLoadStructure(structure);
        Vec3 camPos = event.getLevelRenderState().cameraRenderState.pos;

        int rawSx = (cached != null) ? cached.sizeX() : structure.sizeX;
        int rawSy = (cached != null) ? cached.sizeY() : structure.sizeY;
        int rawSz = (cached != null) ? cached.sizeZ() : structure.sizeZ;

        boolean swapped = (rot % 2) == 1;
        int sx = swapped ? rawSz : rawSx;
        int sz = swapped ? rawSx : rawSz;

        int originX = center.getX() - (sx / 2);
        int originY = center.getY() + 1 + structure.yOffset;
        int originZ = center.getZ() - (sz / 2);

        PoseStack poseStack = event.getPoseStack();
        poseStack.pushPose();
        poseStack.translate(originX - camPos.x, originY - camPos.y, originZ - camPos.z);

        event.getSubmitNodeCollector().submitCustomGeometry(
                poseStack,
                RenderTypes.debugQuads(),
                (pose, consumer) -> {
                    if (cached != null && !cached.blocks().isEmpty()) {
                        for (ExposedBlock b : cached.blocks()) {
                            int rx;
                            int rz;
                            int rMask = rotateFaceMask(b.faceMask(), rot);
                            switch (rot) {
                                case 1 -> { // 90 deg CW
                                    rx = rawSz - 1 - b.z();
                                    rz = b.x();
                                }
                                case 2 -> { // 180 deg
                                    rx = rawSx - 1 - b.x();
                                    rz = rawSz - 1 - b.z();
                                }
                                case 3 -> { // 270 deg CW
                                    rx = b.z();
                                    rz = rawSx - 1 - b.x();
                                }
                                default -> {
                                    rx = b.x();
                                    rz = b.z();
                                }
                            }
                            emitBlockFaces(pose, consumer, rx, b.y(), rz, rMask);
                        }
                    } else {
                        // Fallback: caixa azul translúcida do tamanho exato
                        emitBox(pose, consumer, 0, 0, 0, sx, rawSy, sz);
                    }
                }
        );

        poseStack.popPose();
    }

    private static int rotateFaceMask(int mask, int rot) {
        int result = mask & (FACE_UP | FACE_DOWN);
        for (int i = 0; i < rot; i++) {
            int next = result;
            if ((mask & FACE_NORTH) != 0) next |= FACE_EAST;
            if ((mask & FACE_EAST) != 0)  next |= FACE_SOUTH;
            if ((mask & FACE_SOUTH) != 0) next |= FACE_WEST;
            if ((mask & FACE_WEST) != 0)  next |= FACE_NORTH;
            mask = next;
        }
        return mask;
    }

    private static void emitBlockFaces(PoseStack.Pose pose, VertexConsumer consumer,
                                       float x, float y, float z, int mask) {
        float x1 = x + 1.0f;
        float y1 = y + 1.0f;
        float z1 = z + 1.0f;

        // Tons de azul holografico com leve sombreamento direcional para destacar a silhueta 3D
        if ((mask & FACE_UP) != 0) {
            emitQuad(pose, consumer, x, y1, z, x, y1, z1, x1, y1, z1, x1, y1, z, 0.25f, 0.72f, 1.0f, 0.42f);
        }
        if ((mask & FACE_DOWN) != 0) {
            emitQuad(pose, consumer, x, y, z1, x, y, z, x1, y, z, x1, y, z1, 0.10f, 0.35f, 0.75f, 0.32f);
        }
        if ((mask & FACE_NORTH) != 0) {
            emitQuad(pose, consumer, x1, y, z, x, y, z, x, y1, z, x1, y1, z, 0.16f, 0.56f, 0.96f, 0.38f);
        }
        if ((mask & FACE_SOUTH) != 0) {
            emitQuad(pose, consumer, x, y, z1, x1, y, z1, x1, y1, z1, x, y1, z1, 0.16f, 0.56f, 0.96f, 0.38f);
        }
        if ((mask & FACE_WEST) != 0) {
            emitQuad(pose, consumer, x, y, z, x, y, z1, x, y1, z1, x, y1, z, 0.12f, 0.48f, 0.90f, 0.36f);
        }
        if ((mask & FACE_EAST) != 0) {
            emitQuad(pose, consumer, x1, y, z1, x1, y, z, x1, y1, z, x1, y1, z1, 0.12f, 0.48f, 0.90f, 0.36f);
        }
    }

    private static void emitBox(PoseStack.Pose pose, VertexConsumer consumer,
                                float x0, float y0, float z0, float x1, float y1, float z1) {
        emitQuad(pose, consumer, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, 0.25f, 0.72f, 1.0f, 0.35f);
        emitQuad(pose, consumer, x0, y0, z1, x0, y0, z0, x1, y0, z0, x1, y0, z1, 0.10f, 0.35f, 0.75f, 0.25f);
        emitQuad(pose, consumer, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0.16f, 0.56f, 0.96f, 0.30f);
        emitQuad(pose, consumer, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0.16f, 0.56f, 0.96f, 0.30f);
        emitQuad(pose, consumer, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, 0.12f, 0.48f, 0.90f, 0.28f);
        emitQuad(pose, consumer, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 0.12f, 0.48f, 0.90f, 0.28f);
    }

    private static void emitQuad(PoseStack.Pose pose, VertexConsumer consumer,
                                 float x1, float y1, float z1,
                                 float x2, float y2, float z2,
                                 float x3, float y3, float z3,
                                 float x4, float y4, float z4,
                                 float r, float g, float b, float a) {
        consumer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a);
        consumer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a);
        consumer.addVertex(pose, x3, y3, z3).setColor(r, g, b, a);
        consumer.addVertex(pose, x4, y4, z4).setColor(r, g, b, a);
    }

    private static CachedStructure getOrLoadStructure(BuildableStructure structure) {
        String nbtName = structure.nbtName;
        if (nbtName == null || nbtName.isEmpty()) return null;

        if (STRUCTURE_CACHE.containsKey(nbtName)) {
            return STRUCTURE_CACHE.get(nbtName);
        }

        CachedStructure loaded = loadStructureFromClasspath(nbtName, structure);
        STRUCTURE_CACHE.put(nbtName, loaded);
        return loaded;
    }

    private static CachedStructure loadStructureFromClasspath(String nbtName, BuildableStructure fallback) {
        String[] paths = {
                "/data/" + Onekingdown.MODID + "/structure/" + nbtName + ".nbt",
                "/data/" + Onekingdown.MODID + "/structures/" + nbtName + ".nbt"
        };

        for (String path : paths) {
            try (InputStream stream = StructurePlacementManager.class.getResourceAsStream(path)) {
                if (stream == null) continue;

                CompoundTag root = NbtIo.readCompressed(stream, NbtAccounter.unlimitedHeap());

                int sx = fallback.sizeX;
                int sy = fallback.sizeY;
                int sz = fallback.sizeZ;
                ListTag sizeList = root.getList("size").orElse(null);
                if (sizeList != null && sizeList.size() >= 3) {
                    sx = sizeList.getInt(0).orElse(sx);
                    sy = sizeList.getInt(1).orElse(sy);
                    sz = sizeList.getInt(2).orElse(sz);
                }

                // Identifica quais indices da paleta sao ar / structure_void / barrier
                ListTag palette = root.getList("palette").orElse(null);
                Set<Integer> skipStates = new HashSet<>();
                if (palette != null) {
                    for (int i = 0; i < palette.size(); i++) {
                        CompoundTag entry = palette.getCompound(i).orElse(null);
                        if (entry == null) continue;
                        String name = entry.getString("Name").orElse("");
                        if (name.equals("minecraft:air")
                                || name.equals("minecraft:cave_air")
                                || name.equals("minecraft:void_air")
                                || name.equals("minecraft:structure_void")
                                || name.equals("minecraft:barrier")) {
                            skipStates.add(i);
                        }
                    }
                }

                ListTag blocksTag = root.getList("blocks").orElse(null);
                if (blocksTag == null) return null;

                Set<Long> occupied = new HashSet<>();
                List<int[]> solidCoords = new ArrayList<>(blocksTag.size());

                for (int i = 0; i < blocksTag.size(); i++) {
                    CompoundTag bTag = blocksTag.getCompound(i).orElse(null);
                    if (bTag == null) continue;
                    int stateIdx = bTag.getInt("state").orElse(-1);
                    if (skipStates.contains(stateIdx)) continue;

                    ListTag posList = bTag.getList("pos").orElse(null);
                    if (posList == null || posList.size() < 3) continue;

                    int bx = posList.getInt(0).orElse(0);
                    int by = posList.getInt(1).orElse(0);
                    int bz = posList.getInt(2).orElse(0);
                    occupied.add(BlockPos.asLong(bx, by, bz));
                    solidCoords.add(new int[]{bx, by, bz});
                }

                // Mantem apenas blocos com pelo menos 1 face exposta (otimizacao + visual limpo)
                List<ExposedBlock> exposed = new ArrayList<>(solidCoords.size() / 2);
                for (int[] c : solidCoords) {
                    int bx = c[0], by = c[1], bz = c[2];
                    int mask = 0;
                    if (!occupied.contains(BlockPos.asLong(bx, by + 1, bz))) mask |= FACE_UP;
                    if (!occupied.contains(BlockPos.asLong(bx, by - 1, bz))) mask |= FACE_DOWN;
                    if (!occupied.contains(BlockPos.asLong(bx, by, bz - 1))) mask |= FACE_NORTH;
                    if (!occupied.contains(BlockPos.asLong(bx, by, bz + 1))) mask |= FACE_SOUTH;
                    if (!occupied.contains(BlockPos.asLong(bx - 1, by, bz))) mask |= FACE_WEST;
                    if (!occupied.contains(BlockPos.asLong(bx + 1, by, bz))) mask |= FACE_EAST;

                    if (mask != 0) {
                        exposed.add(new ExposedBlock(bx, by, bz, mask));
                    }
                }

                return new CachedStructure(sx, sy, sz, exposed);
            } catch (Exception ignored) {
            }
        }
        return null;
    }
}
