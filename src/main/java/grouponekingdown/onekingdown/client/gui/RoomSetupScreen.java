package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.kingdom.KingdomDeity;
import grouponekingdown.onekingdown.kingdom.KingdomTheme;
import grouponekingdown.onekingdown.network.ConfirmRoomSetupPayload;
import grouponekingdown.onekingdown.network.JoinRoomCodePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public class RoomSetupScreen extends Screen {
    private static final int MAX_SLOTS = 5;
    private static final int[] MAP_SIZE_VALUES = {300, 600, 1000};
    private static final String[] MAP_SIZE_LABELS = {"Pequeno (300)", "Medio (600)", "Grande (1000)"};

    private final String roomCode;
    private final boolean roomAlreadyConfigured;
    private boolean joinTabActive;

    private int selectedPlayers;
    private boolean mapOpen = true;
    private int mapSizeIndex = 0;
    private final KingdomTheme.BannerColor[] slotBanners = new KingdomTheme.BannerColor[MAX_SLOTS];
    private final KingdomDeity[] slotDeities = new KingdomDeity[MAX_SLOTS];
    private final boolean[] slotIsNpc = new boolean[MAX_SLOTS];
    private int previewDeitySlot = 0;

    private int scrollOffset = 0;
    private int visibleRows = MAX_SLOTS;

    private EditBox codeInput;
    private String typedCodeDraft = "";
    private String feedbackMessage = "";

    private int panelW;
    private int panelH;
    private int left;
    private int topY;
    private int padding;
    private int innerLeft;
    private int innerRight;
    private int innerW;
    private int tabsOffsetY;
    private int rowH;
    private int rowStep;
    private int rowsStartY;
    private int listAreaH;
    private int scrollBarX;
    private int scrollBarW;
    private int swatchW;
    private int labelW;
    private int roleBtnX;
    private int roleBtnW;
    private int deityBtnX;
    private int deityBtnW;
    private int bannerBtnX;
    private int bannerBtnW;
    private int swatchX;
    private int countControlsX;
    private boolean compactMode;

    public RoomSetupScreen(String roomCode, boolean roomAlreadyConfigured, int maxPlayers) {
        super(Component.literal("Configuracao da Sala - OneKingdown"));
        this.roomCode = roomCode;
        this.roomAlreadyConfigured = roomAlreadyConfigured;
        this.joinTabActive = roomAlreadyConfigured;
        this.selectedPlayers = Math.max(1, Math.min(MAX_SLOTS, maxPlayers > 0 ? maxPlayers : 2));

        KingdomTheme.BannerColor[] defaultColors = {
                KingdomTheme.BannerColor.RED,
                KingdomTheme.BannerColor.BLUE,
                KingdomTheme.BannerColor.GREEN,
                KingdomTheme.BannerColor.YELLOW,
                KingdomTheme.BannerColor.PURPLE
        };
        KingdomDeity[] allDeities = KingdomDeity.values();
        for (int i = 0; i < MAX_SLOTS; i++) {
            slotBanners[i] = defaultColors[i];
            slotDeities[i] = allDeities[i % allDeities.length];
            slotIsNpc[i] = (i > 0);
        }
    }

    private void computeLayout() {
        int marginX = 8;
        int marginY = 6;

        this.panelW = Math.min(450, Math.max(270, this.width - (marginX * 2)));
        this.compactMode = this.panelW < 385;
        this.padding = this.compactMode ? 8 : 12;
        this.left = (this.width - this.panelW) / 2;
        this.innerLeft = this.left + this.padding;
        this.innerRight = this.left + this.panelW - this.padding;
        this.innerW = this.innerRight - this.innerLeft;
        this.tabsOffsetY = this.roomAlreadyConfigured ? 0 : 20;

        if (this.joinTabActive) {
            int desiredH = 136 + this.tabsOffsetY;
            this.panelH = Math.min(desiredH, Math.max(120, this.height - (marginY * 2)));
            this.topY = Math.max(marginY, (this.height - this.panelH) / 2);
            return;
        }

        int availH = this.height - (marginY * 2);
        int headerH = 78 + this.tabsOffsetY;
        int footerH = 52; // Inclui linha de descricao da divindade selecionada + botao Iniciar
        this.rowH = 18;
        this.rowStep = 20;

        int maxRowsByScreen = Math.max(1, (availH - headerH - footerH) / this.rowStep);
        this.visibleRows = Math.min(selectedPlayers, maxRowsByScreen);

        int maxScroll = Math.max(0, selectedPlayers - this.visibleRows);
        if (this.scrollOffset > maxScroll) this.scrollOffset = maxScroll;
        if (this.scrollOffset < 0) this.scrollOffset = 0;

        this.listAreaH = this.visibleRows * this.rowStep;
        this.panelH = Math.min(availH, headerH + this.listAreaH + footerH);
        this.topY = Math.max(marginY, (this.height - this.panelH) / 2);
        this.rowsStartY = this.topY + headerH;

        boolean needsScroll = selectedPlayers > this.visibleRows;
        this.scrollBarW = needsScroll ? 14 : 0;
        this.scrollBarX = this.innerRight - this.scrollBarW;
        int contentRight = needsScroll ? (this.scrollBarX - 4) : this.innerRight;
        int contentW = contentRight - this.innerLeft;

        int gap = 4;
        this.labelW = this.compactMode ? 18 : 42;
        this.roleBtnW = this.compactMode ? 42 : 52;
        this.swatchW = 10;
        int remainingW = Math.max(120, contentW - this.labelW - this.roleBtnW - this.swatchW - (gap * 4));
        this.deityBtnW = Math.max(66, (remainingW * 52) / 100);
        this.bannerBtnW = Math.max(54, remainingW - this.deityBtnW);

        this.roleBtnX = this.innerLeft + this.labelW + gap;
        this.deityBtnX = this.roleBtnX + this.roleBtnW + gap;
        this.bannerBtnX = this.deityBtnX + this.deityBtnW + gap;
        this.swatchX = this.bannerBtnX + this.bannerBtnW + gap;

        this.countControlsX = this.innerRight - 68;
    }

    @Override
    protected void init() {
        if (this.codeInput != null) {
            this.typedCodeDraft = this.codeInput.getValue();
        }
        this.clearWidgets();
        this.computeLayout();

        int centerX = this.width / 2;

        if (!this.roomAlreadyConfigured) {
            int tabGap = 6;
            int tabW = (this.innerW - tabGap) / 2;
            int tabY = this.topY + 18;

            Button hostTabBtn = Button.builder(
                    Component.literal(this.compactMode ? "Criar Sala" : "Criar / Configurar Sala"),
                    btn -> {
                        this.joinTabActive = false;
                        this.feedbackMessage = "";
                        this.init();
                    }
            ).bounds(this.innerLeft, tabY, tabW, 16).build();
            hostTabBtn.active = this.joinTabActive;
            this.addRenderableWidget(hostTabBtn);

            Button joinTabBtn = Button.builder(
                    Component.literal(this.compactMode ? "Usar Codigo" : "Entrar com Codigo"),
                    btn -> {
                        this.joinTabActive = true;
                        this.feedbackMessage = "";
                        this.init();
                    }
            ).bounds(this.innerLeft + tabW + tabGap, tabY, tabW, 16).build();
            joinTabBtn.active = !this.joinTabActive;
            this.addRenderableWidget(joinTabBtn);
        }

        if (this.joinTabActive) {
            int inputW = Math.min(200, this.innerW - 12);
            int inputY = this.topY + 46 + this.tabsOffsetY;
            this.codeInput = new EditBox(this.font, centerX - (inputW / 2), inputY, inputW, 18, Component.literal("Codigo da Sala"));
            this.codeInput.setMaxLength(16);
            this.codeInput.setValue(this.typedCodeDraft);
            this.addRenderableWidget(this.codeInput);

            int btnW = Math.min(160, this.innerW - 20);
            this.addRenderableWidget(Button.builder(Component.literal("Entrar na Sala"), btn -> {
                String typed = this.codeInput.getValue().trim().toUpperCase();
                if (typed.isEmpty()) {
                    this.feedbackMessage = "Digite o codigo da sala!";
                    return;
                }
                ClientPacketDistributor.sendToServer(new JoinRoomCodePayload(typed));
                this.onClose();
            }).bounds(centerX - (btnW / 2), inputY + 26, btnW, 18).build());
            return;
        }

        int codeRowY = this.topY + 18 + this.tabsOffsetY;
        int playersRowY = this.topY + 38 + this.tabsOffsetY;
        int optionsRowY = this.topY + 58 + this.tabsOffsetY;

        int copyBtnW = this.compactMode ? 60 : 88;
        this.addRenderableWidget(Button.builder(
                Component.literal(this.compactMode ? "Copiar" : "Copiar Codigo"),
                btn -> {
                    Minecraft.getInstance().keyboardHandler.setClipboard(this.roomCode);
                    this.feedbackMessage = "Codigo copiado: " + this.roomCode;
                }
        ).bounds(this.innerRight - copyBtnW, codeRowY, copyBtnW, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("-"), btn -> {
            if (selectedPlayers > 1) {
                selectedPlayers--;
                if (previewDeitySlot >= selectedPlayers) previewDeitySlot = 0;
                this.init();
            }
        }).bounds(this.countControlsX, playersRowY, 18, 16).build());

        this.addRenderableWidget(Button.builder(Component.literal("+"), btn -> {
            if (selectedPlayers < MAX_SLOTS) {
                selectedPlayers++;
                this.init();
            }
        }).bounds(this.countControlsX + 50, playersRowY, 18, 16).build());

        int optGap = 6;
        int halfOptW = (this.innerW - optGap) / 2;

        this.addRenderableWidget(Button.builder(
                Component.literal(mapOpen ? "Mapa: Aberto" : "Mapa: Fechado"),
                btn -> {
                    mapOpen = !mapOpen;
                    btn.setMessage(Component.literal(mapOpen ? "Mapa: Aberto" : "Mapa: Fechado"));
                }
        ).bounds(this.innerLeft, optionsRowY, halfOptW, 16).build());

        this.addRenderableWidget(Button.builder(
                Component.literal("Tam: " + MAP_SIZE_LABELS[mapSizeIndex]),
                btn -> {
                    mapSizeIndex = (mapSizeIndex + 1) % MAP_SIZE_VALUES.length;
                    btn.setMessage(Component.literal("Tam: " + MAP_SIZE_LABELS[mapSizeIndex]));
                }
        ).bounds(this.innerLeft + halfOptW + optGap, optionsRowY, this.innerW - halfOptW - optGap, 16).build());

        // Linhas dos reinos: Papel | Divindade | Bandeira
        for (int v = 0; v < this.visibleRows; v++) {
            final int slotIdx = this.scrollOffset + v;
            if (slotIdx >= selectedPlayers) break;

            int rowY = this.rowsStartY + (v * this.rowStep);

            if (slotIdx == 0) {
                Button hostBtn = Button.builder(Component.literal("Host"), btn -> {})
                        .bounds(this.roleBtnX, rowY, this.roleBtnW, this.rowH).build();
                hostBtn.active = false;
                this.addRenderableWidget(hostBtn);
            } else {
                this.addRenderableWidget(Button.builder(
                        Component.literal(slotIsNpc[slotIdx] ? "NPC" : "Player"),
                        btn -> {
                            slotIsNpc[slotIdx] = !slotIsNpc[slotIdx];
                            btn.setMessage(Component.literal(slotIsNpc[slotIdx] ? "NPC" : "Player"));
                        }
                ).bounds(this.roleBtnX, rowY, this.roleBtnW, this.rowH).build());
            }

            String deityLabel = (this.compactMode ? "" : "Deus: ") + slotDeities[slotIdx].displayName;
            this.addRenderableWidget(Button.builder(
                    Component.literal(deityLabel),
                    btn -> {
                        slotDeities[slotIdx] = slotDeities[slotIdx].next();
                        previewDeitySlot = slotIdx;
                        String updated = (this.compactMode ? "" : "Deus: ") + slotDeities[slotIdx].displayName;
                        btn.setMessage(Component.literal(updated));
                    }
            ).bounds(this.deityBtnX, rowY, this.deityBtnW, this.rowH).build());

            String bannerLabel = (this.compactMode ? "" : "Cor: ") + slotBanners[slotIdx].displayName;
            this.addRenderableWidget(Button.builder(
                    Component.literal(bannerLabel),
                    btn -> {
                        slotBanners[slotIdx] = slotBanners[slotIdx].next();
                        String updated = (this.compactMode ? "" : "Cor: ") + slotBanners[slotIdx].displayName;
                        btn.setMessage(Component.literal(updated));
                    }
            ).bounds(this.bannerBtnX, rowY, this.bannerBtnW, this.rowH).build());
        }

        int maxScroll = Math.max(0, selectedPlayers - this.visibleRows);
        if (maxScroll > 0) {
            Button upBtn = Button.builder(Component.literal("^"), btn -> {
                if (this.scrollOffset > 0) {
                    this.scrollOffset--;
                    this.init();
                }
            }).bounds(this.scrollBarX, this.rowsStartY, this.scrollBarW, 14).build();
            upBtn.active = this.scrollOffset > 0;
            this.addRenderableWidget(upBtn);

            Button downBtn = Button.builder(Component.literal("v"), btn -> {
                if (this.scrollOffset < maxScroll) {
                    this.scrollOffset++;
                    this.init();
                }
            }).bounds(this.scrollBarX, this.rowsStartY + this.listAreaH - 16, this.scrollBarW, 14).build();
            downBtn.active = this.scrollOffset < maxScroll;
            this.addRenderableWidget(downBtn);
        }

        int startBtnW = Math.min(220, this.innerW);
        int startBtnY = this.rowsStartY + this.listAreaH + 20;
        this.addRenderableWidget(Button.builder(Component.literal("Iniciar Jogo e Gerar Reinos"), btn -> {
            int[] banners = new int[selectedPlayers];
            int[] deities = new int[selectedPlayers];
            boolean[] npcs = new boolean[selectedPlayers];
            for (int i = 0; i < selectedPlayers; i++) {
                banners[i] = slotBanners[i].ordinal();
                deities[i] = slotDeities[i].ordinal();
                npcs[i] = (i > 0) && slotIsNpc[i];
            }
            int spacing = MAP_SIZE_VALUES[mapSizeIndex];
            ClientPacketDistributor.sendToServer(
                    new ConfirmRoomSetupPayload(selectedPlayers, banners, deities, npcs, mapOpen, spacing)
            );
            this.onClose();
        }).bounds(centerX - (startBtnW / 2), startBtnY, startBtnW, 18).build());
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!this.joinTabActive) {
            int maxScroll = Math.max(0, selectedPlayers - this.visibleRows);
            if (maxScroll > 0) {
                if (scrollY < 0 && this.scrollOffset < maxScroll) {
                    this.scrollOffset++;
                    this.init();
                    return true;
                } else if (scrollY > 0 && this.scrollOffset > 0) {
                    this.scrollOffset--;
                    this.init();
                    return true;
                }
            }
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    private void drawScaledText(GuiGraphicsExtractor gui, String text, int x, int y, int color, float scale) {
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(scale, scale);
        gui.text(this.font, text, 0, 0, color);
        gui.pose().popMatrix();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        this.computeLayout();
        int centerX = this.width / 2;
        float textScale = this.compactMode ? 0.76f : 0.85f;

        gui.fill(0, 0, this.width, this.height, 0xCC0D0D12);
        gui.fill(this.left, this.topY, this.left + this.panelW, this.topY + this.panelH, 0xEE1B1E26);
        gui.outline(this.left, this.topY, this.left + this.panelW, this.topY + this.panelH, 0xFFD4AF37);

        if (this.joinTabActive) {
            String title = this.compactMode ? "OneKingdown - Entrar" : "OneKingdown - Entrar na Sala";
            gui.centeredText(this.font, title, centerX, this.topY + 6, 0xFFFFD700);
            String prompt = this.compactMode ? "Digite o codigo da sala:" : "Digite o codigo fornecido pelo dono da sala:";
            gui.centeredText(this.font, prompt, centerX, this.topY + 28 + this.tabsOffsetY, 0xFFE0E0E0);
        } else {
            String title = this.compactMode ? "OneKingdown - Sala" : "OneKingdown - Configuracao do Mundo";
            gui.centeredText(this.font, title, centerX, this.topY + 6, 0xFFFFD700);

            String codeText = (this.compactMode ? "Codigo: " : "Codigo da Sala: ") + this.roomCode;
            drawScaledText(gui, codeText, this.innerLeft, this.topY + 22 + this.tabsOffsetY, 0xFF55FF55, textScale);

            String playersLabel = this.compactMode ? "Reinos (Max 5):" : "Reinos na Sala (Max 5):";
            drawScaledText(gui, playersLabel, this.innerLeft, this.topY + 42 + this.tabsOffsetY, 0xFFFFFFFF, textScale);
            gui.centeredText(this.font, String.valueOf(selectedPlayers), this.countControlsX + 34, this.topY + 42 + this.tabsOffsetY, 0xFFFFD700);

            for (int v = 0; v < this.visibleRows; v++) {
                int slotIdx = this.scrollOffset + v;
                if (slotIdx >= selectedPlayers) break;

                int rowY = this.rowsStartY + (v * this.rowStep);
                int textY = rowY + Math.max(2, (this.rowH - 7) / 2);
                String playerTag = (this.compactMode ? "R" : "Reino ") + (slotIdx + 1);
                drawScaledText(gui, playerTag, this.innerLeft, textY, 0xFFFFFFFF, textScale);

                int swatchTop = rowY + 2;
                int swatchBottom = rowY + this.rowH - 2;
                gui.fill(this.swatchX, swatchTop, this.swatchX + this.swatchW, swatchBottom, slotBanners[slotIdx].argbColor);
                gui.outline(this.swatchX, swatchTop, this.swatchX + this.swatchW, swatchBottom, 0xFFFFFFFF);
            }

            // Resumo da divindade selecionada
            int safeSlot = Math.max(0, Math.min(selectedPlayers - 1, previewDeitySlot));
            KingdomDeity preview = slotDeities[safeSlot];
            String previewText = "R" + (safeSlot + 1) + " " + preview.displayName + " (" + preview.domain + "): " + preview.era1Desc;
            drawScaledText(gui, previewText, this.innerLeft, this.rowsStartY + this.listAreaH + 6, preview.argbColor, 0.72f);

            int maxScroll = Math.max(0, selectedPlayers - this.visibleRows);
            if (maxScroll > 0) {
                int trackTop = this.rowsStartY + 16;
                int trackBottom = this.rowsStartY + this.listAreaH - 18;
                int trackH = Math.max(6, trackBottom - trackTop);
                int barLeft = this.scrollBarX + 4;
                int barRight = this.scrollBarX + this.scrollBarW - 4;

                gui.fill(barLeft, trackTop, barRight, trackBottom, 0x880B0E14);
                int thumbH = Math.max(6, (trackH * this.visibleRows) / selectedPlayers);
                int thumbY = trackTop + Math.round(((float) this.scrollOffset / maxScroll) * (trackH - thumbH));
                gui.fill(barLeft, thumbY, barRight, thumbY + thumbH, 0xFFD4AF37);
            }
        }

        if (!feedbackMessage.isEmpty()) {
            drawScaledText(gui, feedbackMessage, this.innerLeft, this.topY + this.panelH - 10, 0xFF55FF55, 0.78f);
        }

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }
}
