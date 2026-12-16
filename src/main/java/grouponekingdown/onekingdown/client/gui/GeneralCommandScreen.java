package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.kingdom.KingdomHudPayload;
import grouponekingdown.onekingdown.network.PlaceStructurePayload;
import grouponekingdown.onekingdown.network.TroopCommandPayload;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.ArrayList;
import java.util.List;

public class GeneralCommandScreen extends Screen {
    private static final int PANEL_W = 324;
    private static final int MAX_VISIBLE_ROWS = 6;
    private static final int ROW_HEIGHT = 24;

    private boolean troopsTab = false;
    private int groupSize = 0; // 0 = Todos os guardas
    private int scrollOffset = 0;

    public GeneralCommandScreen() {
        super(Component.literal("Comandos do General"));
    }

    private int getCurrentTier() {
        KingdomHudPayload hud = KingdomHudPayload.clientState;
        return (hud != null) ? Math.max(1, hud.tier()) : 1;
    }

    private boolean isCreativeMode() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.isCreative();
    }

    private List<BuildableStructure> getVisibleStructures() {
        boolean creative = isCreativeMode();
        int tier = getCurrentTier();
        List<BuildableStructure> visible = new ArrayList<>();
        for (BuildableStructure structure : BuildableStructure.values()) {
            if (creative || structure.isUnlockedFor(tier)) {
                visible.add(structure);
            }
        }
        return visible;
    }

    private int getMaxScroll(int totalItems) {
        return Math.max(0, totalItems - MAX_VISIBLE_ROWS);
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int panelH = getPanelHeight();
        int left = (this.width - PANEL_W) / 2;
        int top = Math.max(20, (this.height - panelH) / 2);

        // Abas: Estruturas | Tropas
        int tabW = (PANEL_W - 34) / 2;
        Button structTabBtn = Button.builder(Component.literal("Estruturas"), btn -> {
            this.troopsTab = false;
            this.init();
        }).bounds(left + 14, top + 28, tabW, 18).build();
        structTabBtn.active = this.troopsTab;
        this.addRenderableWidget(structTabBtn);

        Button troopsTabBtn = Button.builder(Component.literal("Tropas"), btn -> {
            this.troopsTab = true;
            this.init();
        }).bounds(left + 20 + tabW, top + 28, tabW, 18).build();
        troopsTabBtn.active = !this.troopsTab;
        this.addRenderableWidget(troopsTabBtn);

        if (!this.troopsTab) {
            int tier = getCurrentTier();
            List<BuildableStructure> visibleStructures = getVisibleStructures();
            int maxScroll = getMaxScroll(visibleStructures.size());
            if (scrollOffset > maxScroll) scrollOffset = maxScroll;
            if (scrollOffset < 0) scrollOffset = 0;

            boolean hasScroll = maxScroll > 0;
            int btnWidth = hasScroll ? (PANEL_W - 40) : (PANEL_W - 28);
            int endIdx = Math.min(visibleStructures.size(), scrollOffset + MAX_VISIBLE_ROWS);

            for (int i = scrollOffset; i < endIdx; i++) {
                BuildableStructure structure = visibleStructures.get(i);
                int rowIndex = i - scrollOffset;
                int rowY = top + 66 + (rowIndex * ROW_HEIGHT);
                int woodCost = structure.getWoodCost(tier);
                int oreCost = structure.getOreCost(tier);
                String costPart = oreCost > 0
                        ? "Mad:" + woodCost + " Min:" + oreCost
                        : "Mad:" + woodCost;
                String label = "[Era " + structure.requiredTier + "] " + structure.displayName
                        + " | " + costPart + " (" + structure.buildTimeSeconds + "s)";

                this.addRenderableWidget(Button.builder(Component.literal(label), btn -> {
                    if (structure.perimeterWall) {
                        ClientPacketDistributor.sendToServer(new PlaceStructurePayload(structure.ordinal(), 0, 0, 0, 0));
                    } else {
                        StructurePlacementManager.startPlacing(structure);
                    }
                    this.onClose();
                }).bounds(left + 14, rowY, btnWidth, 20).build());
            }
        } else {
            int rowY = top + 56;

            // Seletor de grupo: [-] [Todos / N] [+]
            this.addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
                if (groupSize > 0) {
                    groupSize--;
                    this.init();
                }
            }).bounds(left + PANEL_W - 86, rowY, 20, 18).build());

            this.addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
                if (groupSize < 20) {
                    groupSize++;
                    this.init();
                }
            }).bounds(left + PANEL_W - 34, rowY, 20, 18).build());

            // 4 Ordens Taticas
            this.addRenderableWidget(Button.builder(Component.literal("Ir ao Rei (Escolta)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("KING", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 26, PANEL_W - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Ir ate o General (Posicao)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("GOTO_GENERAL", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 50, PANEL_W - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Seguir o General (Continuo)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("FOLLOW_GENERAL", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 74, PANEL_W - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Cercar o Reino (Patrulha)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("SURROUND", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 98, PANEL_W - 28, 20).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Fechar"), btn -> this.onClose())
                .bounds(left + 95, top + panelH - 26, PANEL_W - 190, 18).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.troopsTab) {
            int maxScroll = getMaxScroll(getVisibleStructures().size());
            if (maxScroll > 0) {
                int nextOffset = scrollOffset - (int) Math.signum(scrollY);
                nextOffset = Math.max(0, Math.min(maxScroll, nextOffset));
                if (nextOffset != scrollOffset) {
                    scrollOffset = nextOffset;
                    this.init();
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int getPanelHeight() {
        if (this.troopsTab) {
            return 208;
        }
        int visibleCount = Math.max(1, Math.min(MAX_VISIBLE_ROWS, getVisibleStructures().size()));
        return 100 + (visibleCount * ROW_HEIGHT);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelH = getPanelHeight();
        int left = (this.width - PANEL_W) / 2;
        int top = Math.max(20, (this.height - panelH) / 2);

        gui.fill(0, 0, this.width, this.height, 0x880D0D12);
        gui.fill(left, top, left + PANEL_W, top + panelH, 0xEE1B1E26);
        gui.outline(left, top, left + PANEL_W, top + panelH, 0xFF3399FF);

        String title = this.troopsTab ? "Comandos do General - Tropas" : "Comandos do General - Estruturas";
        gui.centeredText(this.font, title, this.width / 2, top + 10, 0xFF55CCFF);

        if (!this.troopsTab) {
            int tier = getCurrentTier();
            String info = isCreativeMode()
                    ? "Criativo | Todas as estruturas liberadas (Era " + tier + ")"
                    : "Sobrevivencia | Estruturas ate Era " + tier + " (Inventario + Baus)";
            gui.centeredText(this.font, info, this.width / 2, top + 52, 0xFFFFD700);

            // Barra de rolagem visual
            List<BuildableStructure> visibleStructures = getVisibleStructures();
            int total = visibleStructures.size();
            int maxScroll = getMaxScroll(total);
            if (maxScroll > 0) {
                int trackX = left + PANEL_W - 20;
                int trackY = top + 66;
                int trackW = 6;
                int trackH = (MAX_VISIBLE_ROWS * ROW_HEIGHT) - 4;

                gui.fill(trackX, trackY, trackX + trackW, trackY + trackH, 0xFF10131A);

                int thumbH = Math.max(20, (int) ((double) MAX_VISIBLE_ROWS / total * trackH));
                int thumbY = trackY + (int) ((double) scrollOffset / maxScroll * (trackH - thumbH));
                gui.fill(trackX, thumbY, trackX + trackW, thumbY + thumbH, 0xFF3399FF);
            }
        } else {
            int rowY = top + 61;
            gui.text(this.font, "Grupo de Guardas:", left + 14, rowY, 0xFFFFFFFF);
            String groupLabel = (groupSize == 0) ? "Todos" : String.valueOf(groupSize);
            gui.centeredText(this.font, groupLabel, left + PANEL_W - 50, rowY, 0xFFFFD700);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }
}
