package grouponekingdown.onekingdown;

import com.mojang.logging.LogUtils;
import grouponekingdown.onekingdown.client.KingdomSoundManager;
import grouponekingdown.onekingdown.client.StructurePlacementManager;
import grouponekingdown.onekingdown.client.gui.GeneralCommandOverlay;
import grouponekingdown.onekingdown.client.gui.KingDialogueOverlay;
import grouponekingdown.onekingdown.client.gui.KingdomMinimapOverlay;
import grouponekingdown.onekingdown.client.map.WorldMapCache;
import grouponekingdown.onekingdown.client.model.DirigivelModel;
import grouponekingdown.onekingdown.client.model.DrowModel;
import grouponekingdown.onekingdown.client.model.EscorpiaoDrowModel;
import grouponekingdown.onekingdown.client.model.FeraDoPantanoModel;
import grouponekingdown.onekingdown.client.model.OrcNv1Model;
import grouponekingdown.onekingdown.client.model.TapeteVoadorModel;
import grouponekingdown.onekingdown.client.model.VermeModel;
import grouponekingdown.onekingdown.client.renderer.DirigivelRenderer;
import grouponekingdown.onekingdown.client.renderer.KingdomGuardRenderer;
import grouponekingdown.onekingdown.client.renderer.KingdomHumanoidRenderer;
import grouponekingdown.onekingdown.client.renderer.SimpleMobRenderer;
import grouponekingdown.onekingdown.client.renderer.TapeteVoadorRenderer;
import grouponekingdown.onekingdown.invasion.InvasionCommand;
import grouponekingdown.onekingdown.invasion.InvasionManager;
import grouponekingdown.onekingdown.kingdom.KingdomEvents;
import grouponekingdown.onekingdown.kingdom.KingdomHudOverlay;
import grouponekingdown.onekingdown.kingdom.KingdomHudPayload;
import grouponekingdown.onekingdown.npc.ModEntities;
import grouponekingdown.onekingdown.sound.ModSounds;
import grouponekingdown.onekingdown.structure.ProgressiveStructureBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

