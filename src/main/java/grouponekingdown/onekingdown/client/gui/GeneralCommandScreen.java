package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.kingdom.DeityPowerManager;
import grouponekingdown.onekingdown.kingdom.KingdomDeity;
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
    private static final int PANEL_W = 360;
    private static final int PAD_X = 22;
    private static final int CONTENT_W = PANEL_W - (PAD_X * 2); // 316 px exatos
    private static final int MAX_VISIBLE_ROWS = 6;
    private static final int ROW_HEIGHT = 24;

    // Paleta RPG Medieval (Pergaminho, Couro, Bronze e Cera)
    private static final int COL_BACKDROP        = 0x99080604;
    private static final int COL_PARCHMENT_OUTER = 0xFFD9BC8C;
    private static final int COL_PARCHMENT       = 0xFFEAD4A8;
    private static final int COL_PARCHMENT_LIGHT = 0xFFF4E6C8;
    private static final int COL_PARCHMENT_DARK  = 0xFFC7A46E;
    private static final int COL_BORDER_DARK     = 0xFF4A2B13;
    private static final int COL_BORDER_GOLD     = 0xFFB88A3D;
    private static final int COL_WOOD            = 0xFF5E3418;
    private static final int COL_WOOD_LIGHT      = 0xFF844D27;
    private static final int COL_WOOD_DARK       = 0xFF361B0A;
    private static final int COL_GOLD            = 0xFFE6BC53;
    private static final int COL_GOLD_DARK       = 0xFF946B1C;
    private static final int COL_CRIMSON         = 0xFF8F1D24;
    private static final int COL_CRIMSON_HOVER   = 0xFFB0252E;
    private static final int COL_CRIMSON_DARK    = 0xFF540E13;
    private static final int COL_INK_TITLE       = 0xFF140E0A;
    private static final int COL_INK_BODY        = 0xFF1E150F;
    private static final int COL_INK_MUTED       = 0xFF3D2817;

    private enum Tab {
        STRUCTURES,
        TROOPS,
        DEITY
    }

    private enum ButtonStyle {
        TAB,
        SUB_TAB,
        ITEM_ROW,
        ACTION_PRIMARY,
        ACTION_CRIMSON,
        STEPPER
    }

    private record MedievalButton(
            Button handle,
            int x, int y, int w, int h,
            String label,
            String rightLabel,
            ButtonStyle style,
            boolean selected
    ) {}

    private final List<MedievalButton> customButtons = new ArrayList<>();

    private Tab activeTab = Tab.STRUCTURES;
    private int selectedStructureEra = 1;    // 1..4 = Era especifica, 0 = Todas
    private String selectedTarget = "GUARD"; // GUARD, CLERIC, MAGE, HERO, BUILDER, ALL
    private int groupSize = 0;               // 0 = Todos do tipo selecionado
    private int scrollOffset = 0;

    public GeneralCommandScreen() {
        super(Component.literal("Pergaminho Real"));
    }

    private int getCurrentTier() {
        KingdomHudPayload hud = KingdomHudPayload.clientState;
        return (hud != null) ? Math.max(1, hud.tier()) : 1;
    }

    private KingdomDeity getCurrentDeity() {
        KingdomHudPayload hud = KingdomHudPayload.clientState;
        KingdomDeity[] values = KingdomDeity.values();
        int ord = (hud != null) ? hud.deityOrdinal() : 0;
        if (ord < 0 || ord >= values.length) ord = 0;
        return values[ord];
    }

    private boolean isCreativeMode() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.player.isCreative();
    }

    private List<BuildableStructure> getVisibleStructures() {
        List<BuildableStructure> visible = new ArrayList<>();
        for (BuildableStructure structure : BuildableStructure.values()) {
            if (selectedStructureEra == 0 || structure.requiredTier == selectedStructureEra) {
                visible.add(structure);
            }
        }
        return visible;
    }

    private int getMaxScroll(int totalItems) {
        return Math.max(0, totalItems - MAX_VISIBLE_ROWS);
    }

    private Button addMedievalButton(int x, int y, int w, int h, String label, String rightLabel,
                                     ButtonStyle style, boolean selected, boolean active, Runnable action) {
        Button btn = Button.builder(Component.empty(), b -> action.run())
                .bounds(x, y, w, h)
                .build();
        btn.active = active;
        this.addRenderableWidget(btn);
        this.customButtons.add(new MedievalButton(btn, x, y, w, h, label, rightLabel, style, selected));
        return btn;
    }

    @Override
    protected void init() {
        this.clearWidgets();
        this.customButtons.clear();

        int panelH = getPanelHeight();
        int left = (this.width - PANEL_W) / 2;
        int top = Math.max(14, (this.height - panelH) / 2);
        int contentLeft = left + PAD_X;

        // 3 Abas: 102 + 5 + 102 + 5 + 102 = 316 px exatos
        int tabY = top + 36;
        int tabGap = 5;
        int tabW = 102;

        addMedievalButton(contentLeft, tabY, tabW, 18, "Estruturas", null,
                ButtonStyle.TAB, this.activeTab == Tab.STRUCTURES, this.activeTab != Tab.STRUCTURES, () -> {
                    this.activeTab = Tab.STRUCTURES;
                    this.init();
                });

        addMedievalButton(contentLeft + tabW + tabGap, tabY, tabW, 18, "Tropas", null,
                ButtonStyle.TAB, this.activeTab == Tab.TROOPS, this.activeTab != Tab.TROOPS, () -> {
                    this.activeTab = Tab.TROOPS;
                    this.init();
                });

        addMedievalButton(contentLeft + (tabW + tabGap) * 2, tabY, tabW, 18, "Divindade", null,
                ButtonStyle.TAB, this.activeTab == Tab.DEITY, this.activeTab != Tab.DEITY, () -> {
                    this.activeTab = Tab.DEITY;
                    this.init();
                });

        switch (this.activeTab) {
            case STRUCTURES -> initStructuresTab(contentLeft, top);
            case TROOPS -> initTroopsTab(contentLeft, top);
            case DEITY -> initDeityTab(contentLeft, top, panelH);
        }

        int closeW = 112;
        addMedievalButton(left + (PANEL_W - closeW) / 2, top + panelH - 35, closeW, 18,
                "Fechar Pergaminho", null, ButtonStyle.ACTION_CRIMSON, false, true, this::onClose);
    }

    private void initStructuresTab(int contentLeft, int top) {
        // 6 sub-abas de Era: 50 * 5 + 51 + 5 * 3 = 316 px exatos
        int eraY = top + 60;
        int gap = 3;
        int[] eraValues = {1, 2, 3, 4, 5, 0};
        String[] eraLabels = {"Era 1", "Era 2", "Era 3", "Era 4", "Era 5", "Todas"};

        int curX = contentLeft;
        for (int i = 0; i < eraValues.length; i++) {
            int eraVal = eraValues[i];
            int eraW = (i == eraValues.length - 1) ? 51 : 50;
            boolean isSel = (eraVal == this.selectedStructureEra);
            addMedievalButton(curX, eraY, eraW, 18,
                    eraLabels[i], null, ButtonStyle.SUB_TAB, isSel, !isSel, () -> {
                        this.selectedStructureEra = eraVal;
                        this.scrollOffset = 0;
                        this.init();
                    });
            curX += eraW + gap;
        }

        int tier = getCurrentTier();
        boolean creative = isCreativeMode();
        List<BuildableStructure> visibleStructures = getVisibleStructures();
        int maxScroll = getMaxScroll(visibleStructures.size());
        if (scrollOffset > maxScroll) scrollOffset = maxScroll;
        if (scrollOffset < 0) scrollOffset = 0;

        boolean hasScroll = maxScroll > 0;
        int btnWidth = hasScroll ? (CONTENT_W - 12) : CONTENT_W;
        int endIdx = Math.min(visibleStructures.size(), scrollOffset + MAX_VISIBLE_ROWS);

        for (int i = scrollOffset; i < endIdx; i++) {
            BuildableStructure structure = visibleStructures.get(i);
            int rowIndex = i - scrollOffset;
            int rowY = top + 98 + (rowIndex * ROW_HEIGHT);
            boolean unlocked = creative || structure.isUnlockedFor(tier);
            int woodCost = structure.getWoodCost(tier);
            int stoneCost = structure.getStoneCost();
            int goldCost = structure.getGoldCost();

            String prefix = unlocked ? "◆ " : "✖ ";
            String leftText = (selectedStructureEra == 0)
                    ? prefix + structure.displayName + " (Era " + structure.requiredTier + ")"
                    : prefix + structure.displayName;

            String rightText;
            if (!unlocked) {
                rightText = "Bloqueada · Requer Era " + structure.requiredTier;
            } else {
                StringBuilder costSb = new StringBuilder();
                if (woodCost > 0) costSb.append("Mad ").append(woodCost);
                if (stoneCost > 0) {
                    if (!costSb.isEmpty()) costSb.append(" · ");
                    costSb.append("Ped ").append(stoneCost);
                }
                if (goldCost > 0) {
                    if (!costSb.isEmpty()) costSb.append(" · ");
                    costSb.append("Ouro ").append(goldCost);
                }
                rightText = costSb + " · " + structure.buildTimeSeconds + "s";
            }

            addMedievalButton(contentLeft, rowY, btnWidth, 20, leftText, rightText,
                    ButtonStyle.ITEM_ROW, false, unlocked, () -> {
                        if (structure.perimeterWall) {
                            ClientPacketDistributor.sendToServer(new PlaceStructurePayload(structure.ordinal(), 0, 0, 0, 0));
                        } else {
                            StructurePlacementManager.startPlacing(structure);
                        }
                        this.onClose();
                    });
        }
    }

    private void initTroopsTab(int contentLeft, int top) {
        // 6 seletores: 50 * 5 + 51 + 5 * 3 = 316 px exatos
        int targetY = top + 62;
        int gap = 3;
        String[] keys = {"GUARD", "CLERIC", "MAGE", "HERO", "BUILDER", "ALL"};
        String[] labels = {"Guardas", "Clérigos", "Magos", "Herói", "Constr.", "Todos"};

        int curX = contentLeft;
        for (int i = 0; i < keys.length; i++) {
            String key = keys[i];
            int targetW = (i == keys.length - 1) ? 51 : 50;
            boolean isSel = key.equals(this.selectedTarget);
            addMedievalButton(curX, targetY, targetW, 18,
                    labels[i], null, ButtonStyle.SUB_TAB, isSel, !isSel, () -> {
                        this.selectedTarget = key;
                        this.init();
                    });
            curX += targetW + gap;
        }

        int rowY = top + 88;
        int contentRight = contentLeft + CONTENT_W;
        boolean isSingleUnit = "HERO".equals(this.selectedTarget) || "BUILDER".equals(this.selectedTarget);

        addMedievalButton(contentRight - 82, rowY, 20, 18, "−", null,
                ButtonStyle.STEPPER, false, !isSingleUnit && groupSize > 0, () -> {
                    if (groupSize > 0) {
                        groupSize--;
                        this.init();
                    }
                });

        addMedievalButton(contentRight - 20, rowY, 20, 18, "+", null,
                ButtonStyle.STEPPER, false, !isSingleUnit && groupSize < 20, () -> {
                    if (groupSize < 20) {
                        groupSize++;
                        this.init();
                    }
                });

        int effectiveSize = isSingleUnit ? 1 : groupSize;
        int ordersStartY = top + 114;

        addMedievalButton(contentLeft, ordersStartY, CONTENT_W, 20,
                "✦ Ir ao Rei", "Escolta Real", ButtonStyle.ITEM_ROW, false, true, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("KING", effectiveSize, selectedTarget));
                    this.onClose();
                });

        addMedievalButton(contentLeft, ordersStartY + 24, CONTENT_W, 20,
                "✦ Ir até o General", "Avançar Posição", ButtonStyle.ITEM_ROW, false, true, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("GOTO_GENERAL", effectiveSize, selectedTarget));
                    this.onClose();
                });

        addMedievalButton(contentLeft, ordersStartY + 48, CONTENT_W, 20,
                "✦ Seguir o General", "Formação Contínua", ButtonStyle.ITEM_ROW, false, true, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("FOLLOW_GENERAL", effectiveSize, selectedTarget));
                    this.onClose();
                });

        addMedievalButton(contentLeft, ordersStartY + 72, CONTENT_W, 20,
                "✦ Cercar o Reino", "Patrulha de Muralha", ButtonStyle.ITEM_ROW, false, true, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("SURROUND", effectiveSize, selectedTarget));
                    this.onClose();
                });
    }

    private void initDeityTab(int contentLeft, int top, int panelH) {
        int tier = getCurrentTier();
        boolean canUsePower = isCreativeMode() || tier >= 4;
        int actionY = top + panelH - 61;
        int gap = 8;
        int halfW = (CONTENT_W - gap) / 2;

        addMedievalButton(contentLeft, actionY, halfW, 20,
                canUsePower ? "✦ Ativar Poder (Era 4)" : "Poder (Era 4)", null,
                ButtonStyle.ACTION_PRIMARY, false, canUsePower, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("DEITY_POWER", 0, "ALL"));
                    this.onClose();
                });

        addMedievalButton(contentLeft + halfW + gap, actionY, halfW, 20,
                "✦ Chamar Herói", null,
                ButtonStyle.ACTION_PRIMARY, false, true, () -> {
                    ClientPacketDistributor.sendToServer(new TroopCommandPayload("CALL_HERO", 1, "HERO"));
                    this.onClose();
                });
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.activeTab == Tab.STRUCTURES) {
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
        return switch (this.activeTab) {
            case TROOPS -> 252;
            case DEITY -> 276;
            case STRUCTURES -> {
                int visibleCount = Math.max(1, Math.min(MAX_VISIBLE_ROWS, getVisibleStructures().size()));
                yield 144 + (visibleCount * ROW_HEIGHT);
            }
        };
    }

    private List<String> wrapText(String text, int maxWidth) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty()) return lines;
        String[] words = text.split(" ");
        StringBuilder current = new StringBuilder();
        for (String word : words) {
            String candidate = current.isEmpty() ? word : current + " " + word;
            if (this.font.width(candidate) <= maxWidth) {
                current.setLength(0);
                current.append(candidate);
            } else {
                if (!current.isEmpty()) {
                    lines.add(current.toString());
                }
                current.setLength(0);
                current.append(word);
            }
        }
        if (!current.isEmpty()) {
            lines.add(current.toString());
        }
        return lines;
    }

    private void drawScaledText(GuiGraphicsExtractor gui, String text, float x, float y, float scale, int color, boolean shadow) {
        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(scale, scale);
        gui.text(this.font, text, 0, 0, color, shadow);
        gui.pose().popMatrix();
    }

    private void drawScaledText(GuiGraphicsExtractor gui, String text, float x, float y, float scale, int color) {
        drawScaledText(gui, text, x, y, scale, color, false);
    }

    private void drawScaledCenteredText(GuiGraphicsExtractor gui, String text, float centerX, float y, float scale, int color, boolean shadow) {
        float w = this.font.width(text) * scale;
        drawScaledText(gui, text, centerX - (w / 2.0f), y, scale, color, shadow);
    }

    private void drawScaledCenteredText(GuiGraphicsExtractor gui, String text, float centerX, float y, float scale, int color) {
        drawScaledCenteredText(gui, text, centerX, y, scale, color, false);
    }

    private void drawScaledRightText(GuiGraphicsExtractor gui, String text, float rightX, float y, float scale, int color) {
        float w = this.font.width(text) * scale;
        drawScaledText(gui, text, rightX - w, y, scale, color, false);
    }

    private void renderParchmentBackground(GuiGraphicsExtractor gui, int left, int top, int panelW, int panelH) {
        int bodyTop = top + 10;
        int bodyBottom = top + panelH - 10;

        gui.fill(left + 5, bodyTop + 4, left + panelW + 5, bodyBottom + 4, 0x66000000);

        gui.fill(left, bodyTop, left + panelW, bodyBottom, COL_PARCHMENT_OUTER);
        gui.fill(left + 3, bodyTop + 2, left + panelW - 3, bodyBottom - 2, COL_PARCHMENT);
        gui.fill(left + 9, bodyTop + 6, left + panelW - 9, bodyBottom - 6, COL_PARCHMENT_LIGHT);

        gui.outline(left, bodyTop, panelW, bodyBottom - bodyTop, COL_BORDER_DARK);
        gui.outline(left + 6, bodyTop + 4, panelW - 12, (bodyBottom - bodyTop) - 8, COL_BORDER_GOLD);

        drawCornerOrnament(gui, left + 8, bodyTop + 6);
        drawCornerOrnament(gui, left + panelW - 12, bodyTop + 6);
        drawCornerOrnament(gui, left + 8, bodyBottom - 10);
        drawCornerOrnament(gui, left + panelW - 12, bodyBottom - 10);

        drawScrollRoller(gui, left - 10, top, panelW + 20, 12);
        drawScrollRoller(gui, left - 10, top + panelH - 12, panelW + 20, 12);

        int divY = top + 30;
        gui.horizontalLine(left + PAD_X, left + panelW - PAD_X - 1, divY, COL_BORDER_GOLD);
        gui.fill(left + panelW / 2 - 2, divY - 1, left + panelW / 2 + 2, divY + 2, COL_GOLD_DARK);
    }

    private void drawCornerOrnament(GuiGraphicsExtractor gui, int x, int y) {
        gui.fill(x, y, x + 4, y + 4, COL_GOLD_DARK);
        gui.fill(x + 1, y + 1, x + 3, y + 3, COL_GOLD);
    }

    private void drawScrollRoller(GuiGraphicsExtractor gui, int x, int y, int w, int h) {
        gui.fill(x + 9, y, x + w - 9, y + h, COL_WOOD);
        gui.fill(x + 9, y + 2, x + w - 9, y + 5, COL_WOOD_LIGHT);
        gui.fill(x + 9, y + h - 3, x + w - 9, y + h, COL_WOOD_DARK);
        gui.outline(x + 9, y, w - 18, h, COL_WOOD_DARK);

        gui.fill(x, y + 1, x + 10, y + h - 1, COL_GOLD);
        gui.fill(x + 2, y + 2, x + 8, y + 4, 0xFFFFE79A);
        gui.outline(x, y + 1, 10, h - 2, COL_GOLD_DARK);

        gui.fill(x + w - 10, y + 1, x + w, y + h - 1, COL_GOLD);
        gui.fill(x + w - 8, y + 2, x + w - 2, y + 4, 0xFFFFE79A);
        gui.outline(x + w - 10, y + 1, 10, h - 2, COL_GOLD_DARK);
    }

    private void renderMedievalButton(GuiGraphicsExtractor gui, MedievalButton mb) {
        boolean hovered = mb.handle.isHovered() && mb.handle.active;
        boolean active = mb.handle.active;
        int x = mb.x;
        int y = mb.y;
        int w = mb.w;
        int h = mb.h;

        switch (mb.style) {
            case TAB -> {
                int bg = mb.selected ? COL_WOOD : (hovered ? COL_PARCHMENT_DARK : COL_PARCHMENT_OUTER);
                int border = mb.selected ? COL_GOLD_DARK : COL_BORDER_DARK;
                int textCol = mb.selected ? 0xFFFFE79A : COL_INK_TITLE;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, border);
                if (mb.selected) {
                    gui.horizontalLine(x + 2, x + w - 3, y + h - 2, COL_GOLD);
                }
                drawScaledCenteredText(gui, mb.label, x + w / 2.0f, y + 5.5f, 0.86f, textCol, mb.selected);
            }
            case SUB_TAB -> {
                int bg = mb.selected ? COL_CRIMSON : (hovered ? COL_PARCHMENT_DARK : COL_PARCHMENT);
                int border = mb.selected ? COL_GOLD_DARK : COL_BORDER_GOLD;
                int textCol = mb.selected ? 0xFFFFF3D6 : COL_INK_BODY;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, border);
                drawScaledCenteredText(gui, mb.label, x + w / 2.0f, y + 5.5f, 0.84f, textCol, mb.selected);
            }
            case ITEM_ROW -> {
                int bg = !active ? 0xFFD9C39A : (hovered ? 0xFFE6C68A : 0xFFEEDAB2);
                int border = !active ? COL_BORDER_GOLD : (hovered ? COL_BORDER_DARK : COL_BORDER_GOLD);
                int stripe = !active ? COL_INK_MUTED : (hovered ? COL_CRIMSON : COL_GOLD_DARK);
                int labelCol = !active ? COL_INK_MUTED : COL_INK_TITLE;
                int rightCol = !active ? COL_CRIMSON : COL_INK_MUTED;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, border);
                gui.fill(x + 1, y + 1, x + 4, y + h - 1, stripe);

                drawScaledText(gui, mb.label, x + 8, y + 6.5f, 0.84f, labelCol);
                if (mb.rightLabel != null && !mb.rightLabel.isEmpty()) {
                    drawScaledRightText(gui, mb.rightLabel, x + w - 7, y + 6.5f, 0.80f, rightCol);
                }
            }
            case ACTION_PRIMARY -> {
                int bg = !active ? 0xFF9C8A70 : (hovered ? COL_WOOD_LIGHT : COL_WOOD);
                int border = !active ? COL_INK_MUTED : COL_GOLD;
                int textCol = !active ? 0xFF2B1F16 : 0xFFFFE79A;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, border);
                drawScaledCenteredText(gui, mb.label, x + w / 2.0f, y + 6.5f, 0.84f, textCol, active);
            }
            case ACTION_CRIMSON -> {
                int bg = hovered ? COL_CRIMSON_HOVER : COL_CRIMSON;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, COL_CRIMSON_DARK);
                gui.outline(x + 1, y + 1, w - 2, h - 2, COL_GOLD_DARK);
                drawScaledCenteredText(gui, mb.label, x + w / 2.0f, y + 5.5f, 0.82f, 0xFFFFF2D6, true);
            }
            case STEPPER -> {
                int bg = !active ? COL_PARCHMENT_OUTER : (hovered ? COL_WOOD_LIGHT : COL_WOOD);
                int border = !active ? COL_BORDER_GOLD : COL_GOLD_DARK;
                int textCol = !active ? COL_INK_MUTED : 0xFFFFE79A;
                gui.fill(x, y, x + w, y + h, bg);
                gui.outline(x, y, w, h, border);
                drawScaledCenteredText(gui, mb.label, x + w / 2.0f, y + 5.0f, 0.90f, textCol, active);
            }
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        int panelH = getPanelHeight();
        int left = (this.width - PANEL_W) / 2;
        int top = Math.max(14, (this.height - panelH) / 2);
        int contentLeft = left + PAD_X;

        gui.fill(0, 0, this.width, this.height, COL_BACKDROP);
        renderParchmentBackground(gui, left, top, PANEL_W, panelH);

        String title = switch (this.activeTab) {
            case STRUCTURES -> "✦  CRÔNICA DE OBRAS DO REINO  ✦";
            case TROOPS -> "✦  ORDENS DE GUERRA DO GENERAL  ✦";
            case DEITY -> "✦  ALTAR DA DIVINDADE REAL  ✦";
        };
        drawScaledCenteredText(gui, title, this.width / 2.0f, top + 18.0f, 0.94f, COL_INK_TITLE);

        switch (this.activeTab) {
            case STRUCTURES -> renderStructuresInfo(gui, contentLeft, top);
            case TROOPS -> renderTroopsInfo(gui, contentLeft, top);
            case DEITY -> renderDeityInfo(gui, contentLeft, top);
        }

        for (MedievalButton mb : this.customButtons) {
            renderMedievalButton(gui, mb);
        }
    }

    private void renderStructuresInfo(GuiGraphicsExtractor gui, int contentLeft, int top) {
        int tier = getCurrentTier();
        String info = isCreativeMode()
                ? "Modo Criativo · Todas as estruturas liberadas (Era " + tier + ")"
                : "Era " + tier + " · Recursos usados do Inventário e Baús do Reino";
        drawScaledCenteredText(gui, info, this.width / 2.0f, top + 84.0f, 0.80f, COL_INK_MUTED);

        List<BuildableStructure> visibleStructures = getVisibleStructures();
        int total = visibleStructures.size();
        if (total == 0) {
            String emptyMsg = (selectedStructureEra > 0)
                    ? "Nenhuma estrutura liberada na Era " + selectedStructureEra + " (atual: Era " + tier + ")."
                    : "Nenhuma estrutura disponível.";
            drawScaledCenteredText(gui, emptyMsg, this.width / 2.0f, top + 104.0f, 0.82f, COL_INK_MUTED);
            return;
        }

        int maxScroll = getMaxScroll(total);
        if (maxScroll > 0) {
            int trackX = contentLeft + CONTENT_W - 7;
            int trackY = top + 98;
            int trackW = 7;
            int trackH = (MAX_VISIBLE_ROWS * ROW_HEIGHT) - 4;

            gui.fill(trackX, trackY, trackX + trackW, trackY + trackH, COL_PARCHMENT_OUTER);
            gui.outline(trackX, trackY, trackW, trackH, COL_BORDER_GOLD);

            int thumbH = Math.max(20, (int) ((double) MAX_VISIBLE_ROWS / total * (trackH - 2)));
            int thumbY = trackY + 1 + (int) ((double) scrollOffset / maxScroll * (trackH - 2 - thumbH));
            gui.fill(trackX + 1, thumbY, trackX + trackW - 1, thumbY + thumbH, COL_WOOD);
        }
    }

    private void renderTroopsInfo(GuiGraphicsExtractor gui, int contentLeft, int top) {
        int rowY = top + 88;
        int contentRight = contentLeft + CONTENT_W;
        String targetName = switch (this.selectedTarget) {
            case "GUARD" -> "Guardas";
            case "CLERIC" -> "Clérigos";
            case "MAGE" -> "Magos";
            case "HERO" -> "Herói";
            case "BUILDER" -> "Construtor";
            default -> "Todos Combatentes";
        };
        drawScaledText(gui, "Efetivo destacado (" + targetName + "):", contentLeft + 2, rowY + 5.5f, 0.84f, COL_INK_TITLE);

        int boxX = contentRight - 60;
        int boxW = 38;
        gui.fill(boxX, rowY, boxX + boxW, rowY + 18, 0xFFEEDAB2);
        gui.outline(boxX, rowY, boxW, 18, COL_BORDER_GOLD);

        String groupLabel = ("HERO".equals(this.selectedTarget) || "BUILDER".equals(this.selectedTarget))
                ? "1"
                : (groupSize == 0 ? "Todos" : String.valueOf(groupSize));
        drawScaledCenteredText(gui, groupLabel, boxX + boxW / 2.0f, rowY + 5.5f, 0.84f, COL_INK_TITLE);
    }

    private void renderDeityInfo(GuiGraphicsExtractor gui, int contentLeft, int top) {
        KingdomDeity deity = getCurrentDeity();
        int tier = getCurrentTier();

        int headerY = top + 58;
        gui.fill(contentLeft, headerY, contentLeft + CONTENT_W, headerY + 28, COL_WOOD);
        gui.outline(contentLeft, headerY, CONTENT_W, 28, COL_GOLD_DARK);

        String header = deity.displayName + " — " + deity.domain + " (Era " + tier + ")";
        drawScaledCenteredText(gui, header, this.width / 2.0f, headerY + 5.0f, 0.88f, 0xFFFFE79A, true);

        String heroLine = "Herói Consagrado: " + DeityPowerManager.getHeroTitle(deity);
        drawScaledCenteredText(gui, heroLine, this.width / 2.0f, headerY + 16.5f, 0.80f, 0xFFE8D7B5, true);

        int y = headerY + 33;
        float bodyScale = 0.80f;
        int maxTextW = (int) ((CONTENT_W - 16) / bodyScale);

        for (int era = 1; era <= 4; era++) {
            boolean unlocked = (tier >= era) || isCreativeMode();
            int bgColor = unlocked ? 0xFFE7D6AD : 0xFFDFC798;
            int borderColor = unlocked ? COL_BORDER_DARK : COL_BORDER_GOLD;
            int stripeColor = unlocked ? 0xFF2F7D4A : COL_INK_MUTED;
            int textColor = unlocked ? COL_INK_TITLE : COL_INK_MUTED;
            String badge = unlocked ? "[ATIVA · Era " + era + "] " : "[Bloqueada · Era " + era + "] ";

            List<String> lines = wrapText(badge + deity.getEraDescription(era), maxTextW);
            int visibleLines = Math.min(2, lines.size());
            int cardH = 8 + (visibleLines * 9);

            gui.fill(contentLeft, y, contentLeft + CONTENT_W, y + cardH, bgColor);
            gui.outline(contentLeft, y, CONTENT_W, cardH, borderColor);
            gui.fill(contentLeft + 1, y + 1, contentLeft + 4, y + cardH - 1, stripeColor);

            for (int l = 0; l < visibleLines; l++) {
                drawScaledText(gui, lines.get(l), contentLeft + 8, y + 4.5f + (l * 9), bodyScale, textColor);
            }

            y += cardH + 4;
        }
    }
}