package grouponekingdown.onekingdown.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import grouponekingdown.onekingdown.client.map.WorldMapCache;
import grouponekingdown.onekingdown.network.OpenMapPayload;
import grouponekingdown.onekingdown.network.RequestMapPayload;
import grouponekingdown.onekingdown.npc.KingdomGuardEntity;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.List;

public final class KingdomMinimapOverlay {

    public static final KeyMapping TOGGLE_MAP_KEY = new KeyMapping(
            "key.onekingdown.open_map",
            InputConstants.KEY_M,
            KeyMapping.Category.MISC
    );

    public static final KeyMapping FULLSCREEN_MAP_KEY = new KeyMapping(
            "key.onekingdown.fullscreen_map",
            InputConstants.KEY_J,
            KeyMapping.Category.MISC
    );

    public static final KeyMapping ZOOM_MAP_KEY = new KeyMapping(
            "key.onekingdown.zoom_map",
            InputConstants.KEY_Z,
            KeyMapping.Category.MISC
    );

    private record ZoomPreset(String label, int cellPx, int blocksPerCell) {
        float scale() {
            return (float) cellPx / blocksPerCell;
        }
    }

    private static final int MARGIN = 6;
    private static final int MAP_SIZE = 84;
    private static final int SYNC_INTERVAL_TICKS = 100;

    private static final ZoomPreset[] ZOOM_PRESETS = {
            new ZoomPreset("0.25x", 2, 4), // mais afastado (ver mais area)
            new ZoomPreset("0.5x",  2, 2), // medio-afastado
            new ZoomPreset("1x",    2, 1), // padrao anterior
            new ZoomPreset("2x",    3, 1)  // aproximado
    };
    private static int zoomIndex = 0; // inicia em zoom out (0.25x)

    private static boolean visible = true;
    private static int syncTicks = 0;
    private static volatile OpenMapPayload mapData = null;

    private KingdomMinimapOverlay() {}

    public static void updateData(OpenMapPayload data) {
        boolean kingdomChanged = (mapData == null && data != null)
                || (mapData != null && data != null
                && (mapData.castleX() != data.castleX() || mapData.castleZ() != data.castleZ()));
        mapData = data;
        if (kingdomChanged) {
            WorldMapCache.clear();
        }
    }

