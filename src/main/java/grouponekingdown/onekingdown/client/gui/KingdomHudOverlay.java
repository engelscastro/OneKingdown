package grouponekingdown.onekingdown.kingdom;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;

public class KingdomHudOverlay {

    private static final float SCALE = 0.70f;
    private static final int BOX_WIDTH = 186;
    private static final int EXPANDED_HEIGHT = 88;
    private static final int COLLAPSED_HEIGHT = 18;
    private static final int RANK_HEADER_HEIGHT = 18;
    private static final int RANK_ROW_HEIGHT = 11;
    private static final int RANK_GAP = 4;
    private static final int MARGIN = 5;

    public static final KeyMapping TOGGLE_HUD_KEY = new KeyMapping(
            "key.onekingdown.toggle_hud",
            InputConstants.KEY_H,
            KeyMapping.Category.MISC
    );

    private static boolean collapsed = false;

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_HUD_KEY);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        while (TOGGLE_HUD_KEY.consumeClick()) {
            collapsed = !collapsed;
        }
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        KingdomHudPayload data = KingdomHudPayload.clientState;
        if (data == null) return;

        GuiGraphicsExtractor gui = event.getGuiGraphics();
        Font font = mc.font;

        int boxHeight = collapsed ? COLLAPSED_HEIGHT : EXPANDED_HEIGHT;
        int x = gui.guiWidth() - Math.round(BOX_WIDTH * SCALE) - MARGIN;
        int y = MARGIN;

        gui.pose().pushMatrix();
        gui.pose().translate(x, y);
        gui.pose().scale(SCALE, SCALE);

        // Fundo discreto semitransparente e borda dourada fina
        gui.fill(0, 0, BOX_WIDTH, boxHeight, 0x6610141D);
        gui.outline(0, 0, BOX_WIDTH, boxHeight, 0x77D4AF37);

        // Cabecalho + indicador da tecla de atalho [H]
        String keyLabel = "[" + TOGGLE_HUD_KEY.getTranslatedKeyMessage().getString().toUpperCase() + "]";
        gui.text(font, "Reino Nv." + data.level() + " (Era " + data.tier() + ")", 6, 5, 0xFFFFD700);
        gui.text(font, keyLabel, BOX_WIDTH - 24, 5, 0xFFCCCCCC);

        if (!collapsed) {
            gui.horizontalLine(5, BOX_WIDTH - 6, 15, 0x55D4AF37);

            // Coluna esquerda: Recursos e Mundo
            gui.text(font, "Minerios: " + data.ores(), 6, 19, 0xFF55FFFF);
            gui.text(font, "Madeiras: " + data.wood(), 6, 30, 0xFFDEB887);
            gui.text(font, "Comida:   " + data.food(), 6, 41, 0xFF7CFC00);
            gui.text(font, "Animais:  " + data.animals(), 6, 52, 0xFFFFE4B5);

            int monsterColor = data.monsters() > 0 ? 0xFFFF5555 : 0xFFAAAAAA;
            gui.text(font, "Monstros: " + data.monsters(), 6, 63, monsterColor);

            // Coluna direita: Tropas e Trabalhadores
            gui.text(font, "Guardas:     " + data.guards(), 94, 19, 0xFF6495ED);
            gui.text(font, "Mineiros:    " + data.miners(), 94, 30, 0xFF87CEFA);
            gui.text(font, "Fazendeiros: " + data.farmers(), 94, 41, 0xFF98FB98);
            gui.text(font, "Madeireiros: " + data.lumberjacks(), 94, 52, 0xFFF4A460);
            gui.text(font, "Construtor:  " + data.builders(), 94, 63, 0xFFFFD700);

            // Linha inferior: Limite global de cidadaos
            int citizensColor = data.totalCitizens() >= data.maxCitizens() ? 0xFFFF5555 : 0xFF55FF55;
            gui.text(font, "Cidadaos: " + data.totalCitizens() + "/" + data.maxCitizens(), 6, 75, citizensColor);

            // Painel de Ranking de Evolucao dos Reinos logo abaixo
            List<KingdomHudPayload.RankingEntry> rankings = data.rankings();
            if (rankings != null && !rankings.isEmpty()) {
                int rankY = boxHeight + RANK_GAP;
                int visibleCount = Math.min(5, rankings.size());
                int rankHeight = RANK_HEADER_HEIGHT + (visibleCount * RANK_ROW_HEIGHT) + 4;

                gui.fill(0, rankY, BOX_WIDTH, rankY + rankHeight, 0x6610141D);
                gui.outline(0, rankY, BOX_WIDTH, rankY + rankHeight, 0x77D4AF37);
                gui.text(font, "Ranking de Reinos", 6, rankY + 5, 0xFFFFD700);
                gui.horizontalLine(5, BOX_WIDTH - 6, rankY + 15, 0x55D4AF37);

                for (int i = 0; i < visibleCount; i++) {
                    KingdomHudPayload.RankingEntry entry = rankings.get(i);
                    int rowY = rankY + RANK_HEADER_HEIGHT + (i * RANK_ROW_HEIGHT);

                    String name = entry.ownerName();
                    if (name.length() > 13) {
                        name = name.substring(0, 12) + ".";
                    }

                    int rowColor = entry.isSelf()
                            ? 0xFF55FF55
                            : (i == 0 ? 0xFFFFD700 : 0xFFE0E0E0);

                    String left = (i + 1) + ". " + name;
                    String right = "E" + entry.tier() + " | " + entry.score() + " pts";

                    gui.text(font, left, 6, rowY, rowColor);
                    int rightWidth = font.width(right);
                    gui.text(font, right, BOX_WIDTH - rightWidth - 6, rowY, rowColor);
                }
            }
        }

        gui.pose().popMatrix();
    }

    public static int getBottomY() {
        int totalHeight = collapsed ? COLLAPSED_HEIGHT : EXPANDED_HEIGHT;
        KingdomHudPayload data = KingdomHudPayload.clientState;
        if (!collapsed && data != null && data.rankings() != null && !data.rankings().isEmpty()) {
            int visibleCount = Math.min(5, data.rankings().size());
            totalHeight += RANK_GAP + RANK_HEADER_HEIGHT + (visibleCount * RANK_ROW_HEIGHT) + 4;
        }
        return MARGIN + Math.round(totalHeight * SCALE);
    }
}
