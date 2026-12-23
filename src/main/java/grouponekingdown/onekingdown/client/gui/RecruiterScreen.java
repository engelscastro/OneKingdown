package grouponekingdown.onekingdown.client.gui;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingdomData;
import grouponekingdown.onekingdown.network.HireUnitPayload;
import grouponekingdown.onekingdown.network.UpgradeStructurePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

import java.util.function.BiPredicate;

public class RecruiterScreen extends Screen {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "textures/gui/recruiter_gui.png");

    private static final int GUI_SIZE = 220;

    private final String recruiterRole;
    private final int ores;
    private final int wood;
    private final int food;
    private final int structureLevel;
    private final boolean canUpgrade;
    private final String upgradeLabel;
    private final int upgradeWood;
    private final int upgradeStone;
    private final int upgradeGold;

    private String selectedUnitType;
    private int leftPos;
    private int topPos;

    public RecruiterScreen(String recruiterRole, int ores, int wood, int food,
                           int structureLevel, boolean canUpgrade, String upgradeLabel,
                           int upgradeWood, int upgradeStone, int upgradeGold) {
        super(Component.literal(getTitleForRole(recruiterRole)));
        this.recruiterRole = recruiterRole;
        this.ores = ores;
        this.wood = wood;
        this.food = food;
        this.structureLevel = Math.max(1, structureLevel);
        this.canUpgrade = canUpgrade;
        this.upgradeLabel = upgradeLabel != null ? upgradeLabel : "";
        this.upgradeWood = upgradeWood;
        this.upgradeStone = upgradeStone;
        this.upgradeGold = upgradeGold;
        this.selectedUnitType = defaultUnitForRole(recruiterRole);
    }

    private static String getTitleForRole(String role) {
        return switch (role) {
            case "GUARD" -> "Lider da Guarda";
            case "MINE" -> "Mestre da Mina";
            case "FARM" -> "Mestre das Fazendas";
            case "CARPENTER" -> "Mestre Carpinteiro";
            case "CLERIC" -> "Mestre Clerigo";
            case "MAGE" -> "Mago Mestre";
            case "BUILDER" -> "Construtor Real";
            default -> "Contratacao";
        };
    }

    private static String defaultUnitForRole(String role) {
        return switch (role) {
            case "GUARD" -> "WARRIOR";
            case "MINE" -> "MINER";
            case "FARM" -> "FARMER";
            case "CARPENTER" -> "LUMBERJACK";
            case "CLERIC" -> "CLERIC";
            case "MAGE" -> "MAGE_FIRE";
            default -> "WARRIOR";
        };
    }

    @Override
    protected void init() {
        this.leftPos = (this.width - GUI_SIZE) / 2;
        this.topPos = (this.height - GUI_SIZE) / 2;
        rebuildButtons();
    }

    private void rebuildButtons() {
        this.clearWidgets();

        int contentX = this.leftPos + 20;
        int contentWidth = GUI_SIZE - 40;

        if ("BUILDER".equals(this.recruiterRole)) {
            int y = this.topPos + 74;
            String[][] actions = {
                    {"REPAIR", "Reparar Estruturas Danificadas"},
                    {"CASTLE", "Evoluir Castelo"},
                    {"HOUSE", "Evoluir Casa (+5 Cidadaos)"},
                    {"WALL", "Evoluir Muralha"},
                    {"WATCHTOWER", "Evoluir Torre de Vigia"},
                    {"STABLE", "Evoluir Estabulo"}
            };
            for (int i = 0; i < actions.length; i++) {
                final String key = actions[i][0];
                this.addRenderableWidget(Button.builder(
                        Component.literal(actions[i][1]),
                        btn -> {
                            ClientPacketDistributor.sendToServer(new UpgradeStructurePayload(key));
                            this.onClose();
                        }
                ).bounds(contentX, y + i * 18, contentWidth, 16).build());
            }
            return;
        }

        boolean hasTabs = "GUARD".equals(this.recruiterRole)
                || "CARPENTER".equals(this.recruiterRole)
                || "MAGE".equals(this.recruiterRole);

        if ("GUARD".equals(this.recruiterRole)) {
            int tabW = (contentWidth - 4) / 2;
            this.addRenderableWidget(Button.builder(
                    Component.literal("WARRIOR".equals(selectedUnitType) ? "[Guerreiro]" : "Guerreiro"),
                    btn -> {
                        this.selectedUnitType = "WARRIOR";
                        rebuildButtons();
                    }
            ).bounds(contentX, this.topPos + 74, tabW, 16).build());

            this.addRenderableWidget(Button.builder(
                    Component.literal("ARCHER".equals(selectedUnitType) ? "[Arqueiro]" : "Arqueiro"),
                    btn -> {
                        this.selectedUnitType = "ARCHER";
                        rebuildButtons();
                    }
            ).bounds(contentX + tabW + 4, this.topPos + 74, tabW, 16).build());
        } else if ("CARPENTER".equals(this.recruiterRole)) {
            int tabW = (contentWidth - 4) / 2;
            this.addRenderableWidget(Button.builder(
                    Component.literal("LUMBERJACK".equals(selectedUnitType) ? "[Madeireiro]" : "Madeireiro"),
                    btn -> {
                        this.selectedUnitType = "LUMBERJACK";
                        rebuildButtons();
                    }
            ).bounds(contentX, this.topPos + 74, tabW, 16).build());

            this.addRenderableWidget(Button.builder(
                    Component.literal("BUILDER".equals(selectedUnitType) ? "[Construtor]" : "Construtor"),
                    btn -> {
                        this.selectedUnitType = "BUILDER";
                        rebuildButtons();
                    }
            ).bounds(contentX + tabW + 4, this.topPos + 74, tabW, 16).build());
        } else if ("MAGE".equals(this.recruiterRole)) {
            int gap = 2;
            int tabW = (contentWidth - gap * 3) / 4;
            String[] keys = {"MAGE_FIRE", "MAGE_ICE", "MAGE_LIGHTNING", "MAGE_EARTH"};
            String[] labels = {"Fogo", "Gelo", "Elét.", "Terra"};
            for (int i = 0; i < keys.length; i++) {
                final String key = keys[i];
                String text = key.equals(selectedUnitType) ? "[" + labels[i] + "]" : labels[i];
                this.addRenderableWidget(Button.builder(
                        Component.literal(text),
                        btn -> {
                            this.selectedUnitType = key;
                            rebuildButtons();
                        }
                ).bounds(contentX + i * (tabW + gap), this.topPos + 74, tabW, 16).build());
            }
        }

        boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();
        int maxAllowed = KingdomData.Kingdom.getMaxRecruitLevelForStructure(this.structureLevel);

        int startY = hasTabs ? this.topPos + 92 : this.topPos + 80;
        for (int level = 1; level <= 5; level++) {
            final int lv = level;
            boolean unlocked = isCreative || "BUILDER".equals(this.selectedUnitType)
                    || "MAGE".equals(this.recruiterRole) || lv <= maxAllowed;

            String label = unlocked
                    ? getLevelLabel(this.selectedUnitType, lv)
                    : "§7Nv." + lv + " (Requer Estrutura Nv." + Math.max(1, lv - 1) + ")";

            Button btn = Button.builder(
                    Component.literal(label),
                    b -> {
                        ClientPacketDistributor.sendToServer(
                                new HireUnitPayload(this.recruiterRole, this.selectedUnitType, lv)
                        );
                        this.onClose();
                    }
            ).bounds(contentX, startY + (lv - 1) * 16, contentWidth, 15).build();
            btn.active = unlocked;
            this.addRenderableWidget(btn);
        }

        // Botao Evoluir Estrutura no rodape do pergaminho
        int upgY = startY + 5 * 16 + 3;
        if (this.canUpgrade) {
            StringBuilder costText = new StringBuilder();
            if (upgradeWood > 0) costText.append(upgradeWood).append("M ");
            if (upgradeStone > 0) costText.append(upgradeStone).append("P ");
            if (upgradeGold > 0) costText.append(upgradeGold).append("O");
            String btnText = "§6Evoluir " + upgradeLabel + " (" + costText.toString().trim() + ")";
            this.addRenderableWidget(Button.builder(
                    Component.literal(btnText),
                    b -> {
                        ClientPacketDistributor.sendToServer(new UpgradeStructurePayload(this.recruiterRole));
                        this.onClose();
                    }
            ).bounds(contentX, upgY, contentWidth, 16).build());
        } else {
            Button maxBtn = Button.builder(
                    Component.literal("§7Estrutura no Nivel Maximo (Nv." + this.structureLevel + ")"),
                    b -> {}
            ).bounds(contentX, upgY, contentWidth, 16).build();
            maxBtn.active = false;
            this.addRenderableWidget(maxBtn);
        }
    }

    private String getLevelLabel(String unitType, int level) {
        boolean isCreative = Minecraft.getInstance().player != null && Minecraft.getInstance().player.isCreative();

        String tier;
        if ("CLERIC".equals(unitType)) {
            tier = switch (level) {
                case 1 -> "Novico";
                case 2 -> "Acolito";
                case 3 -> "Padre";
                case 4 -> "Bispo";
                default -> "Cardeal";
            };
        } else if (unitType.startsWith("MAGE_")) {
            tier = switch (level) {
                case 1 -> "Aprendiz";
                case 2 -> "Evocador";
                case 3 -> "Arcanista";
                case 4 -> "Mestre";
                default -> "Arquimago";
            };
        } else {
            tier = switch (level) {
                case 1 -> "ARCHER".equals(unitType) ? "Couro" : "Madeira";
                case 2 -> "ARCHER".equals(unitType) ? "Malha" : "Pedra";
                case 3 -> "Ferro";
                case 4 -> "Diamante";
                case 5 -> "Netherita";
                default -> "Madeira";
            };
        }

        int cost;
        int available;
        String currency;

        switch (level) {
            case 1 -> {
                cost = 15;
                available = this.wood;
                currency = "Mad";
            }
            case 2 -> {
                cost = 30;
                available = countClientMatching(RecruiterScreen::isStoneItem);
                currency = "Pedra";
            }
            case 3 -> {
                cost = 45;
                available = this.ores;
                currency = "Ferro";
            }
            case 4 -> {
                cost = 20;
                available = countClientItem(Items.DIAMOND);
                currency = "Diam";
            }
            default -> {
                cost = 25;
                available = countClientItem(Items.NETHERITE_INGOT);
                currency = "Neth";
            }
        }

        String priceColor = (isCreative || available >= cost) ? "§a" : "§c";
        return "Nv." + level + " " + tier + " - " + priceColor + cost + " " + currency;
    }

    private static int countClientItem(Item target) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.is(target)) total += stack.getCount();
        }
        return total;
    }

    private static int countClientMatching(BiPredicate<Item, String> matcher) {
        var player = Minecraft.getInstance().player;
        if (player == null) return 0;
        int total = 0;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            Item item = stack.getItem();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            if (matcher.test(item, path)) {
                total += stack.getCount();
            }
        }
        return total;
    }

    private static boolean isStoneItem(Item item, String path) {
        return item == Items.COBBLESTONE || item == Items.STONE
                || item == Items.COBBLED_DEEPSLATE || item == Items.DEEPSLATE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gui, int mouseX, int mouseY, float partialTick) {
        gui.blit(TEXTURE, this.leftPos, this.topPos, this.leftPos + GUI_SIZE, this.topPos + GUI_SIZE, 0f, 1f, 0f, 1f);

        int centerX = this.leftPos + GUI_SIZE / 2;
        String headerTitle = "BUILDER".equals(this.recruiterRole)
                ? this.title.getString()
                : this.title.getString() + " (Nv." + this.structureLevel + ")";
        gui.centeredText(this.font, headerTitle, centerX, this.topPos + 51, 0xFF3B2410);

        int stone = countClientMatching(RecruiterScreen::isStoneItem);
        String resources = "Mad:" + wood + "  Pedra:" + stone + "  Ferro:" + ores;
        gui.centeredText(this.font, resources, centerX, this.topPos + 62, 0xFF5A391A);

        super.extractRenderState(gui, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
