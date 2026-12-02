package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.network.TroopCommandPayload;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class GeneralCommandScreen extends Screen {
    private boolean troopsTab = false;
    private int groupSize = 0; // 0 = Todos os guardas

    public GeneralCommandScreen() {
        super(Component.literal("Comandos do General"));
    }

    @Override
    protected void init() {
        this.clearWidgets();
        int panelW = 240;
        int panelH = getPanelHeight();
        int left = (this.width - panelW) / 2;
        int top = Math.max(20, (this.height - panelH) / 2);

        // Abas: Estruturas | Tropas
        int tabW = (panelW - 34) / 2;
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
            BuildableStructure[] structures = BuildableStructure.values();
            for (int i = 0; i < structures.length; i++) {
                BuildableStructure structure = structures[i];
                int rowY = top + 54 + (i * 24);
                String label = structure.displayName + " (" + structure.sizeX + "x" + structure.sizeZ + " - " + structure.buildTimeSeconds + "s)";

                this.addRenderableWidget(Button.builder(Component.literal(label), btn -> {
                    StructurePlacementManager.startPlacing(structure);
                    this.onClose();
                }).bounds(left + 14, rowY, panelW - 28, 20).build());
            }
        } else {
            int rowY = top + 56;

            // Seletor de grupo: [-] [Todos / N] [+]
            this.addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
                if (groupSize > 0) {
                    groupSize--;
                    this.init();
                }
            }).bounds(left + panelW - 86, rowY, 20, 18).build());

            this.addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
                if (groupSize < 20) {
                    groupSize++;
                    this.init();
                }
            }).bounds(left + panelW - 34, rowY, 20, 18).build());

            // 4 Ordens Taticas
            this.addRenderableWidget(Button.builder(Component.literal("Ir ao Rei (Escolta)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("KING", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 26, panelW - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Ir ate o General (Posicao)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("GOTO_GENERAL", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 50, panelW - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Seguir o General (Continuo)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("FOLLOW_GENERAL", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 74, panelW - 28, 20).build());

            this.addRenderableWidget(Button.builder(Component.literal("Cercar o Reino (Patrulha)"), btn -> {
                ClientPacketDistributor.sendToServer(new TroopCommandPayload("SURROUND", groupSize));
                this.onClose();
            }).bounds(left + 14, rowY + 98, panelW - 28, 20).build());
        }

        this.addRenderableWidget(Button.builder(Component.literal("Fechar"), btn -> this.onClose())
                .bounds(left + 65, top + panelH - 26, panelW - 130, 18).build());
    }

    private int getPanelHeight() {
        if (this.troopsTab) {
            return 208;
        }
        return 88 + (BuildableStructure.values().length * 24);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelW = 240;
        int panelH = getPanelHeight();
        int left = (this.width - panelW) / 2;
        int top = Math.max(20, (this.height - panelH) / 2);

        gui.fill(0, 0, this.width, this.height, 0x880D0D12);
        gui.fill(left, top, left + panelW, top + panelH, 0xEE1B1E26);
        gui.outline(left, top, left + panelW, top + panelH, 0xFF3399FF);

        String title = this.troopsTab ? "Comandos do General - Tropas" : "Comandos do General - Estruturas";
        gui.centeredText(this.font, title, this.width / 2, top + 10, 0xFF55CCFF);

        if (this.troopsTab) {
            int rowY = top + 61;
            gui.text(this.font, "Grupo de Guardas:", left + 14, rowY, 0xFFFFFFFF);
            String groupLabel = (groupSize == 0) ? "Todos" : String.valueOf(groupSize);
            gui.centeredText(this.font, groupLabel, left + panelW - 50, rowY, 0xFFFFD700);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }
}