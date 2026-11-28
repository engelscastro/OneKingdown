package grouponekingdown.onekingdown.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.kingdom.KingdomHudOverlay;
import grouponekingdown.onekingdown.kingdom.KingdomHudPayload;
import grouponekingdown.onekingdown.structure.BuildableStructure;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

public class GeneralCommandOverlay {

    private static final float SCALE = 0.70f;
    private static final int BOX_WIDTH = 178;
    private static final int EXPANDED_HEIGHT = 56;
    private static final int COLLAPSED_HEIGHT = 18;
    private static final int MARGIN = 5;

    public static final KeyMapping TOGGLE_GENERAL_HUD_KEY = new KeyMapping(
            "key.onekingdown.toggle_general_hud",
            InputConstants.KEY_K,
            KeyMapping.Category.MISC
    );

    public static final KeyMapping OPEN_GENERAL_MENU_KEY = new KeyMapping(
            "key.onekingdown.open_general_menu",
            InputConstants.KEY_G,
            KeyMapping.Category.MISC
    );

    public static final KeyMapping ROTATE_STRUCTURE_KEY = new KeyMapping(
            "key.onekingdown.rotate_structure",
            InputConstants.KEY_R,
            KeyMapping.Category.MISC
    );

    public static final KeyMapping CANCEL_PLACEMENT_KEY = new KeyMapping(
            "key.onekingdown.cancel_placement",
            InputConstants.KEY_X,
            KeyMapping.Category.MISC
    );

    private static boolean collapsed = false;

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_GENERAL_HUD_KEY);
        event.register(OPEN_GENERAL_MENU_KEY);
        event.register(ROTATE_STRUCTURE_KEY);
        event.register(CANCEL_PLACEMENT_KEY);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        while (TOGGLE_GENERAL_HUD_KEY.consumeClick()) {
            collapsed = !collapsed;
        }

        while (OPEN_GENERAL_MENU_KEY.consumeClick()) {
            mc.setScreenAndShow(new GeneralCommandScreen());
        }

        while (ROTATE_STRUCTURE_KEY.consumeClick()) {
            if (StructurePlacementManager.isPlacing()) {
                StructurePlacementManager.rotate();
            }
        }

        while (CANCEL_PLACEMENT_KEY.consumeClick()) {
            if (StructurePlacementManager.isPlacing()) {
                StructurePlacementManager.cancel();
            }
        }

        StructurePlacementManager.onClientTick();
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!StructurePlacementManager.isPlacing()) return;
        if (event.isUseItem()) {
            if (StructurePlacementManager.confirmPlacement()) {
                event.setCanceled(true);
                event.setSwingHand(false);
            }
        }
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (KingdomHudPayload.clientState == null) return;

        GuiGraphicsExtractor gui = event.getGuiGraphics();
        Font font = mc.font;

        int boxHeight = collapsed ? COLLAPSED_HEIGHT : EXPANDED_HEIGHT;
        int x = gui.guiWidth() - Math.round(BOX_WIDTH * SCALE) - MARGIN;
        int y = KingdomHudOverlay.getBottomY() + 4;

        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(SCALE, SCALE);

        // Fundo semitransparente e borda azul (identidade do General)
        gui.fill(0, 0, BOX_WIDTH, boxHeight, 0x6610141D);
        gui.outline(0, 0, BOX_WIDTH, boxHeight, 0x883399FF);

        String toggleKey = "[" + TOGGLE_GENERAL_HUD_KEY.getTranslatedKeyMessage().getString().toUpperCase() + "]";
        gui.text(font, "Comandos do General", 6, 5, 0xFF55CCFF);
        gui.text(font, toggleKey, BOX_WIDTH - 24, 5, 0xFFCCCCCC);

        if (!collapsed) {
            gui.horizontalLine(5, BOX_WIDTH - 6, 15, 0x553399FF);

            if (StructurePlacementManager.isPlacing()) {
                BuildableStructure active = StructurePlacementManager.getActiveStructure();
                gui.text(font, "Ativo: " + active.displayName, 6, 19, 0xFF55FFFF);
                gui.text(font, "Dir: Construir | [R] " + StructurePlacementManager.getRotationDegrees() + "°", 6, 31, 0xFF98FB98);
                gui.text(font, "[X] Cancelar posicionamento", 6, 43, 0xFFFF7777);
            } else {
                String menuKey = "[" + OPEN_GENERAL_MENU_KEY.getTranslatedKeyMessage().getString().toUpperCase() + "]";
                gui.text(font, menuKey + " Criar Estrutura (NBT)", 6, 21, 0xFFFFFFFF);
                gui.text(font, "Mire no chao para construir", 6, 33, 0xFFAAAAAA);
                gui.text(font, "usando o guia azul", 6, 43, 0xFFAAAAAA);
            }
        }

        gui.pose().popMatrix();
    }
}