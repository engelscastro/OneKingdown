package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.client.map.WorldMapCache;
import grouponekingdown.onekingdown.network.OpenMapPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class KingdomFullscreenMapScreen extends Screen {

    private int centerWorldX;
    private int centerWorldZ;
    private int blocksPerCell = 2; // 1 = zoom max, 2 = medio, 4 = distante

    public KingdomFullscreenMapScreen() {
        super(Component.literal("Mapa do Reino"));
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            this.centerWorldX = mc.player.getBlockX();
            this.centerWorldZ = mc.player.getBlockZ();
        }
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int btnY = this.height - 26;
        int startX = 12;

        this.addRenderableWidget(Button.builder(Component.literal("+"), b -> {
            if (blocksPerCell > 1) blocksPerCell /= 2;
        }).bounds(startX, btnY, 22, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("-"), b -> {
            if (blocksPerCell < 4) blocksPerCell *= 2;
        }).bounds(startX + 25, btnY, 22, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("Centralizar"), b -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null) {
                centerWorldX = mc.player.getBlockX();
                centerWorldZ = mc.player.getBlockZ();
            }
        }).bounds(startX + 52, btnY, 76, 20).build());

        int panStep = 48;
        int navX = this.width - 134;
        this.addRenderableWidget(Button.builder(Component.literal("O"), b -> centerWorldX -= panStep * blocksPerCell)
                .bounds(navX, btnY, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("N"), b -> centerWorldZ -= panStep * blocksPerCell)
                .bounds(navX + 22, btnY, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("S"), b -> centerWorldZ += panStep * blocksPerCell)
                .bounds(navX + 44, btnY, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("L"), b -> centerWorldX += panStep * blocksPerCell)
                .bounds(navX + 66, btnY, 20, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal("X"), b -> this.onClose())
                .bounds(this.width - 34, btnY, 22, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int margin = 10;
        int mapX = margin;
        int mapY = 24;
        int mapW = this.width - margin * 2;
        int mapH = this.height - 58;
        int cellPx = 2;

        gui.fill(0, 0, this.width, this.height, 0xCC0A0D14);
        gui.fill(mapX - 1, mapY - 1, mapX + mapW + 1, mapY + mapH + 1, 0xFF10141D);
        gui.outline(mapX - 1, mapY - 1, mapW + 2, mapH + 2, 0xFFD4AF37);

        int gridW = mapW / cellPx;
        int gridH = mapH / cellPx;
        int startWorldX = centerWorldX - (gridW / 2) * blocksPerCell;
        int startWorldZ = centerWorldZ - (gridH / 2) * blocksPerCell;

        // Renderiza o terreno explorado agrupando pixels iguais por linha
        for (int gz = 0; gz < gridH; gz++) {
            int wz = startWorldZ + gz * blocksPerCell;
            int cz = wz >> 4;
            int lz = wz & 15;
            int sy = mapY + gz * cellPx;

            int runColor = 0;
            int runStart = 0;
            boolean hasRun = false;

            for (int gx = 0; gx < gridW; gx++) {
                int wx = startWorldX + gx * blocksPerCell;
                int[] pixels = WorldMapCache.getChunkPixels(wx >> 4, cz);
                int color = (pixels != null) ? pixels[(lz << 4) | (wx & 15)] : 0;

                if (color == 0) {
                    if (hasRun) {
                        gui.fill(mapX + runStart * cellPx, sy, mapX + gx * cellPx, sy + cellPx, runColor);
                        hasRun = false;
                    }
                } else if (!hasRun) {
                    runColor = color;
                    runStart = gx;
                    hasRun = true;
                } else if (color != runColor) {
                    gui.fill(mapX + runStart * cellPx, sy, mapX + gx * cellPx, sy + cellPx, runColor);
                    runColor = color;
                    runStart = gx;
                }
            }
            if (hasRun) {
                gui.fill(mapX + runStart * cellPx, sy, mapX + gridW * cellPx, sy + cellPx, runColor);
            }
        }

        // Borda do reino 120x120 e marcadores nomeados
        OpenMapPayload data = KingdomMinimapOverlay.getMapData();
        if (data != null) {
            drawKingdomBorder(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.castleX(), data.castleZ());
            drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.castleX(), data.castleZ(), 0xFFFFD700, "Castelo");
            drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.barracksX(), data.barracksZ(), 0xFF3B82F6, "Quartel");
            drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.mineX(), data.mineZ(), 0xFF06B6D4, "Mina");
            drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.farmX(), data.farmZ(), 0xFF22C55E, "Fazenda");
            if (data.hasInvasion()) {
                drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx, data.citadelX(), data.citadelZ(), 0xFFEF4444, data.invasionName());
            }
        }

        // Posicao do jogador
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            drawLabeledMarker(gui, mapX, mapY, mapW, mapH, startWorldX, startWorldZ, cellPx,
                    mc.player.getBlockX(), mc.player.getBlockZ(), 0xFFFFFFFF, "Voce");
        }

        String zoomTxt = blocksPerCell == 1 ? "2x" : (blocksPerCell == 2 ? "1x" : "0.5x");
        gui.centeredText(this.font, "Mapa do Mundo  |  Centro: " + centerWorldX + ", " + centerWorldZ + "  |  Zoom: " + zoomTxt,
                this.width / 2, 8, 0xFFFFD700);

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    private void drawKingdomBorder(GuiGraphicsExtractor gui, int mapX, int mapY, int mapW, int mapH,
                                   int startWorldX, int startWorldZ, int cellPx, int castleX, int castleZ) {
        int x1 = mapX + ((castleX - 60 - startWorldX) / blocksPerCell) * cellPx;
        int z1 = mapY + ((castleZ - 60 - startWorldZ) / blocksPerCell) * cellPx;
        int x2 = mapX + ((castleX + 60 - startWorldX) / blocksPerCell) * cellPx;
        int z2 = mapY + ((castleZ + 60 - startWorldZ) / blocksPerCell) * cellPx;

        int cx1 = Math.max(mapX, Math.min(mapX + mapW, x1));
        int cz1 = Math.max(mapY, Math.min(mapY + mapH, z1));
        int cx2 = Math.max(mapX, Math.min(mapX + mapW, x2));
        int cz2 = Math.max(mapY, Math.min(mapY + mapH, z2));

        if (cx2 > cx1 && cz2 > cz1) {
            gui.outline(cx1, cz1, cx2 - cx1, cz2 - cz1, 0xAAFFD700);
        }
    }

    private void drawLabeledMarker(GuiGraphicsExtractor gui, int mapX, int mapY, int mapW, int mapH,
                                   int startWorldX, int startWorldZ, int cellPx,
                                   int worldX, int worldZ, int color, String label) {
        int px = mapX + Math.round(((float) (worldX - startWorldX) / blocksPerCell) * cellPx);
        int py = mapY + Math.round(((float) (worldZ - startWorldZ) / blocksPerCell) * cellPx);
        if (px < mapX + 3 || px > mapX + mapW - 3 || py < mapY + 3 || py > mapY + mapH - 3) return;

        gui.fill(px - 3, py - 3, px + 3, py + 3, 0xFF000000);
        gui.fill(px - 2, py - 2, px + 2, py + 2, color);

        gui.pose().pushMatrix();
        gui.pose().translate(px + 5, py - 3);
        gui.pose().scale(0.75f, 0.75f);
        gui.text(this.font, label, 0, 0, color);
        gui.pose().popMatrix();
    }
}