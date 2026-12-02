package grouponekingdown.onekingdown.kingdom;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.logging.LogUtils;
import grouponekingdown.onekingdown.Config;
import grouponekingdown.onekingdown.invasion.InvasionManager;
import grouponekingdown.onekingdown.network.OpenRoomSetupPayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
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
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Queue;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public class KingdomManager {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Random RANDOM = new Random();

    // Raio padrao do circulo de reinos ao redor do centro de invasao (Pequeno = 300, Medio = 600, Grande = 1000)
    private static final int DEFAULT_KINGDOM_STEP = 300;

    // Limites de altitude para impedir reinos em picos/montanhas muito altos ou no fundo do mar
    private static final int MIN_KINGDOM_Y = 63;
    private static final int MAX_KINGDOM_Y = 95;

    // Configuracoes do Lobby aereo de espera
    private static final int LOBBY_Y = 220;
    private static final int LOBBY_HALF_SIZE = 7;
    private static final int LOBBY_HEIGHT = 5;
    private static final int LOBBY_COUNTDOWN_SECONDS = 5;
    private static final int FAST_BLOCK_FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private static KingdomManager instance;

    private record PendingKingdomBuild(
            KingdomData.Room room,
            int slotIndex,
            UUID playerUuid, // null quando for reino NPC
            String ownerName
    ) {}

    private final Path saveFile;
    private KingdomData.WorldState state;
    private int productionTickCounter = 0;
    private int hudTickCounter = 0;

    private final Queue<PendingKingdomBuild> kingdomBuildQueue = new ArrayDeque<>();
    private final Set<UUID> playersInLobby = new HashSet<>();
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

        // Coloca o jogador no Lobby aereo enquanto configura ou aguarda a sala iniciar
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

                // Piso do lobby
                pos.set(x, LOBBY_Y, z);
                if (isEdge) {
                    overworld.setBlock(pos, wallBorder, FAST_BLOCK_FLAGS);
                } else if (isCrossLight) {
                    overworld.setBlock(pos, lightBlock, FAST_BLOCK_FLAGS);
                } else {
                    overworld.setBlock(pos, floorCenter, FAST_BLOCK_FLAGS);
                }

                // Paredes de vidro e pilares nos cantos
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

                // Teto de vidro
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

        player.teleportTo(overworld, spawnX, spawnY, spawnZ, Set.of(), 0.0f, 0.0f, true);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 60, 1, false, false));
    }

    private void keepPlayerInsideSkyLobby(ServerLevel overworld, ServerPlayer player, KingdomData.Room room) {
        int originX = (room.roomId - 1) * Config.roomSpacing;
        double dx = Math.abs(player.getX() - (originX + 0.5));
        double dz = Math.abs(player.getZ() - 0.5);

        if (player.level() != overworld || player.getY() < LOBBY_Y || player.getY() > LOBBY_Y + LOBBY_HEIGHT
                || dx > LOBBY_HALF_SIZE - 0.5 || dz > LOBBY_HALF_SIZE - 0.5) {
            player.teleportTo(overworld, originX + 0.5, LOBBY_Y + 1.0, 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
        }
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 40, 4, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.SATURATION, 40, 1, false, false));
    }

    private static void sendLobbyCountdownTitle(ServerPlayer player, String title, String subtitle, String actionBar) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal(title)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal(subtitle)));
        player.connection.send(new ClientboundSetActionBarTextPacket(Component.literal(actionBar)));
    }

    public static void applyRoomSetup(ServerPlayer host, int maxPlayers, int[] bannerOrdinals,
                                      boolean[] npcSlots, boolean mapOpen, int kingdomSpacing) {
        applyRoomSetup(host, maxPlayers, null, bannerOrdinals, npcSlots, mapOpen, kingdomSpacing);
    }

    public static void applyRoomSetup(ServerPlayer host, int maxPlayers, int[] themeOrdinals, int[] bannerOrdinals,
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
        room.slotNpc.clear();
        for (int i = 0; i < clampedMax; i++) {
            int banner = (bannerOrdinals != null && i < bannerOrdinals.length) ? bannerOrdinals[i] : i;
            boolean isNpc = (i > 0) && (npcSlots != null && i < npcSlots.length && npcSlots[i]);
            room.slotThemes.add(0);
            room.slotBanners.add(banner);
            room.slotNpc.add(isNpc);
        }
        room.configured = true;
        manager.saveToDisk();

        ServerLevel overworld = host.level().getServer().overworld();
        manager.sendPlayerToSkyLobby(overworld, host, room);

        // Enfileira geracao do reino do Host e de todos os reinos NPC enquanto os jogadores aguardam no Lobby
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

    /**
     * Detecta o tema de terreno da cidade automaticamente a partir do bioma natural do mundo naquela posicao.
     */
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

    /**
     * Encontra uma posicao em terra firme (fora do mar/agua) com altura entre MIN_KINGDOM_Y e MAX_KINGDOM_Y.
     */
    private static BlockPos findSuitableKingdomGround(ServerLevel level, int targetX, int targetZ) {
        level.getChunk(targetX >> 4, targetZ >> 4);
        int initialY = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, targetX, targetZ);
        if (isValidKingdomLand(level, targetX, initialY, targetZ)) {
            return new BlockPos(targetX, initialY, targetZ);
        }

        int bestX = targetX;
        int bestZ = targetZ;
        int bestY = initialY;
        int bestPenalty = getSpotPenalty(level, targetX, initialY, targetZ);

        int radius = 16;
        while (radius <= 640) {
            int samples = radius <= 128 ? 16 : 24;
            for (int i = 0; i < samples; i++) {
                double angle = (2.0 * Math.PI * i) / samples;
                int cx = targetX + (int) Math.round(Math.cos(angle) * radius);
                int cz = targetZ + (int) Math.round(Math.sin(angle) * radius);

                level.getChunk(cx >> 4, cz >> 4);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz);

                if (isValidKingdomLand(level, cx, y, cz)) {
                    return new BlockPos(cx, y, cz);
                }

                int penalty = getSpotPenalty(level, cx, y, cz);
                if (penalty < bestPenalty) {
                    bestPenalty = penalty;
                    bestX = cx;
                    bestZ = cz;
                    bestY = y;
                }
            }
            radius += (radius < 128) ? 16 : 32;
        }

        int clampedY = Math.max(MIN_KINGDOM_Y, Math.min(bestY, MAX_KINGDOM_Y + 10));
        return new BlockPos(bestX, clampedY, bestZ);
    }

    private static boolean isValidKingdomLand(ServerLevel level, int x, int y, int z) {
        if (y < MIN_KINGDOM_Y || y > MAX_KINGDOM_Y) {
            return false;
        }
        if (isSeaOrWaterAt(level, x, y, z)) {
            return false;
        }

        int half = Math.max(12, Config.kingdomSideSize / 2);
        int[][] corners = {
                {x - half, z - half},
                {x + half, z - half},
                {x - half, z + half},
                {x + half, z + half}
        };
        for (int[] c : corners) {
            level.getChunk(c[0] >> 4, c[1] >> 4);
            int cy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c[0], c[1]);
            if (isSeaOrWaterAt(level, c[0], cy, c[1])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isSeaOrWaterAt(ServerLevel level, int x, int y, int z) {
        BlockPos surfacePos = new BlockPos(x, y - 1, z);
        if (!level.getFluidState(surfacePos).isEmpty() || !level.getFluidState(surfacePos.above()).isEmpty()) {
            return true;
        }
        Holder<Biome> biomeHolder = level.getBiome(surfacePos);
        String biomeName = biomeHolder.getRegisteredName().toLowerCase(Locale.ROOT);
        return biomeName.contains("ocean");
    }

    private static int getSpotPenalty(ServerLevel level, int x, int y, int z) {
        int penalty = 0;
        if (isSeaOrWaterAt(level, x, y, z)) {
            penalty += 10000;
        }
        if (y > MAX_KINGDOM_Y) {
            penalty += (y - MAX_KINGDOM_Y) * 2;
        } else if (y < MIN_KINGDOM_Y) {
            penalty += (MIN_KINGDOM_Y - y);
        }
        return penalty;
    }

    /**
     * Retorna o ponto central da sala onde fica o nucleo das invasoes e o encontro das estradas.
     */
    public static BlockPos getRoomCenterPos(ServerLevel overworld, KingdomData.Room room) {
        int roomOriginX = (room.roomId - 1) * Config.roomSpacing;
        int roomOriginZ = 0;
        return findSuitableKingdomGround(overworld, roomOriginX, roomOriginZ);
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
                KingdomNpcManager.syncKingdomNpcs(overworld, k);
                return k;
            }
        }

        int roomOriginX = (targetRoom.roomId - 1) * Config.roomSpacing;
        int roomOriginZ = 0;

        int[] offset = getCircularSlotOffset(slotIndex, targetRoom.maxPlayers, targetRoom.kingdomSpacing);
        BlockPos groundPos = findSuitableKingdomGround(overworld, roomOriginX + offset[0], roomOriginZ + offset[1]);
        int centerX = groundPos.getX();
        int surfaceY = groundPos.getY();
        int centerZ = groundPos.getZ();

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

        BlockPos roomCenter = getRoomCenterPos(overworld, targetRoom);

        targetRoom.kingdoms.add(kingdom);
        CastleStructureBuilder.buildOrUpgradeCastle(overworld, kingdom);
        CastleStructureBuilder.buildDirtRoadToCenter(overworld, kingdom, roomCenter.getX(), roomCenter.getZ());
        KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
        saveToDisk();

        return kingdom;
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

        // Se a sala ainda esta na contagem regressiva do Lobby, enfileira o reino e mantem o convidado no Lobby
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

        guest.sendSystemMessage(Component.literal(
                "§a[OneKingdown] Voce entrou na Sala #" + room.roomId + " (" + room.roomCode + ")!"
        ));
        guest.sendSystemMessage(Component.literal(
                "§7Seu reino (bioma local): §f" + kingdom.getTheme().displayName
                        + " §7| Bandeira: §f" + kingdom.getBannerColor().displayName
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
        for (KingdomData.Room room : state.rooms) {
            for (KingdomData.Kingdom k : room.kingdoms) {
                if (k.contains(pos)) {
                    return Optional.of(k);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * Distribui todos os reinos em circunferencia ao redor do ponto central (0, 0) da sala.
     */
    private static int[] getCircularSlotOffset(int slotIndex, int totalSlots, int radius) {
        int safeRadius = radius > 0 ? radius : DEFAULT_KINGDOM_STEP;
        int count = Math.max(1, totalSlots);
        double angle = (2.0 * Math.PI * slotIndex) / count;
        int x = (int) Math.round(Math.cos(angle) * safeRadius);
        int z = (int) Math.round(Math.sin(angle) * safeRadius);
        return new int[]{x, z};
    }

    private KingdomData.Kingdom createKingdomInRoom(ServerLevel overworld, ServerPlayer player, KingdomData.Room targetRoom) {
        Optional<KingdomData.Kingdom> existing = getKingdomByPlayer(player.getUUID());
        if (existing.isPresent()) {
            KingdomNpcManager.syncKingdomNpcs(overworld, existing.get());
            return existing.get();
        }

        int slotIndex = targetRoom.kingdoms.size();
        return createKingdomAtSlot(overworld, targetRoom, slotIndex, player.getUUID(), player.getName().getString());
    }

    public KingdomData.Kingdom getOrCreateKingdom(ServerLevel overworld, ServerPlayer player) {
        Optional<KingdomData.Kingdom> existing = getKingdomByPlayer(player.getUUID());
        if (existing.isPresent()) {
            KingdomNpcManager.syncKingdomNpcs(overworld, existing.get());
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

        if (upgraded) {
            CastleStructureBuilder.buildOrUpgradeCastle(overworld, kingdom);
            KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
            player.sendSystemMessage(Component.literal(
                    "§6§l[OneKingdown] EVOLUCAO! Castelo e construcoes atualizados para o Tier " + kingdom.currentTier + "!"
            ));

            BlockPos invasionOrigin = getRoom(kingdom.roomId)
                    .map(r -> getRoomCenterPos(overworld, r))
                    .orElse(new BlockPos(kingdom.centerX, kingdom.centerY, kingdom.centerZ));

            InvasionManager.onCastleTierReached(
                    overworld,
                    invasionOrigin,
                    kingdom.currentTier
            );
        }

        sendHudSnapshot(overworld, player, kingdom);
    }

    public void onServerTick(MinecraftServer server) {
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

        ServerLevel overworld = server.overworld();

        if (runHudUpdate) {
            KingdomData.Room primaryRoom = getOrCreatePrimaryRoom();

            // 1. Mantem jogadores sem reino (ou aguardando inicio) seguros dentro do Lobby aereo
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

            // 2. Constroi 1 reino da fila por segundo sem travar o jogo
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

            // 3. Atualiza o timer regressivo do Lobby e inicia a partida quando tudo estiver pronto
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
                            sendLobbyCountdownTitle(
                                    p,
                                    "§a§lO JOGO COMECOU!",
                                    "§fBioma: §e" + k.getTheme().displayName + " §7| §fProteja seu Rei!",
                                    "§aPartida iniciada! Boa sorte, General!"
                            );
                            p.sendSystemMessage(Component.literal(
                                    "§a§l[OneKingdown] O jogo comecou! Seu reino nasceu em: §f" + k.getTheme().displayName
                            ));
                        });
                    }

                    removeSkyLobby(overworld, primaryRoom);
                }
            }
        }

        // 4. Producao de recursos, HUD e ordens de tropa para reinos ja ativos
        if (!lobbyStarting) {
            for (KingdomData.Room room : state.rooms) {
                for (KingdomData.Kingdom kingdom : room.kingdoms) {
                    ServerPlayer owner = server.getPlayerList().getPlayer(UUID.fromString(kingdom.ownerUuid));
                    if (owner != null && !playersInLobby.contains(owner.getUUID())) {
                        if (runProduction) {
                            KingdomNpcManager.produceKingdomResources(overworld, kingdom);
                        }
                        if (runHudUpdate) {
                            sendHudSnapshot(overworld, owner, kingdom);
                            KingdomNpcManager.tickTroopOrders(overworld, kingdom, owner);
                        }
                    }
                }
            }
        }
    }

    public void sendHudSnapshot(ServerLevel overworld, ServerPlayer player, KingdomData.Kingdom kingdom) {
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
                    if (!kingdom.contains(pos) || pos.getY() < kingdom.centerY - 2 || pos.getY() > kingdom.centerY + 30) {
                        continue;
                    }
                    if (be instanceof Container container) {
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

        KingdomHudPayload payload = new KingdomHudPayload(
                ores,
                wood,
                food,
                kingdom.guardsCount,
                kingdom.minersCount,
                kingdom.farmersCount,
                animals,
                monsters,
                kingdom.level,
                kingdom.currentTier
        );
        PacketDistributor.sendToPlayer(player, payload);
    }

    private static boolean isOreOrMetal(Item item, String path) {
        return item == Items.COAL || item == Items.CHARCOAL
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
        KingdomNpcManager.syncKingdomNpcs(overworld, kingdom);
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
        sendHudSnapshot(overworld, player, kingdom);
    }
}