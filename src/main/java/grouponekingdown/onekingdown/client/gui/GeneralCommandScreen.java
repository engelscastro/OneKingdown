package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class GeneralCommandScreen extends Screen {

    public GeneralCommandScreen() {
        super(Component.literal("Comandos do General"));
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int panelW = 220;
        int left = (this.width - panelW) / 2;
        int top = Math.max(30, (this.height - 160) / 2);

        BuildableStructure[] structures = BuildableStructure.values();
        for (int i = 0; i < structures.length; i++) {
            BuildableStructure structure = structures[i];
            int rowY = top + 34 + (i * 26);
            String label = structure.displayName + " (" + structure.sizeX + "x" + structure.sizeZ + " - " + structure.buildTimeSeconds + "s)";

            this.addRenderableWidget(Button.builder(Component.literal(label), btn -> {
                StructurePlacementManager.startPlacing(structure);
                this.onClose();
            }).bounds(left + 14, rowY, panelW - 28, 20).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Fechar"), btn -> this.onClose())
                .bounds(left + 60, top + 38 + (structures.length * 26), panelW - 120, 20).build());
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelW = 220;
        int panelH = 74 + (BuildableStructure.values().length * 26);
        int left = (this.width - panelW) / 2;
        int top = Math.max(30, (this.height - 160) / 2);

        gui.fill(0, 0, this.width, this.height, 0x880D0D12);
        gui.fill(left, top, left + panelW, top + panelH, 0xEE1B1E26);
        gui.outline(left, top, left + panelW, top + panelH, 0xFF3399FF);
        gui.centeredText(this.font, "Comandos do General - Estruturas", this.width / 2, top + 12, 0xFF55CCFF);

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }
}