    public static OpenMapPayload getMapData() {
        return mapData;
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_MAP_KEY);
        event.register(FULLSCREEN_MAP_KEY);
        event.register(ZOOM_MAP_KEY);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            mapData = null;
            syncTicks = 0;
            return;
        }

        while (TOGGLE_MAP_KEY.consumeClick()) {
            visible = !visible;
            if (visible) {
                ClientPacketDistributor.sendToServer(new RequestMapPayload());
                syncTicks = 0;
            }
        }

        while (ZOOM_MAP_KEY.consumeClick()) {
            zoomIndex = (zoomIndex + 1) % ZOOM_PRESETS.length;
        }

        while (FULLSCREEN_MAP_KEY.consumeClick()) {
            ClientPacketDistributor.sendToServer(new RequestMapPayload());
            mc.setScreenAndShow(new KingdomFullscreenMapScreen());
        }

        if (visible) {
            if (mapData == null || ++syncTicks >= SYNC_INTERVAL_TICKS) {
                syncTicks = 0;
                ClientPacketDistributor.sendToServer(new RequestMapPayload());
            }
        }
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!visible) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;

        GuiGraphicsExtractor gui = event.getGuiGraphics();
        Font font = mc.font;

        int mapX = MARGIN;
        int mapY = MARGIN;
        int playerX = mc.player.getBlockX();
        int playerY = mc.player.getBlockY();
        int playerZ = mc.player.getBlockZ();

        ZoomPreset zoom = ZOOM_PRESETS[zoomIndex];
        int cellPx = zoom.cellPx();
        int blocksPerCell = zoom.blocksPerCell();
        int grid = MAP_SIZE / cellPx;
        float scale = zoom.scale();

        gui.fill(mapX - 1, mapY - 1, mapX + MAP_SIZE + 1, mapY + MAP_SIZE + 19, 0xCC0D111A);
        gui.outline(mapX - 1, mapY - 1, MAP_SIZE + 2, MAP_SIZE + 20, 0xAAD4AF37);
        gui.horizontalLine(mapX, mapX + MAP_SIZE - 1, mapY + MAP_SIZE, 0x66D4AF37);

        int startWorldX = playerX - (grid / 2) * blocksPerCell;
        int startWorldZ = playerZ - (grid / 2) * blocksPerCell;

        for (int gz = 0; gz < grid; gz++) {
            int wz = startWorldZ + gz * blocksPerCell;
            int cz = wz >> 4;
            int lz = wz & 15;
            int sy = mapY + gz * cellPx;

            int runColor = 0;
            int runStartGx = 0;
            boolean hasRun = false;

            for (int gx = 0; gx < grid; gx++) {
                int wx = startWorldX + gx * blocksPerCell;
                int[] pixels = WorldMapCache.getChunkPixels(wx >> 4, cz);
                int color = (pixels != null) ? pixels[(lz << 4) | (wx & 15)] : 0;

                if (color == 0) {
                    if (hasRun) {
                        gui.fill(mapX + runStartGx * cellPx, sy, mapX + gx * cellPx, sy + cellPx, runColor);
                        hasRun = false;
                    }
                } else if (!hasRun) {
                    runColor = color;
                    runStartGx = gx;
                    hasRun = true;
                } else if (color != runColor) {
                    gui.fill(mapX + runStartGx * cellPx, sy, mapX + gx * cellPx, sy + cellPx, runColor);
                    runColor = color;
                    runStartGx = gx;
                }
            }
            if (hasRun) {
                gui.fill(mapX + runStartGx * cellPx, sy, mapX + grid * cellPx, sy + cellPx, runColor);
            }
        }

        OpenMapPayload data = mapData;
        if (data != null) {
            drawKingdomBorder(gui, mapX, mapY, playerX, playerZ, scale, data.castleX(), data.castleZ());
            drawMarker(gui, mapX, mapY, playerX, playerZ, scale, data.castleX(), data.castleZ(), 0xFFFFD700, true);
            drawMarker(gui, mapX, mapY, playerX, playerZ, scale, data.barracksX(), data.barracksZ(), 0xFF3B82F6, false);
            drawMarker(gui, mapX, mapY, playerX, playerZ, scale, data.mineX(), data.mineZ(), 0xFF06B6D4, false);
            drawMarker(gui, mapX, mapY, playerX, playerZ, scale, data.farmX(), data.farmZ(), 0xFF22C55E, false);

            if (data.hasInvasion()) {
                boolean blink = (System.currentTimeMillis() / 350) % 2 == 0;
                int color = blink ? 0xFFEF4444 : 0xFFF97316;
                drawMarker(gui, mapX, mapY, playerX, playerZ, scale, data.citadelX(), data.citadelZ(), color, true);
            }
        }

        int radarRange = (grid / 2) * blocksPerCell + 4;
        AABB box = new AABB(
                playerX - radarRange, playerY - 32, playerZ - radarRange,
                playerX + radarRange, playerY + 32, playerZ + radarRange
        );
        List<LivingEntity> entities = mc.level.getEntitiesOfClass(LivingEntity.class, box);
        for (LivingEntity entity : entities) {
            if (entity == mc.player) continue;
            int dotColor;
            if (entity instanceof KingdomGuardEntity) {
                dotColor = 0xFF38BDF8;
            } else if (entity instanceof Monster) {
                dotColor = 0xFFEF4444;
            } else if (entity.getType().toShortString().contains("villager")) {
                dotColor = 0xFF4ADE80;
            } else {
                dotColor = 0xFFFACC15;
            }
            drawEntityDot(gui, mapX, mapY, playerX, playerZ, scale, entity.getBlockX(), entity.getBlockZ(), dotColor);
        }

        drawPlayerArrow(gui, mapX + MAP_SIZE / 2, mapY + MAP_SIZE / 2, mc.player.getYRot());

        drawCardinal(gui, font, "N", mapX + MAP_SIZE / 2 - 2, mapY + 2, 0xFFFFD700);
        drawCardinal(gui, font, "S", mapX + MAP_SIZE / 2 - 2, mapY + MAP_SIZE - 7, 0xFFCBD5E1);
        drawCardinal(gui, font, "O", mapX + 2, mapY + MAP_SIZE / 2 - 3, 0xFFCBD5E1);
        drawCardinal(gui, font, "L", mapX + MAP_SIZE - 6, mapY + MAP_SIZE / 2 - 3, 0xFFCBD5E1);

        String coords = playerX + ", " + playerY + ", " + playerZ;
        String keys = "[J] Mapa  [Z]" + zoom.label();

        gui.pose().pushMatrix();
        gui.pose().translate(mapX + 3, mapY + MAP_SIZE + 3);
        gui.pose().scale(0.60f, 0.60f);
        gui.text(font, coords, 0, 0, 0xFFF1F5F9);
        gui.text(font, keys, 0, 11, 0xFF94A3B8);
        gui.pose().popMatrix();
    }

    private static void drawKingdomBorder(GuiGraphicsExtractor gui, int mapX, int mapY,
                                          int playerX, int playerZ, float scale,
                                          int castleX, int castleZ) {
        int half = MAP_SIZE / 2;
        int x1 = mapX + half + Math.round((castleX - 60 - playerX) * scale);
        int z1 = mapY + half + Math.round((castleZ - 60 - playerZ) * scale);
        int x2 = mapX + half + Math.round((castleX + 60 - playerX) * scale);
        int z2 = mapY + half + Math.round((castleZ + 60 - playerZ) * scale);

        int maxX = mapX + MAP_SIZE - 1;
        int maxY = mapY + MAP_SIZE - 1;
        int cx1 = Math.max(mapX, Math.min(maxX, x1));
        int cz1 = Math.max(mapY, Math.min(maxY, z1));
        int cx2 = Math.max(mapX, Math.min(maxX, x2));
        int cz2 = Math.max(mapY, Math.min(maxY, z2));
        int borderColor = 0x88FFD700;

        if (z1 >= mapY && z1 <= maxY && cx2 > cx1) {
            gui.fill(cx1, z1, cx2 + 1, z1 + 1, borderColor);
        }
        if (z2 >= mapY && z2 <= maxY && cx2 > cx1) {
            gui.fill(cx1, z2, cx2 + 1, z2 + 1, borderColor);
        }
        if (x1 >= mapX && x1 <= maxX && cz2 > cz1) {
            gui.fill(x1, cz1, x1 + 1, cz2 + 1, borderColor);
        }
        if (x2 >= mapX && x2 <= maxX && cz2 > cz1) {
            gui.fill(x2, cz1, x2 + 1, cz2 + 1, borderColor);
        }
    }

    private static void drawPlayerArrow(GuiGraphicsExtractor gui, int cx, int cy, float yaw) {
        double rad = Math.toRadians(yaw + 90.0f);
        int tipX = cx + (int) Math.round(Math.cos(rad) * 3.0);
        int tipY = cy + (int) Math.round(Math.sin(rad) * 3.0);

        gui.fill(cx - 2, cy - 2, cx + 2, cy + 2, 0xFF000000);
        gui.fill(cx - 1, cy - 1, cx + 1, cy + 1, 0xFFFFFFFF);
        gui.fill(tipX - 1, tipY - 1, tipX + 1, tipY + 1, 0xFFFFD700);
    }

    private static void drawCardinal(GuiGraphicsExtractor gui, Font font, String letter, int x, int y, int color) {
        gui.fill(x - 1, y - 1, x + 5, y + 6, 0x88000000);
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(0.60f, 0.60f);
        gui.text(font, letter, 0, 0, color);
        gui.pose().popMatrix();
    }

    private static void drawEntityDot(GuiGraphicsExtractor gui, int mapX, int mapY,
                                      int playerX, int playerZ, float scale,
                                      int wx, int wz, int color) {
        int dx = Math.round((wx - playerX) * scale);
        int dz = Math.round((wz - playerZ) * scale);
        int half = MAP_SIZE / 2;
        if (Math.abs(dx) > half - 2 || Math.abs(dz) > half - 2) return;

        int px = mapX + half + dx;
        int py = mapY + half + dz;
        gui.fill(px - 1, py - 1, px + 1, py + 1, color);
    }

    private static void drawMarker(GuiGraphicsExtractor gui, int mapX, int mapY,
                                   int playerX, int playerZ, float scale,
                                   int worldX, int worldZ, int color, boolean clampToEdge) {
        int dx = Math.round((worldX - playerX) * scale);
        int dz = Math.round((worldZ - playerZ) * scale);

        int half = MAP_SIZE / 2;
        int maxOffset = half - 3;

        if (!clampToEdge && (Math.abs(dx) > maxOffset || Math.abs(dz) > maxOffset)) {
            return;
        }

        int px = mapX + half + Math.max(-maxOffset, Math.min(maxOffset, dx));
        int py = mapY + half + Math.max(-maxOffset, Math.min(maxOffset, dz));

        gui.fill(px - 2, py - 2, px + 2, py + 2, 0xFF000000);
        gui.fill(px - 1, py - 1, px + 1, py + 1, color);
    }
}
