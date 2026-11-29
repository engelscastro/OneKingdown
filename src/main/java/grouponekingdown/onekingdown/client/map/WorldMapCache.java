package grouponekingdown.onekingdown.client.map;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class WorldMapCache {

    private static final int SCAN_RADIUS_CHUNKS = 5;
    private static final int SCAN_INTERVAL_TICKS = 8;
    private static final int MAX_CHUNKS_PER_CYCLE = 6;

    // Guarda 16x16 pixels (ARGB) por chunk descoberto
    private static final Map<Long, int[]> CHUNK_PIXELS = new ConcurrentHashMap<>();
    private static ResourceKey<Level> lastDimension = null;
    private static int tickCounter = 0;
    private static int refreshCursor = 0;

    private WorldMapCache() {}

    public static void clear() {
        CHUNK_PIXELS.clear();
        refreshCursor = 0;
    }

    private static long chunkKey(int cx, int cz) {
        return (((long) cx) & 0xFFFFFFFFL) | ((((long) cz) & 0xFFFFFFFFL) << 32);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            if (!CHUNK_PIXELS.isEmpty()) {
                clear();
                lastDimension = null;
            }
            return;
        }

        ResourceKey<Level> dim = mc.level.dimension();
        if (!dim.equals(lastDimension)) {
            clear();
            lastDimension = dim;
        }

        if (++tickCounter < SCAN_INTERVAL_TICKS) return;
        tickCounter = 0;

        int playerChunkX = mc.player.getBlockX() >> 4;
        int playerChunkZ = mc.player.getBlockZ() >> 4;
        int scanned = 0;

        // 1. Prioridade: descobrir chunks ainda nao escaneados em espiral
        for (int r = 0; r <= SCAN_RADIUS_CHUNKS && scanned < MAX_CHUNKS_PER_CYCLE; r++) {
            for (int dx = -r; dx <= r && scanned < MAX_CHUNKS_PER_CYCLE; dx++) {
                for (int dz = -r; dz <= r && scanned < MAX_CHUNKS_PER_CYCLE; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    int cx = playerChunkX + dx;
                    int cz = playerChunkZ + dz;
                    long key = chunkKey(cx, cz);
                    if (CHUNK_PIXELS.containsKey(key)) continue;

                    if (mc.level.hasChunk(cx, cz)) {
                        LevelChunk chunk = mc.level.getChunk(cx, cz);
                        CHUNK_PIXELS.put(key, sampleChunk(mc.level, chunk, cx, cz));
                        scanned++;
                    }
                }
            }
        }

        // 2. Rodizio continuo em todo o raio visivel para substituir terreno antigo pelo reino/construcoes
        int side = SCAN_RADIUS_CHUNKS * 2 + 1;
        int total = side * side;
        int attempts = 0;
        while (scanned < MAX_CHUNKS_PER_CYCLE && attempts < total) {
            int idx = refreshCursor % total;
            refreshCursor = (refreshCursor + 1) % total;
            attempts++;

            int dx = (idx % side) - SCAN_RADIUS_CHUNKS;
            int dz = (idx / side) - SCAN_RADIUS_CHUNKS;
            int cx = playerChunkX + dx;
            int cz = playerChunkZ + dz;

            if (mc.level.hasChunk(cx, cz)) {
                LevelChunk chunk = mc.level.getChunk(cx, cz);
                CHUNK_PIXELS.put(chunkKey(cx, cz), sampleChunk(mc.level, chunk, cx, cz));
                scanned++;
            }
        }
    }

    private static int[] sampleChunk(Level level, LevelChunk chunk, int chunkX, int chunkZ) {
        int[] pixels = new int[256];
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;

        for (int lz = 0; lz < 16; lz++) {
            for (int lx = 0; lx < 16; lx++) {
                int worldX = baseX + lx;
                int worldZ = baseZ + lz;
                int surfaceY = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz);
                int y = surfaceY;

                pos.set(worldX, y, worldZ);
                BlockState state = chunk.getBlockState(pos);
                while (y > level.getMinY() && state.getMapColor(level, pos) == MapColor.NONE) {
                    y--;
                    pos.set(worldX, y, worldZ);
                    state = chunk.getBlockState(pos);
                }

                MapColor mapColor = state.getMapColor(level, pos);
                int rgb = mapColor.col;

                int northY = (lz > 0) ? chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx, lz - 1) : surfaceY;
                int westY = (lx > 0) ? chunk.getHeight(Heightmap.Types.WORLD_SURFACE, lx - 1, lz) : surfaceY;

                float shade = 1.0f;
                int diff = (surfaceY - northY) + (surfaceY - westY);
                if (diff > 0) shade = Math.min(1.18f, 1.0f + diff * 0.05f);
                else if (diff < 0) shade = Math.max(0.80f, 1.0f + diff * 0.05f);

                if (mapColor == MapColor.WATER) {
                    shade *= 0.92f;
                }

                int r = Math.min(255, Math.max(0, (int) (((rgb >> 16) & 0xFF) * shade)));
                int g = Math.min(255, Math.max(0, (int) (((rgb >> 8) & 0xFF) * shade)));
                int b = Math.min(255, Math.max(0, (int) ((rgb & 0xFF) * shade)));

                pixels[(lz << 4) | lx] = 0xFF000000 | (r << 16) | (g << 8) | b;
            }
        }
        return pixels;
    }

    public static int[] getChunkPixels(int chunkX, int chunkZ) {
        return CHUNK_PIXELS.get(chunkKey(chunkX, chunkZ));
    }

    public static boolean isExplored(int worldX, int worldZ) {
        return CHUNK_PIXELS.containsKey(chunkKey(worldX >> 4, worldZ >> 4));
    }
}