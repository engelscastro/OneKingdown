package grouponekingdown.onekingdown.kingdom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import grouponekingdown.onekingdown.Config;
import grouponekingdown.onekingdown.invasion.InvasionManager;
import grouponekingdown.onekingdown.structure.StructureHealthManager;
import grouponekingdown.onekingdown.network.KingDialoguePayload;
import grouponekingdown.onekingdown.network.KingdomAudioPayload;
import grouponekingdown.onekingdown.network.OpenRoomSetupPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class KingdomManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RANDOM = new Random();

    private static final int DEFAULT_KINGDOM_STEP = 300;
    private static final int SEA_LEVEL_Y = 63;
    private static final int MIN_KINGDOM_Y = 63;
    private static final int MAX_KINGDOM_Y = 68;
    private static final int MAX_CORNER_Y = 76;

    private static final int LOBBY_Y = 220;
    private static final int LOBBY_HALF_SIZE = 7;
    private static final int LOBBY_HEIGHT = 5;
    private static final int LOBBY_COUNTDOWN_SECONDS = 5;
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static KingdomManager instance;

    private record PendingKingdomBuild(
            KingdomData.Room room,
            int slotIndex,
            UUID playerUuid,
            String ownerName
    ) {}

    private final Path saveFile;
    private KingdomData.WorldState state;
    private int productionTickCounter = 0;
    private int hudTickCounter = 0;
    private static final int NPC_PROGRESS_INTERVAL_SECONDS = 30;
    private static final int NPC_XP_PER_CYCLE = 30;
    private int npcProgressSeconds = 0;

    private final Queue<PendingKingdomBuild> kingdomBuildQueue = new ArrayDeque<>();
    private final Set<UUID> playersInLobby = new HashSet<>();
    private final Map<UUID, Long> loginSyncGraceUntil = new HashMap<>();
    private final Map<UUID, String> lastAudioModeByPlayer = new HashMap<>();
    private boolean lobbyBuilt = false;
    private boolean lobbyStarting = false;
    private int lobbyCountdownSeconds = 0;
    private int lobbyTotalToBuild = 0;
    private int lobbyBuiltCount = 0;

    private KingdomManager(Path saveFile) {
        this.saveFile = saveFile;
        this.state = loadFromDisk();
    }

    public static void init(MinecraftServer server) {
        Path path = server.getWorldPath(LevelResource.ROOT).resolve("onekingdown_kingdoms.json");
        instance = new KingdomManager(path);
        LOGGER.info("OneKingdown carregado com {} sala(s).", instance.state.rooms.size());
    }

    public static void shutdown() {
        if (instance != null) {
            instance.saveToDisk();
            instance = null;
        }
    }

    public static KingdomManager get() {
        return instance;
    }

    public void scheduleLoginSync(ServerLevel overworld, ServerPlayer player) {
        loginSyncGraceUntil.put(player.getUUID(), overworld.getGameTime() + 100L); // 5 segundos
    }

    public void setPlayerAudioMode(UUID playerUuid, String mode) {
        if (playerUuid == null) return;
        lastAudioModeByPlayer.put(playerUuid, mode == null ? "NONE" : mode);
    }

    private void syncPlayerAudioMode(ServerPlayer player) {
        if (playersInLobby.contains(player.getUUID())) {
            String prev = lastAudioModeByPlayer.get(player.getUUID());
            if (!"NONE".equals(prev)) {
                lastAudioModeByPlayer.put(player.getUUID(), "NONE");
                PacketDistributor.sendToPlayer(player, new KingdomAudioPayload("NONE", ""));
            }
            return;
        }

        String desiredMode;
        if (InvasionManager.isRunning()) {
            desiredMode = "INVASION";
        } else if (findKingdomNear(player.blockPosition(), 16).isPresent()) {
            desiredMode = "CITY";
        } else {
            desiredMode = "NONE";
        }

        String prev = lastAudioModeByPlayer.get(player.getUUID());
        if (!desiredMode.equals(prev)) {
            lastAudioModeByPlayer.put(player.getUUID(), desiredMode);
            PacketDistributor.sendToPlayer(player, new KingdomAudioPayload(desiredMode, ""));
        }
    }

    private KingdomData.WorldState loadFromDisk() {
        if (Files.exists(saveFile)) {
            try {
                String json = Files.readString(saveFile);
                KingdomData.WorldState loaded = GSON.fromJson(json, KingdomData.WorldState.class);
                if (loaded != null) return loaded;
            } catch (IOException e) {
                LOGGER.error("Erro ao carregar dados de reinos do OneKingdown", e);
            }
        }
        return new KingdomData.WorldState();
    }

    public void saveToDisk() {
        try {
            Files.writeString(saveFile, GSON.toJson(state));
        } catch (IOException e) {
            LOGGER.error("Erro ao salvar dados de reinos do OneKingdown", e);
        }
    }

    private static String generateRoomCode() {
        int num = 1000 + RANDOM.nextInt(9000);
        return "OKD-" + num;
    }

    public KingdomData.Room getOrCreatePrimaryRoom() {
        if (!state.rooms.isEmpty()) {
            KingdomData.Room first = state.rooms.get(0);
            if (first.roomCode == null || first.roomCode.isEmpty()) {
                first.roomCode = generateRoomCode();
                saveToDisk();
            }
            return first;
        }
        KingdomData.Room newRoom = new KingdomData.Room(
                state.nextRoomId++,
                Math.min(5, Math.max(1, Config.maxPlayersPerRoom)),
                generateRoomCode()
        );
        state.rooms.add(newRoom);
        saveToDisk();
        return newRoom;
    }

    public void openRoomSetupForPlayer(ServerPlayer player) {
        KingdomData.Room room = getOrCreatePrimaryRoom();
        ServerLevel overworld = player.level().getServer().overworld();

        sendPlayerToSkyLobby(overworld, player, room);

        boolean alreadyConfigured = room.configured;
        String codeToSend = alreadyConfigured ? "" : room.roomCode;
        PacketDistributor.sendToPlayer(player, new OpenRoomSetupPayload(codeToSend, alreadyConfigured, room.maxPlayers));
    }

    private void ensureSkyLobbyBuilt(ServerLevel overworld, KingdomData.Room room) {
        if (lobbyBuilt) return;

        int originX = (room.roomId - 1) * Config.roomSpacing;
        int originZ = 0;

        BlockState wallBorder = Blocks.STONE_BRICKS.defaultBlockState();
        BlockState floorCenter = Blocks.QUARTZ_BLOCK.defaultBlockState();
        BlockState lightBlock = Blocks.SEA_LANTERN.defaultBlockState();
        BlockState glassBlock = Blocks.GLASS.defaultBlockState();
        BlockState pillarBlock = Blocks.CHISELED_STONE_BRICKS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();

        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int dx = -LOBBY_HALF_SIZE; dx <= LOBBY_HALF_SIZE; dx++) {
            for (int dz = -LOBBY_HALF_SIZE; dz <= LOBBY_HALF_SIZE; dz++) {
                int x = originX + dx;
                int z = originZ + dz;
                overworld.getChunk(x >> 4, z >> 4);

                boolean isEdge = Math.abs(dx) == LOBBY_HALF_SIZE || Math.abs(dz) == LOBBY_HALF_SIZE;
                boolean isCorner = Math.abs(dx) == LOBBY_HALF_SIZE && Math.abs(dz) == LOBBY_HALF_SIZE;
                boolean isCrossLight = (dx == 0 || dz == 0) && Math.abs(dx) <= 4 && Math.abs(dz) <= 4;

                pos.set(x, LOBBY_Y, z);
                if (isEdge) {
                    overworld.setBlock(pos, wallBorder, FAST_BLOCK_FLAGS);
                } else if (isCrossLight) {
                    overworld.setBlock(pos, lightBlock, FAST_BLOCK_FLAGS);
                } else {
                    overworld.setBlock(pos, floorCenter, FAST_BLOCK_FLAGS);
                }

                for (int dy = 1; dy < LOBBY_HEIGHT; dy++) {
                    pos.set(x, LOBBY_Y + dy, z);
                    if (isCorner) {
                        overworld.setBlock(pos, pillarBlock, FAST_BLOCK_FLAGS);
                    } else if (isEdge) {
                        overworld.setBlock(pos, glassBlock, FAST_BLOCK_FLAGS);
                    } else {
                        overworld.setBlock(pos, air, FAST_BLOCK_FLAGS);
                    }
                }

                pos.set(x, LOBBY_Y + LOBBY_HEIGHT, z);
                overworld.setBlock(pos, isCorner ? pillarBlock : glassBlock, FAST_BLOCK_FLAGS);
            }
        }

        lobbyBuilt = true;
    }

    private void removeSkyLobby(ServerLevel overworld, KingdomData.Room room) {
        if (!lobbyBuilt) return;

        int originX = (room.roomId - 1) * Config.roomSpacing;
        int originZ = 0;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -LOBBY_HALF_SIZE; dx <= LOBBY_HALF_SIZE; dx++) {
            for (int dz = -LOBBY_HALF_SIZE; dz <= LOBBY_HALF_SIZE; dz++) {
                int x = originX + dx;
                int z = originZ + dz;
                overworld.getChunk(x >> 4, z >> 4);
                for (int dy = 0; dy <= LOBBY_HEIGHT; dy++) {
                    pos.set(x, LOBBY_Y + dy, z);
                    if (!overworld.getBlockState(pos).isAir()) {
                        overworld.setBlock(pos, air, FAST_BLOCK_FLAGS);
                    }
                }
            }
        }

        lobbyBuilt = false;
    }

    private void sendPlayerToSkyLobby(ServerLevel overworld, ServerPlayer player, KingdomData.Room room) {
        ensureSkyLobbyBuilt(overworld, room);
        playersInLobby.add(player.getUUID());

        int originX = (room.roomId - 1) * Config.roomSpacing;
        double spawnX = originX + 0.5;
        double spawnY = LOBBY_Y + 1.0;
        double spawnZ = 0.5;

        player.resetFallDistance();
        player.teleportTo(overworld, spawnX, spawnY, spawnZ, Set.of(), 0.0f, 0.0f, true);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 80, 1, false, false));
    }

    private void keepPlayerInsideSkyLobby(ServerLevel overworld, ServerPlayer player, KingdomData.Room room) {
        int originX = (room.roomId - 1) * Config.roomSpacing;
        double dx = Math.abs(player.getX() - (originX + 0.5));
        double dz = Math.abs(player.getZ() - 0.5);

        player.resetFallDistance();
        if (player.level() != overworld || player.getY() < LOBBY_Y || player.getY() > LOBBY_Y + LOBBY_HEIGHT
                || dx > LOBBY_HALF_SIZE - 0.5 || dz > LOBBY_HALF_SIZE - 0.5) {
            player.teleportTo(overworld, originX + 0.5, LOBBY_Y + 1.0, 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        }
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 60, 1, false, false));
    }

    private static void sendLobbyCountdownTitle(ServerPlayer player, String title, String subtitle, String actionBar) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(actionBar)));
    }

    public static void applyRoomSetup(ServerPlayer host, int maxPlayers, int[] bannerOrdinals,
                                      boolean[] npcSlots, boolean mapOpen, int kingdomSpacing) {
        applyRoomSetup(host, maxPlayers, bannerOrdinals, null, npcSlots, mapOpen, kingdomSpacing);
    }

    public static void applyRoomSetup(ServerPlayer host, int maxPlayers, int[] bannerOrdinals, int[] deityOrdinals,
                                      boolean[] npcSlots, boolean mapOpen, int kingdomSpacing) {
        KingdomManager manager = get();
        if (manager == null) return;

        int clampedMax = Math.max(1, Math.min(5, maxPlayers));
        int clampedSpacing = Math.max(150, Math.min(1000, kingdomSpacing));
        KingdomData.Room room = manager.getOrCreatePrimaryRoom();
        room.maxPlayers = clampedMax;
        room.mapOpen = mapOpen;
        room.kingdomSpacing = clampedSpacing;
        room.slotThemes.clear();
        room.slotBanners.clear();
        room.slotDeities.clear();
        room.slotNpc.clear();
        for (int i = 0; i < clampedMax; i++) {
            int banner = (bannerOrdinals != null && i < bannerOrdinals.length) ? bannerOrdinals[i] : i;
            int deity = (deityOrdinals != null && i < deityOrdinals.length) ? deityOrdinals[i] : (i % KingdomDeity.values().length);
            boolean isNpc = (i > 0) && (npcSlots != null && i < npcSlots.length && npcSlots[i]);
            room.slotThemes.add(0);
            room.slotBanners.add(banner);
            room.slotDeities.add(deity);
            room.slotNpc.add(isNpc);
        }
        room.configured = true;
        room.centerInitialized = false;
        manager.saveToDisk();

        ServerLevel overworld = host.level().getServer().overworld();
        manager.sendPlayerToSkyLobby(overworld, host, room);

        manager.kingdomBuildQueue.clear();
        manager.kingdomBuildQueue.add(new PendingKingdomBuild(room, 0, host.getUUID(), host.getName().getString()));

        int npcCount = 0;
        for (int slot = 1; slot < clampedMax; slot++) {
            if (room.isSlotNpc(slot)) {
                manager.kingdomBuildQueue.add(new PendingKingdomBuild(room, slot, null, "Reino NPC #" + (slot + 1)));
                npcCount++;
            }
        }

        manager.lobbyStarting = true;
        manager.lobbyCountdownSeconds = LOBBY_COUNTDOWN_SECONDS;
        manager.lobbyTotalToBuild = manager.kingdomBuildQueue.size();
        manager.lobbyBuiltCount = 0;

        host.sendSystemMessage(Component.literal(
                "§6§l[OneKingdown] Sala configurada para " + room.maxPlayers + " reino(s) (" + npcCount + " NPC)!"
        ));
        host.sendSystemMessage(Component.literal(
                "§aCodigo da Sala (envie aos convidados): §e§l" + room.roomCode
        ));
        host.sendSystemMessage(Component.literal(
                "§e[Lobby] Preparando os reinos e estradas... O jogo comecara em instantes!"
        ));

        sendLobbyCountdownTitle(
                host,
                "§6§lPREPARANDO PARTIDA",
                "§eGerando reinos (0/" + manager.lobbyTotalToBuild + ") §7| §a" + manager.lobbyCountdownSeconds + "s",
                "§b[Lobby] Aguarde a construcao dos reinos..."
        );
    }

    private static KingdomTheme detectThemeFromBiome(ServerLevel level, int x, int y, int z) {
        Holder<Biome> biomeHolder = level.getBiome(new BlockPos(x, y, z));
        String biomeName = biomeHolder.getRegisteredName().toLowerCase(Locale.ROOT);
        if (biomeName.contains(":")) {
            biomeName = biomeName.substring(biomeName.indexOf(':') + 1);
        }

        if (biomeName.contains("badlands")) {
            return KingdomTheme.BADLANDS;
        }
        if (biomeName.contains("desert") || biomeName.contains("beach")) {
            return KingdomTheme.DESERT;
        }
        if (biomeName.contains("savanna")) {
            return KingdomTheme.SAVANNA;
        }
        if (biomeName.contains("snow") || biomeName.contains("ice") || biomeName.contains("frozen")
                || biomeName.contains("grove") || biomeName.contains("jagged_peaks") || biomeName.contains("frozen_peaks")) {
            return KingdomTheme.ICE;
        }
        if (biomeName.contains("taiga") || biomeName.contains("old_growth_pine")
                || biomeName.contains("old_growth_spruce") || biomeName.contains("windswept_forest")) {
            return KingdomTheme.TAIGA;
        }
        if (biomeName.contains("jungle") || biomeName.contains("bamboo")) {
            return KingdomTheme.JUNGLE;
        }
        if (biomeName.contains("swamp") || biomeName.contains("mangrove")) {
            return KingdomTheme.SWAMP;
        }
        if (biomeName.contains("basalt") || biomeName.contains("nether") || biomeName.contains("crimson")
                || biomeName.contains("warped") || biomeName.contains("soul_sand") || biomeName.contains("stony_peaks")) {
            return KingdomTheme.VOLCANIC;
        }
        return KingdomTheme.PLAINS;
    }

    private static void ensureRoomFormationInitialized(ServerLevel level, KingdomData.Room room) {
        if (room.centerInitialized) return;

        long startMs = System.currentTimeMillis();
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState randomState = level.getChunkSource().randomState();

        int roomOriginX = (room.roomId - 1) * Config.roomSpacing;
        int roomOriginZ = 0;
        int totalSlots = Math.max(1, room.maxPlayers);
        int radius = room.kingdomSpacing > 0 ? room.kingdomSpacing : DEFAULT_KINGDOM_STEP;

        List<int[]> centerCandidates = new ArrayList<>();
        centerCandidates.add(new int[]{roomOriginX, roomOriginZ});
        for (int searchR = 128; searchR <= 512; searchR += 128) {
            int samples = 6;
            for (int i = 0; i < samples; i++) {
                double a = (2.0 * Math.PI * i) / samples;
                centerCandidates.add(new int[]{
                        roomOriginX + (int) Math.round(Math.cos(a) * searchR),
                        roomOriginZ + (int) Math.round(Math.sin(a) * searchR)
                });
            }
        }

        int angleSteps = 4;
        double sectorAngle = (2.0 * Math.PI) / totalSlots;

        int bestCenterX = roomOriginX;
        int bestCenterZ = roomOriginZ;
        double bestBaseAngle = 0.0;
        int bestPenalty = Integer.MAX_VALUE;

        outer:
        for (int[] center : centerCandidates) {
            int cx = center[0];
            int cz = center[1];

            int centerPenalty = getFastSpotPenalty(level, generator, randomState, cx, cz);
            if (centerPenalty >= bestPenalty) continue;

            for (int step = 0; step < angleSteps; step++) {
                double baseAngle = (sectorAngle * step) / angleSteps;
                int totalPenalty = centerPenalty;

                for (int slot = 0; slot < totalSlots; slot++) {
                    int[] pos = getCircularPoint(cx, cz, slot, totalSlots, radius, baseAngle);
                    int sx = pos[0];
                    int sz = pos[1];

                    int slotPenalty = getFastSpotPenalty(level, generator, randomState, sx, sz);
                    if (slotPenalty < 10000) {
                        slotPenalty += getFastCornersPenalty(level, generator, randomState, sx, sz);
                    }

                    totalPenalty += slotPenalty;
                    if (totalPenalty >= bestPenalty) break;
                }

                if (totalPenalty < bestPenalty) {
                    bestPenalty = totalPenalty;
                    bestCenterX = cx;
                    bestCenterZ = cz;
                    bestBaseAngle = baseAngle;

                    if (bestPenalty == 0) {
                        break outer;
                    }
                }
            }
        }

        room.centerX = bestCenterX;
        room.centerZ = bestCenterZ;
        room.circleBaseAngle = bestBaseAngle;
        room.centerInitialized = true;

        LOGGER.info("Formacao circular da Sala #{} calculada em {}ms (centro={}, {}, penalidade={})",
                room.roomId, System.currentTimeMillis() - startMs, bestCenterX, bestCenterZ, bestPenalty);

        KingdomManager manager = get();
        if (manager != null) {
            manager.saveToDisk();
        }
    }

    private static int getFastCornersPenalty(ServerLevel level, ChunkGenerator generator, RandomState randomState, int x, int z) {
        int penalty = 0;
        int centerY = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        int half = Math.max(12, Config.kingdomSideSize / 2);
        int[][] corners = {
                {x - half, z - half},
                {x + half, z - half},
                {x - half, z + half},
                {x + half, z + half}
        };
        for (int[] c : corners) {
            int surfaceY = generator.getBaseHeight(c[0], c[1], Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
            int oceanFloorY = generator.getBaseHeight(c[0], c[1], Heightmap.Types.OCEAN_FLOOR_WG, level, randomState);
            if (isFastWaterOrOcean(level, c[0], c[1], surfaceY, oceanFloorY)) {
                penalty += 2500;
            } else {
                int diff = Math.abs(surfaceY - centerY);
                if (diff > 6) {
                    penalty += (diff - 6) * 40;
                }
                if (surfaceY > MAX_CORNER_Y) {
                    penalty += (surfaceY - MAX_CORNER_Y) * 15;
                }
            }
        }
        return penalty;
    }

    private static int getFastSpotPenalty(ServerLevel level, ChunkGenerator generator, RandomState randomState, int x, int z) {
        int surfaceY = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
        int oceanFloorY = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, randomState);

        int penalty = 0;
        if (isFastWaterOrOcean(level, x, z, surfaceY, oceanFloorY)) {
            penalty += 10000;
        }
        if (surfaceY > MAX_KINGDOM_Y) {
            penalty += (surfaceY - MAX_KINGDOM_Y) * 15;
        } else if (surfaceY < MIN_KINGDOM_Y) {
            penalty += (MIN_KINGDOM_Y - surfaceY) * 15;
        }
        return penalty;
    }

    private static boolean isFastWaterOrOcean(ServerLevel level, int x, int z, int surfaceY, int oceanFloorY) {
        if (oceanFloorY < SEA_LEVEL_Y || oceanFloorY < surfaceY) {
            return true;
        }
        Holder<Biome> biomeHolder = level.getUncachedNoiseBiome(
                QuartPos.fromBlock(x),
                QuartPos.fromBlock(SEA_LEVEL_Y),
                QuartPos.fromBlock(z)
        );
        String biomeName = biomeHolder.getRegisteredName().toLowerCase(Locale.ROOT);
        return biomeName.contains("ocean") || biomeName.contains("river");
    }

    private static int[] getCircularPoint(int centerX, int centerZ, int slotIndex, int totalSlots, int radius, double baseAngle) {
        int safeRadius = radius > 0 ? radius : DEFAULT_KINGDOM_STEP;
        int count = Math.max(1, totalSlots);
        double angle = baseAngle + (2.0 * Math.PI * slotIndex) / count;
        int x = centerX + (int) Math.round(Math.cos(angle) * safeRadius);
        int z = centerZ + (int) Math.round(Math.sin(angle) * safeRadius);
        return new int[]{x, z};
    }

    public static BlockPos getRoomCenterPos(ServerLevel overworld, KingdomData.Room room) {
        ensureRoomFormationInitialized(overworld, room);
        return new BlockPos(room.centerX, SEA_LEVEL_Y, room.centerZ);
    }

    public List<KingdomData.Kingdom> getKingdomsInRoom(int roomId) {
        return getRoom(roomId).map(r -> r.kingdoms).orElse(List.of());
    }

    private KingdomData.Kingdom createNpcKingdomInRoom(ServerLevel overworld, KingdomData.Room targetRoom, int slotIndex) {
        UUID npcOwnerId = UUID.nameUUIDFromBytes(("onekingdown_npc_" + targetRoom.roomId + "_" + slotIndex).getBytes());
        return createKingdomAtSlot(overworld, targetRoom, slotIndex, npcOwnerId, "Reino NPC #" + (slotIndex + 1));
    }

    private KingdomData.Kingdom createKingdomAtSlot(ServerLevel overworld, KingdomData.Room targetRoom, int slotIndex,
                                                    UUID ownerUuid, String ownerName) {
        for (KingdomData.Kingdom k : targetRoom.kingdoms) {
            if (k.ownerUuid.equals(ownerUuid.toString())) {
                return k;
            }
        }

        ensureRoomFormationInitialized(overworld, targetRoom);

        int radius = targetRoom.kingdomSpacing > 0 ? targetRoom.kingdomSpacing : DEFAULT_KINGDOM_STEP;
        int[] pos = getCircularPoint(
                targetRoom.centerX,
                targetRoom.centerZ,
                slotIndex,
                targetRoom.maxPlayers,
                radius,
                targetRoom.circleBaseAngle
        );
        int centerX = pos[0];
        int centerZ = pos[1];
        int surfaceY = computeBestKingdomSurfaceY(overworld, centerX, centerZ, Config.kingdomSideSize);

        overworld.getChunk(centerX >> 4, centerZ >> 4);
        KingdomTheme detectedTheme = detectThemeFromBiome(overworld, centerX, surfaceY, centerZ);
        int themeOrdinal = detectedTheme.ordinal();
        if (slotIndex < targetRoom.slotThemes.size()) {
            targetRoom.slotThemes.set(slotIndex, themeOrdinal);
        }
        int bannerOrdinal = targetRoom.getBannerForSlot(slotIndex);

        KingdomData.Kingdom kingdom = new KingdomData.Kingdom(
                ownerUuid,
                ownerName,
                targetRoom.roomId,
                slotIndex,
                centerX,
                surfaceY,
                centerZ,
                Config.kingdomSideSize,
                themeOrdinal,
                bannerOrdinal
        );
        kingdom.deityOrdinal = targetRoom.getDeityForSlot(slotIndex);

        BlockPos roomCenter = getRoomCenterPos(overworld, targetRoom);

        targetRoom.kingdoms.add(kingdom);
        CastleStructureBuilder.buildOrUpgradeCastle(overworld, kingdom);
        CastleStructureBuilder.buildDirtRoadToCenter(overworld, kingdom, roomCenter.getX(), roomCenter.getZ());
        KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
        saveToDisk();

        return kingdom;
    }

    private static int computeBestKingdomSurfaceY(ServerLevel level, int centerX, int centerZ, int sideSize) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState randomState = level.getChunkSource().randomState();
        int q = Math.max(12, sideSize / 4);
        int[][] samples = {
                {centerX, centerZ},
                {centerX - q, centerZ},
                {centerX + q, centerZ},
                {centerX, centerZ - q},
                {centerX, centerZ + q}
        };
        int sum = 0;
        for (int[] s : samples) {
            int y = generator.getBaseHeight(s[0], s[1], Heightmap.Types.WORLD_SURFACE_WG, level, randomState);
            sum += Math.max(SEA_LEVEL_Y, y);
        }
        return Math.max(SEA_LEVEL_Y, Math.round((float) sum / samples.length));
    }

    private int findNextFreePlayerSlot(KingdomData.Room room) {
        Set<Integer> usedSlots = new HashSet<>();
        for (KingdomData.Kingdom k : room.kingdoms) {
            usedSlots.add(k.slotIndex);
        }
        for (PendingKingdomBuild pending : kingdomBuildQueue) {
            if (pending.room.roomId == room.roomId) {
                usedSlots.add(pending.slotIndex);
            }
        }
        for (int slot = 0; slot < room.maxPlayers; slot++) {
            if (!room.isSlotNpc(slot) && !usedSlots.contains(slot)) {
                return slot;
            }
        }
        return -1;
    }

    public boolean isMapOpenForPlayer(UUID playerId) {
        String id = playerId.toString();
        for (KingdomData.Room room : state.rooms) {
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (k.ownerUuid.equals(id)) {
                    return room.mapOpen;
                }
            }
        }
        return true;
    }

    public static void joinRoomWithCode(ServerPlayer guest, String enteredCode) {
        KingdomManager manager = get();
        if (manager == null) return;

        String normalized = enteredCode == null ? "" : enteredCode.trim().toUpperCase();
        Optional<KingdomData.Room> roomOpt = manager.state.rooms.stream()
                .filter(r -> r.configured && r.roomCode != null && r.roomCode.equalsIgnoreCase(normalized))
                .findFirst();

        if (roomOpt.isEmpty()) {
            guest.sendSystemMessage(Component.literal("§c[OneKingdown] Codigo invalido! Tente novamente."));
            manager.openRoomSetupForPlayer(guest);
            return;
        }

        KingdomData.Room room = roomOpt.get();
        int freeSlot = manager.findNextFreePlayerSlot(room);
        if (freeSlot < 0) {
            guest.sendSystemMessage(Component.literal("§c[OneKingdown] Esta sala ja esta cheia (" + room.maxPlayers + "/" + room.maxPlayers + ")!"));
            return;
        }

        ServerLevel overworld = guest.level().getServer().overworld();

        if (manager.lobbyStarting) {
            manager.sendPlayerToSkyLobby(overworld, guest, room);
            manager.kingdomBuildQueue.add(new PendingKingdomBuild(room, freeSlot, guest.getUUID(), guest.getName().getString()));
            manager.lobbyTotalToBuild++;
            guest.sendSystemMessage(Component.literal(
                    "§a[Lobby] Voce entrou na Sala #" + room.roomId + " (" + room.roomCode + ")! Aguardando o inicio da partida..."
            ));
            return;
        }

        KingdomData.Kingdom kingdom = manager.createKingdomAtSlot(overworld, room, freeSlot, guest.getUUID(), guest.getName().getString());
        manager.teleportToKingdom(overworld, guest, kingdom);

        String biomeName = CastleStructureBuilder.resolveBiomePalette(
                overworld, kingdom.centerX, kingdom.centerY, kingdom.centerZ, kingdom.sideSize
        ).displayName();
        KingdomDeity deity = kingdom.getDeity();

        guest.sendSystemMessage(Component.literal(
                "§a[OneKingdown] Voce entrou na Sala #" + room.roomId + " (" + room.roomCode + ")!"
        ));
        guest.sendSystemMessage(Component.literal(
                "§7Bioma: §f" + biomeName
                        + " §7| Bandeira: §f" + kingdom.getBannerColor().displayName
                        + " §7| Divindade: " + deity.chatColor + deity.displayName
        ));
    }

    public Optional<KingdomData.Kingdom> getKingdomByPlayer(UUID uuid) {
        String id = uuid.toString();
        for (KingdomData.Room room : state.rooms) {
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (k.ownerUuid.equals(id)) {
                    return Optional.of(k);
                }
            }
        }
        return Optional.empty();
    }

    public Optional<KingdomData.Room> getRoom(int roomId) {
        return state.rooms.stream().filter(r -> r.roomId == roomId).findFirst();
    }

    public Optional<KingdomData.Kingdom> findKingdomAt(BlockPos pos) {
        return findKingdomNear(pos, 0);
    }

    public Optional<KingdomData.Kingdom> findKingdomNear(BlockPos pos, int margin) {
        for (KingdomData.Room room : state.rooms) {
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (pos.getX() >= k.getMinX() - margin && pos.getX() <= k.getMaxX() + margin
                        && pos.getZ() >= k.getMinZ() - margin && pos.getZ() <= k.getMaxZ() + margin) {
                    return Optional.of(k);
                }
            }
        }
        return Optional.empty();
    }

    private KingdomData.Kingdom createKingdomInRoom(ServerLevel overworld, ServerPlayer player, KingdomData.Room targetRoom) {
        Optional<KingdomData.Kingdom> existing = getKingdomByPlayer(player.getUUID());
        if (existing.isPresent()) {
            return existing.get();
        }

        int slotIndex = targetRoom.kingdoms.size();
        return createKingdomAtSlot(overworld, targetRoom, slotIndex, player.getUUID(), player.getName().getString());
    }

    public KingdomData.Kingdom getOrCreateKingdom(ServerLevel overworld, ServerPlayer player) {
        Optional<KingdomData.Kingdom> existing = getKingdomByPlayer(player.getUUID());
        if (existing.isPresent()) {
            return existing.get();
        }

        KingdomData.Room targetRoom = state.rooms.stream()
                .filter(KingdomData.Room::hasSpace)
                .findFirst()
                .orElseGet(() -> {
                    KingdomData.Room newRoom = new KingdomData.Room(
                            state.nextRoomId++,
                            Math.min(5, Math.max(1, Config.maxPlayersPerRoom)),
                            generateRoomCode()
                    );
                    state.rooms.add(newRoom);
                    LOGGER.info("Nova sala criada: Sala #{} ({})", newRoom.roomId, newRoom.roomCode);
                    return newRoom;
                });

        return createKingdomInRoom(overworld, player, targetRoom);
    }

    public void addXpAndCheckUpgrade(ServerLevel overworld, ServerPlayer player, int amount) {
        KingdomData.Kingdom kingdom = getOrCreateKingdom(overworld, player);
        int previousLevel = kingdom.level;
        boolean upgraded = kingdom.addXp(amount, Config.xpPerLevel);
        saveToDisk();

        player.sendSystemMessage(Component.literal(
                "§a[OneKingdown] +" + amount + " XP! Nivel atual: " + kingdom.level
                        + " (" + kingdom.xp + "/" + Config.xpPerLevel + " XP)"
        ));

        if (kingdom.level > previousLevel && !upgraded) {
            player.sendSystemMessage(Component.literal("§e[OneKingdown] Seu reino subiu para o Nivel " + kingdom.level + "!"));
        }

        BlockPos invasionOrigin = getRoom(kingdom.roomId)
                .map(r -> getRoomCenterPos(overworld, r))
                .orElse(new BlockPos(kingdom.centerX, kingdom.centerY, kingdom.centerZ));

        if (previousLevel < 7 && kingdom.level >= 7) {
            InvasionManager.onKingdomLevelReached(overworld, invasionOrigin, 7);
        }

        if (previousLevel < 12 && kingdom.level >= 12) {
            InvasionManager.onKingdomLevelReached(overworld, invasionOrigin, 12);
        }

        if (upgraded) {
            KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);

            KingdomDeity deity = kingdom.getDeity();
            String unlockedPower = deity.getEraDescription(kingdom.currentTier);

            player.sendSystemMessage(Component.literal(
                    "§6§l[OneKingdown] EVOLUCAO! Seu reino alcancou a Era " + kingdom.currentTier
                            + "! §7(Evolua suas estruturas falando com os Mestres ou Construtor)"
            ));
            player.sendSystemMessage(Component.literal(
                    deity.chatColor + "§l[Bênção de " + deity.displayName + "] §f" + unlockedPower
            ));

            PacketDistributor.sendToPlayer(player, KingDialoguePayload.of(
                    KingDialoguePose.NORMAL,
                    "Era " + kingdom.currentTier + " — " + deity.displayName,
                    unlockedPower,
                    120
            ));

            InvasionManager.onCastleTierReached(
                    overworld,
                    invasionOrigin,
                    kingdom.currentTier
            );
        }

        sendHudSnapshot(overworld, player, kingdom, false);
    }

    public void onServerTick(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        HealthBarHelper.tickSmoothBarPositions(overworld);

        productionTickCounter++;
        hudTickCounter++;

        int intervalTicks = Config.productionIntervalSeconds * 20;
        boolean runProduction = productionTickCounter >= intervalTicks;
        if (runProduction) {
            productionTickCounter = 0;
        }

        boolean runHudUpdate = hudTickCounter >= 20;
        if (runHudUpdate) {
            hudTickCounter = 0;
        }

        if (!runProduction && !runHudUpdate) return;

        if (runHudUpdate) {
            KingdomData.Room primaryRoom = getOrCreatePrimaryRoom();

            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (playersInLobby.contains(player.getUUID())) {
                    keepPlayerInsideSkyLobby(overworld, player, primaryRoom);
                    if (!lobbyStarting) {
                        player.connection.send(new ClientboundSetActionBarTextPacket(
                                Component.literal("§e[Lobby] Aguardando configuracao da sala...")
                        ));
                    }
                }
            }

            if (!kingdomBuildQueue.isEmpty()) {
                PendingKingdomBuild next = kingdomBuildQueue.poll();
                if (next != null) {
                    if (next.playerUuid() == null) {
                        createNpcKingdomInRoom(overworld, next.room(), next.slotIndex());
                    } else {
                        createKingdomAtSlot(overworld, next.room(), next.slotIndex(), next.playerUuid(), next.ownerName());
                    }
                    lobbyBuiltCount++;
                }
            }

            if (lobbyStarting) {
                int displaySeconds = Math.max(1, lobbyCountdownSeconds);
                String subtitle = "§eReinos prontos: §f" + lobbyBuiltCount + "/" + lobbyTotalToBuild
                        + " §7| §aIniciando em " + displaySeconds + "s";
                String actionBar = kingdomBuildQueue.isEmpty()
                        ? "§a[Lobby] Reinos prontos! Comecando em §e" + displaySeconds + "s§a..."
                        : "§b[Lobby] Gerando reinos e estradas... (" + lobbyBuiltCount + "/" + lobbyTotalToBuild + ")";

                for (UUID uuid : playersInLobby) {
                    ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                    if (p != null) {
                        sendLobbyCountdownTitle(p, "§6§lO JOGO VAI COMECAR!", subtitle, actionBar);
                    }
                }

                if (lobbyCountdownSeconds > 0) {
                    lobbyCountdownSeconds--;
                }

                if (kingdomBuildQueue.isEmpty() && lobbyCountdownSeconds <= 0) {
                    lobbyStarting = false;
                    List<UUID> releasing = List.copyOf(playersInLobby);
                    playersInLobby.clear();

                    for (UUID uuid : releasing) {
                        ServerPlayer p = server.getPlayerList().getPlayer(uuid);
                        if (p == null) continue;
                        p.removeEffect(MobEffects.RESISTANCE);
                        getKingdomByPlayer(uuid).ifPresent(k -> {
                            teleportToKingdom(overworld, p, k);
                            String biomeName = CastleStructureBuilder.resolveBiomePalette(
                                    overworld, k.centerX, k.centerY, k.centerZ, k.sideSize
                            ).displayName();
                            KingdomDeity deity = k.getDeity();
                            sendLobbyCountdownTitle(
                                    p,
                                    "§a§lO JOGO COMECOU!",
                                    "§fBioma: §e" + biomeName + " §7| " + deity.chatColor + deity.displayName,
                                    "§aPartida iniciada! Use /reino divindade para ver os poderes."
                            );
                            PacketDistributor.sendToPlayer(p, KingDialoguePayload.of(
                                    KingDialoguePose.NORMAL,
                                    "Sob a bênção de " + deity.displayName,
                                    "Nosso reino foi erguido em " + biomeName + ". " + deity.era1Desc,
                                    120
                            ));
                            p.sendSystemMessage(Component.literal(
                                    "§a§l[OneKingdown] O jogo comecou! Bioma: §f" + biomeName
                                            + " §7| Divindade: " + deity.chatColor + deity.displayName
                                            + " §7(" + deity.domain + ")"
                            ));
                        });
                    }

                    removeSkyLobby(overworld, primaryRoom);
                }
            }
        }

        if (!lobbyStarting) {
            boolean runNpcProgress = false;
            if (runHudUpdate) {
                npcProgressSeconds++;
                if (npcProgressSeconds >= NPC_PROGRESS_INTERVAL_SECONDS) {
                    npcProgressSeconds = 0;
                    runNpcProgress = true;
                }
            }

            for (KingdomData.Room room : state.rooms) {
                for (KingdomData.Kingdom kingdom : room.kingdoms) {
                    if (isNpcKingdom(room, kingdom)) {
                        if (runProduction) {
                            KingdomNpcManager.produceKingdomResources(overworld, kingdom);
                        }
                        if (runHudUpdate) {
                            StructureHealthManager.syncStructureHealthBars(overworld, kingdom);
                            HealthBarHelper.tickKingdomHealthBars(overworld, kingdom);
                        }
                        if (runNpcProgress) {
                            tickNpcKingdomProgression(overworld, server, kingdom);
                        }
                        if (runHudUpdate) {
                            StructureHealthManager.tickBuilderRepair(overworld, kingdom);
                            StructureHealthManager.syncStructureHealthBars(overworld, kingdom);
                            HealthBarHelper.tickKingdomHealthBars(overworld, kingdom);
                        }
                        continue;
                    }

                    ServerPlayer owner = server.getPlayerList().getPlayer(UUID.fromString(kingdom.ownerUuid));
                    if (owner != null && !playersInLobby.contains(owner.getUUID())) {
                        if (runProduction) {
                            KingdomNpcManager.produceKingdomResources(overworld, kingdom);
                        }
                        if (runHudUpdate) {
                            Long graceUntil = loginSyncGraceUntil.get(owner.getUUID());
                            if (graceUntil != null) {
                                if (overworld.getGameTime() >= graceUntil
                                        && KingdomNpcManager.areAllKingdomChunksLoaded(overworld, kingdom)) {
                                    loginSyncGraceUntil.remove(owner.getUUID());
                                    KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
                                    sendHudSnapshot(overworld, owner, kingdom, true);
                                } else {
                                    sendHudSnapshot(overworld, owner, kingdom, false);
                                }
                            } else {
                                sendHudSnapshot(overworld, owner, kingdom, true);
                            }
                            KingdomNpcManager.tickTroopOrders(overworld, kingdom, owner);
                            DeityPowerManager.tickKingdomDeity(overworld, kingdom, owner);
                            StructureHealthManager.tickBuilderRepair(overworld, kingdom);
                            StructureHealthManager.syncStructureHealthBars(overworld, kingdom);
                            HealthBarHelper.tickKingdomHealthBars(overworld, kingdom);
                            syncPlayerAudioMode(owner);
                        }
                    }
                }
            }

            if (runHudUpdate) {
                NpcKingdomWarManager.tick(overworld, server, state.rooms);
            }
        }
    }

    private static boolean isNpcKingdom(KingdomData.Room room, KingdomData.Kingdom kingdom) {
        return room.isSlotNpc(kingdom.slotIndex)
                || (kingdom.ownerName != null && kingdom.ownerName.startsWith("Reino NPC"));
    }

    private void tickNpcKingdomProgression(ServerLevel overworld, MinecraftServer server, KingdomData.Kingdom kingdom) {
        boolean upgraded = kingdom.addXp(NPC_XP_PER_CYCLE, Config.xpPerLevel);

        int targetGuards = 2 + (kingdom.currentTier * 2);
        boolean recruited = false;
        if (kingdom.guardsCount < targetGuards && kingdom.getTotalCitizens() < kingdom.getMaxCitizens()) {
            kingdom.guardsCount++;
            recruited = true;
        }

        if (upgraded) {
            CastleStructureBuilder.buildOrUpgradeCastle(overworld, kingdom);
            KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);

            String msg = "§6[OneKingdown] §e" + kingdom.ownerName
                    + " §favançou para a §6§lEra " + kingdom.currentTier + "§f!";
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                player.sendSystemMessage(Component.literal(msg));
            }
        } else if (recruited) {
            KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
        }

        saveToDisk();
    }

    public void sendHudSnapshot(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        sendHudSnapshot(overworld, player, kingdom, true);
    }

    public void sendHudSnapshot(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom, boolean allowReconcile) {
        if (allowReconcile && KingdomNpcManager.reconcileLiveNpcCounts(overworld, kingdom)) {
            saveToDisk();
        }

        int ores = 0;
        int wood = 0;
        int food = 0;

        int minChunkX = kingdom.getMinX() >> 4;
        int maxChunkX = kingdom.getMaxX() >> 4;
        int minChunkZ = kingdom.getMinZ() >> 4;
        int maxChunkZ = kingdom.getMaxZ() >> 4;

        for (int cx = minChunkX; cx <= maxChunkX; cx++) {
            for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
                if (!overworld.hasChunk(cx, cz)) continue;
                var chunk = overworld.getChunk(cx, cz);
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    BlockPos pos = be.getBlockPos();
                    if (!kingdom.contains(pos) || pos.getY() < kingdom.centerY - 24 || pos.getY() > kingdom.centerY + 40) {
                        continue;
                    }
                    if (be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity container) {
                        for (int i = 0; i < container.getContainerSize(); i++) {
                            ItemStack stack = container.getItem(i);
                            if (stack.isEmpty()) continue;

                            Item item = stack.getItem();
                            String path = BuiltInRegistries.ITEM.getKey(item).getPath();

                            if (isOreOrMetal(item, path)) {
                                ores += stack.getCount();
                            } else if (isWoodItem(item, path)) {
                                wood += stack.getCount();
                            } else if (isFoodItem(item, path)) {
                                food += stack.getCount();
                            }
                        }
                    }
                }
            }
        }

        AABB territoryBox = new AABB(
                kingdom.getMinX(), kingdom.centerY - 10, kingdom.getMinZ(),
                kingdom.getMaxX() + 1, kingdom.centerY + 35, kingdom.getMaxZ() + 1
        );
        int animals = overworld.getEntitiesOfClass(Animal.class, territoryBox).size();
        int monsters = overworld.getEntitiesOfClass(Monster.class, territoryBox).size();

        List<KingdomHudPayload.RankingEntry> rankings = new ArrayList<>();
        for (KingdomData.Kingdom k : getKingdomsInRoom(kingdom.roomId)) {
            int score = computeKingdomScore(k);
            boolean isSelf = k.ownerUuid.equals(player.getUUID().toString());
            rankings.add(new KingdomHudPayload.RankingEntry(
                    k.ownerName != null ? k.ownerName : "Reino",
                    k.currentTier,
                    k.level,
                    score,
                    isSelf
            ));
        }
        rankings.sort((a, b) -> {
            int cmp = Integer.compare(b.score(), a.score());
            if (cmp != 0) return cmp;
            cmp = Integer.compare(b.tier(), a.tier());
            return cmp != 0 ? cmp : Integer.compare(b.level(), a.level());
        });

        KingdomHudPayload payload = new KingdomHudPayload(
                ores,
                wood,
                food,
                kingdom.guardsCount,
                kingdom.minersCount,
                kingdom.farmersCount,
                kingdom.lumberjacksCount,
                kingdom.buildersCount,
                animals,
                monsters,
                kingdom.level,
                kingdom.currentTier,
                kingdom.getTotalCitizens(),
                kingdom.getMaxCitizens(),
                kingdom.deityOrdinal,
                rankings
        );

        PacketDistributor.sendToPlayer(player, payload);
    }

    private static int computeKingdomScore(KingdomData.Kingdom k) {
        return (k.currentTier * 500)
                + (k.level * 100)
                + (k.getTotalCitizens() * 15)
                + (k.guardsCount * 25);
    }

    private static boolean isOreOrMetal(Item item, String path) {
        if (item == Items.COAL || item == Items.CHARCOAL || path.contains("coal")) {
            return false;
        }
        return item == Items.COBBLESTONE
                || item == Items.IRON_INGOT || item == Items.GOLD_INGOT || item == Items.COPPER_INGOT
                || item == Items.DIAMOND || item == Items.EMERALD || item == Items.REDSTONE || item == Items.LAPIS_LAZULI
                || path.contains("_ore") || path.startsWith("raw_") || path.endsWith("_ingot");
    }

    private static boolean isWoodItem(Item item, String path) {
        return item == Items.STICK
                || path.endsWith("_log") || path.endsWith("_wood")
                || path.endsWith("_planks") || path.endsWith("_stem");
    }

    private static boolean isFoodItem(Item item, String path) {
        return item == Items.BREAD || item == Items.WHEAT || item == Items.APPLE || item == Items.GOLDEN_APPLE
                || item == Items.CARROT || item == Items.POTATO || item == Items.BAKED_POTATO || item == Items.MELON_SLICE
                || path.startsWith("cooked_") || item == Items.BEEF || item == Items.PORKCHOP
                || item == Items.CHICKEN || item == Items.MUTTON || item == Items.COD || item == Items.SALMON;
    }

    public void teleportToKingdom(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
        playersInLobby.remove(player.getUUID());
        player.resetFallDistance();
        player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0, false, false));
        player.teleportTo(
                overworld,
                kingdom.centerX + 0.5,
                kingdom.centerY + 1.0,
                kingdom.centerZ + 2.5,
                Set.of(),
                180.0f,
                0.0f,
                true
        );
        sendHudSnapshot(overworld, player, kingdom, false);
    }

    public void onGuardDied(ServerLevel overworld, UUID ownerUuid) {
        onCitizenDied(overworld, ownerUuid, KingdomNpcManager.ROLE_GUARD_UNIT);
    }

    public void onCitizenDied(ServerLevel overworld, UUID ownerUuid, String role) {
        getKingdomByPlayer(ownerUuid).ifPresent(kingdom -> {
            boolean changed = switch (role) {
                case KingdomNpcManager.ROLE_GUARD_UNIT -> {
                    if (kingdom.guardsCount > 0) {
                        kingdom.guardsCount--;
                        yield true;
                    }
                    yield false;
                }
                case KingdomNpcManager.ROLE_MINER_UNIT -> {
                    if (kingdom.minersCount > 0) {
                        kingdom.minersCount--;
                        yield true;
                    }
                    yield false;
                }
                case KingdomNpcManager.ROLE_FARMER_UNIT -> {
                    if (kingdom.farmersCount > 0) {
                        kingdom.farmersCount--;
                        yield true;
                    }
                    yield false;
                }
                case KingdomNpcManager.ROLE_LUMBERJACK_UNIT -> {
                    if (kingdom.lumberjacksCount > 0) {
                        kingdom.lumberjacksCount--;
                        yield true;
                    }
                    yield false;
                }
                case KingdomNpcManager.ROLE_CLERIC_UNIT -> {
                    if (kingdom.clericsCount > 0) {
                        kingdom.clericsCount--;
                        yield true;
                    }
                    yield false;
                }
                default -> false;
            };

            if (changed) {
                saveToDisk();
                ServerPlayer owner = overworld.getServer().getPlayerList().getPlayer(ownerUuid);
                if (owner != null) {
                    sendHudSnapshot(overworld, owner, kingdom, false);
                }
            }
        });
    }
}
