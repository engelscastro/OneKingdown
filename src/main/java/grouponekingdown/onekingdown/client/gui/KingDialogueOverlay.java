package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingDialoguePose;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.List;

public final class KingDialogueOverlay {
    private static final int TEX_W = 1983;
    private static final int TEX_H = 793;
    private static final int BODY_INK_COLOR = 0xFF2B180C;

    private static KingDialoguePose activePose = KingDialoguePose.NORMAL;
    private static String activeTitle = "";
    private static String activeMessage = "";
    private static int remainingTicks = 0;
    private static int totalTicks = 0;

    private KingDialogueOverlay() {}

    /**
     * Exibe o pergaminho do Rei na tela sem pausar o jogo ou travar o cursor.
     *
     * @param pose          NORMAL, EMERGENCY ou COMMAND
     * @param title         Cabecalho curto em destaque (ex: "EMERGENCIA!")
     * @param message       Fala do Rei (quebrada automaticamente dentro do pergaminho)
     * @param durationTicks Duracao em ticks (20 ticks = 1 segundo)
     */
    public static void show(KingDialoguePose pose, String title, String message, int durationTicks) {
        activePose = pose != null ? pose : KingDialoguePose.NORMAL;
        activeTitle = title != null ? title : "";
        activeMessage = message != null ? message : "";
        totalTicks = Math.max(20, durationTicks);
        remainingTicks = totalTicks;
    }

    public static void clear() {
        remainingTicks = 0;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        if (remainingTicks > 0) {
            remainingTicks--;
        }
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (remainingTicks <= 0) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        GuiGraphicsExtractor gui = event.getGuiGraphics();
        Font font = mc.font;

        int screenW = gui.guiWidth();
        int bannerW = Math.min(310, Math.max(210, (int) (screenW * 0.44f)));
        int bannerH = Math.round(bannerW * ((float) TEX_H / (float) TEX_W));

        // Animacao suave de entrada (primeiros 8 ticks) e saida (ultimos 8 ticks)
        int elapsed = totalTicks - remainingTicks;
        float slideFactor = 1.0f;
        if (elapsed < 8) {
            slideFactor = elapsed / 8.0f;
        } else if (remainingTicks < 8) {
            slideFactor = remainingTicks / 8.0f;
        }

        int x = (screenW - bannerW) / 2;
        int targetY = 26; // Abaixo da BossBar de invasao
        int y = (int) (-bannerH + ((targetY + bannerH) * slideFactor));

        Identifier texture = Identifier.fromNamespaceAndPath(Onekingdown.MODID, activePose.texturePath);
        gui.blit(RenderPipelines.GUI_TEXTURED, texture, x, y, 0.0f, 0.0f, bannerW, bannerH, bannerW, bannerH);

        // Area util de escrita dentro do pergaminho (respeita a silhueta e a mao do Rei)
        int textLeft = x + Math.round(bannerW * activePose.textStartRatio);
        int textRight = x + Math.round(bannerW * 0.90f);
        int maxTextW = Math.max(40, textRight - textLeft);

        int textTop = y + Math.round(bannerH * 0.25f);
        int textBottom = y + Math.round(bannerH * 0.80f);

        float scale = bannerW < 250 ? 0.72f : 0.82f;
        int scaledMaxW = Math.max(30, Math.round(maxTextW / scale));

        gui.pose().pushMatrix();
        gui.pose().translate(textLeft, textTop);
        gui.pose().scale(scale, scale);

        int cursorY = 0;
        if (!activeTitle.isEmpty()) {
            gui.text(font, activeTitle, 0, cursorY, activePose.titleColor, false);
            cursorY += 12;
        }

        if (!activeMessage.isEmpty()) {
            List<FormattedCharSequence> lines = font.split(Component.literal(activeMessage), scaledMaxW);
            int maxAllowedY = Math.round((textBottom - textTop) / scale);
            for (FormattedCharSequence line : lines) {
                if (cursorY + 9 > maxAllowedY) break;
                gui.text(font, line, 0, cursorY, BODY_INK_COLOR, false);
                cursorY += 10;
            }
        }

        gui.pose().popMatrix();
    }
}