@Mod(Onekingdown.MODID)
public class Onekingdown {
    public static final String MODID = "onekingdown";
    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<Block> EXAMPLE_BLOCK = BLOCKS.registerSimpleBlock("example_block", props -> props.mapColor(MapColor.STONE));
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", props -> props.food(new FoodProperties.Builder().alwaysEdible().nutrition(1).saturationModifier(2f).build()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.onekingdown"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> EXAMPLE_ITEM.get().getDefaultInstance())
            .displayItems((parameters, output) -> output.accept(EXAMPLE_ITEM.get()))
            .build());

    public Onekingdown(IEventBus modEventBus, ModContainer modContainer) {
        modEventBus.addListener(this::commonSetup);
        modEventBus.addListener(KingdomHudPayload::registerPayloads);
        modEventBus.addListener(ModEntities::registerAttributes);

        BLOCKS.register(modEventBus);
        ITEMS.register(modEventBus);
        CREATIVE_MODE_TABS.register(modEventBus);
        ModEntities.ENTITY_TYPES.register(modEventBus);
        ModSounds.SOUND_EVENTS.register(modEventBus);

        NeoForge.EVENT_BUS.register(this);

        // Registro explicito do sistema de reinos, salas, NPCs, respawn e comandos
        LOGGER.info("Registrando sistema de reinos OneKingdown...");
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onServerStarting);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onServerStopping);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onServerTick);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onEntityInteract);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onPlayerLoggedIn);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onPlayerRespawn);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onBlockBreak);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onBlockPlace);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onRegisterCommands);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onLivingDeath);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onLivingIncomingDamage);
        NeoForge.EVENT_BUS.addListener(KingdomEvents::onMobSpawnPositionCheck);

        // Registro do sistema de invasoes e construcao progressiva
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent event) ->
                InvasionCommand.register(event.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post event) -> {
            InvasionManager.tick(event.getServer().overworld());
            ProgressiveStructureBuilder.tick(event.getServer().overworld());
        });

        NeoForge.EVENT_BUS.addListener((ServerStartingEvent event) -> InvasionManager.reset());
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> InvasionManager.reset());

        modEventBus.addListener(this::addCreative);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.logDirtBlock) LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        if (Config.magicNumberIntroduction != null) LOGGER.info(Config.magicNumberIntroduction + Config.magicNumber);
        if (Config.items != null) Config.items.forEach((item) -> LOGGER.info("ITEM >> {}", item.toString()));
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) event.accept(EXAMPLE_BLOCK_ITEM);
    }

    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        LOGGER.info("HELLO from server starting");
    }

    @EventBusSubscriber(modid = MODID, value = Dist.CLIENT)
    public static class ClientModEvents {
        @SubscribeEvent
        public static void onRegisterKeys(RegisterKeyMappingsEvent event) {
            KingdomHudOverlay.onRegisterKeyMappings(event);
            KingdomMinimapOverlay.onRegisterKeyMappings(event);
            GeneralCommandOverlay.onRegisterKeyMappings(event);
        }

        @SubscribeEvent
        public static void onRegisterLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
            event.registerLayerDefinition(OrcNv1Model.LAYER_LOCATION, OrcNv1Model::createBodyLayer);
            event.registerLayerDefinition(FeraDoPantanoModel.LAYER_LOCATION, FeraDoPantanoModel::createBodyLayer);
            event.registerLayerDefinition(VermeModel.LAYER_LOCATION, VermeModel::createBodyLayer);
            event.registerLayerDefinition(DrowModel.LAYER_LOCATION, DrowModel::createBodyLayer);
            event.registerLayerDefinition(EscorpiaoDrowModel.LAYER_LOCATION, EscorpiaoDrowModel::createBodyLayer);
            event.registerLayerDefinition(TapeteVoadorModel.LAYER_LOCATION, TapeteVoadorModel::createBodyLayer);
            event.registerLayerDefinition(DirigivelModel.LAYER_LOCATION, DirigivelModel::createBodyLayer);
        }

        @SubscribeEvent
        public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
            event.registerEntityRenderer(ModEntities.KINGDOM_GUARD.get(), KingdomGuardRenderer::new);

            event.registerEntityRenderer(ModEntities.KINGDOM_KING.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/rei.png")));

            // Renderizadores dos Mestres, Clerigo e Magos Elementais (skins 64x64)
            event.registerEntityRenderer(ModEntities.MASTER_GUARD.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_guarda.png")));

            event.registerEntityRenderer(ModEntities.MASTER_MINE.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_mina.png")));

            event.registerEntityRenderer(ModEntities.MASTER_FARM.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_fazenda.png")));

            event.registerEntityRenderer(ModEntities.MASTER_CARPENTER.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_carpinteiro.png")));

            event.registerEntityRenderer(ModEntities.MASTER_CLERIC.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_clerigo.png")));

            event.registerEntityRenderer(ModEntities.KINGDOM_CLERIC.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/clerigo.png")));

            event.registerEntityRenderer(ModEntities.MASTER_MAGE.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mestre_mago.png")));

            event.registerEntityRenderer(ModEntities.MAGE_FIRE.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mago_fogo.png")));

            event.registerEntityRenderer(ModEntities.MAGE_ICE.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mago_gelo.png")));

            event.registerEntityRenderer(ModEntities.MAGE_LIGHTNING.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mago_eletrico.png")));

            event.registerEntityRenderer(ModEntities.MAGE_EARTH.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/mago_terra.png")));

            event.registerEntityRenderer(ModEntities.ORC_NV1.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new OrcNv1Model(ctx.bakeLayer(OrcNv1Model.LAYER_LOCATION)),
                            0.6F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/orc_nv1.png")));

            event.registerEntityRenderer(ModEntities.FERA_DO_PANTANO.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new FeraDoPantanoModel(ctx.bakeLayer(FeraDoPantanoModel.LAYER_LOCATION)),
                            0.5F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/fera_do_pantano.png")));

            event.registerEntityRenderer(ModEntities.VERME.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new VermeModel(ctx.bakeLayer(VermeModel.LAYER_LOCATION)),
                            0.4F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/verme.png")));

            event.registerEntityRenderer(ModEntities.DROW_1.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new DrowModel(ctx.bakeLayer(DrowModel.LAYER_LOCATION)),
                            0.5F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/drow.png")));

            event.registerEntityRenderer(ModEntities.DROW_2.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new DrowModel(ctx.bakeLayer(DrowModel.LAYER_LOCATION)),
                            0.5F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/drow2.png")));

            event.registerEntityRenderer(ModEntities.DROW_3.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new DrowModel(ctx.bakeLayer(DrowModel.LAYER_LOCATION)),
                            0.5F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/drow3.png")));

            event.registerEntityRenderer(ModEntities.ESCORPIAO_DROW.get(), ctx ->
                    new SimpleMobRenderer<>(ctx, new EscorpiaoDrowModel(ctx.bakeLayer(EscorpiaoDrowModel.LAYER_LOCATION)),
                            0.9F, Identifier.fromNamespaceAndPath(MODID, "textures/entity/escorpiao_drown.png")));

            event.registerEntityRenderer(ModEntities.TAPETE_VOADOR.get(), TapeteVoadorRenderer::new);
            event.registerEntityRenderer(ModEntities.DIRIGIVEL.get(), DirigivelRenderer::new);

            // Renderizadores dos 5 Herois das Divindades (skins 64x64)
            event.registerEntityRenderer(ModEntities.HERO_MYSTRA.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/hero_mystra.png")));

            event.registerEntityRenderer(ModEntities.HERO_KELEMVOR.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/hero_kelemvor.png")));

            event.registerEntityRenderer(ModEntities.HERO_SILVANUS.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/hero_silvanus.png")));

            event.registerEntityRenderer(ModEntities.HERO_TEMPUS.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/hero_tempus.png")));

            event.registerEntityRenderer(ModEntities.HERO_TORM.get(), ctx ->
                    new KingdomHumanoidRenderer<>(ctx, Identifier.fromNamespaceAndPath(MODID, "textures/entity/hero_torm.png")));
        }

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event) {
            LOGGER.info("HELLO FROM CLIENT SETUP");
            LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
            NeoForge.EVENT_BUS.addListener(KingdomHudOverlay::onRenderGui);
            NeoForge.EVENT_BUS.addListener(KingdomHudOverlay::onClientTick);
            NeoForge.EVENT_BUS.addListener(GeneralCommandOverlay::onRenderGui);
            NeoForge.EVENT_BUS.addListener(GeneralCommandOverlay::onClientTick);
            NeoForge.EVENT_BUS.addListener(GeneralCommandOverlay::onInteraction);
            NeoForge.EVENT_BUS.addListener(StructurePlacementManager::onSubmitCustomGeometry);
            NeoForge.EVENT_BUS.addListener(KingdomMinimapOverlay::onRenderGui);
            NeoForge.EVENT_BUS.addListener(KingdomMinimapOverlay::onClientTick);
            NeoForge.EVENT_BUS.addListener(KingDialogueOverlay::onRenderGui);
            NeoForge.EVENT_BUS.addListener(KingDialogueOverlay::onClientTick);
            NeoForge.EVENT_BUS.addListener(WorldMapCache::onClientTick);
            NeoForge.EVENT_BUS.addListener(KingdomSoundManager::onClientTick);
            NeoForge.EVENT_BUS.addListener(DirigivelRenderer::onCameraDistance);
        }
    }
}
