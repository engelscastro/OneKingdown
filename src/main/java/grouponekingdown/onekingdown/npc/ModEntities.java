package grouponekingdown.onekingdown.npc;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.kingdom.KingdomDeity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModEntities {

    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, Onekingdown.MODID);

    public static final ResourceKey<EntityType<?>> KINGDOM_GUARD_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "kingdom_guard")
    );

    public static final ResourceKey<EntityType<?>> KINGDOM_KING_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "kingdom_king")
    );

    public static final ResourceKey<EntityType<?>> MASTER_GUARD_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_guarda")
    );

    public static final ResourceKey<EntityType<?>> MASTER_MINE_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_mina")
    );

    public static final ResourceKey<EntityType<?>> MASTER_FARM_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_fazenda")
    );

    public static final ResourceKey<EntityType<?>> MASTER_CARPENTER_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_carpinteiro")
    );

    public static final ResourceKey<EntityType<?>> MASTER_CLERIC_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_clerigo")
    );

    public static final ResourceKey<EntityType<?>> KINGDOM_CLERIC_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "clerigo")
    );

    public static final ResourceKey<EntityType<?>> MASTER_MAGE_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mestre_mago")
    );

    public static final ResourceKey<EntityType<?>> MAGE_FIRE_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mago_fogo")
    );

    public static final ResourceKey<EntityType<?>> MAGE_ICE_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mago_gelo")
    );

    public static final ResourceKey<EntityType<?>> MAGE_LIGHTNING_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mago_eletrico")
    );

    public static final ResourceKey<EntityType<?>> MAGE_EARTH_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "mago_terra")
    );

    public static final ResourceKey<EntityType<?>> ORC_NV1_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "orc_nv1")
    );

    public static final ResourceKey<EntityType<?>> FERA_DO_PANTANO_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "fera_do_pantano")
    );

    public static final ResourceKey<EntityType<?>> VERME_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "verme")
    );

    public static final ResourceKey<EntityType<?>> DROW_1_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "drow_1")
    );

    public static final ResourceKey<EntityType<?>> DROW_2_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "drow_2")
    );

    public static final ResourceKey<EntityType<?>> DROW_3_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "drow_3")
    );

    public static final ResourceKey<EntityType<?>> ESCORPIAO_DROW_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "escorpiao_drow")
    );

    public static final ResourceKey<EntityType<?>> TAPETE_VOADOR_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "tapete_voador")
    );

    public static final ResourceKey<EntityType<?>> DIRIGIVEL_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "dirigivel")
    );

    public static final ResourceKey<EntityType<?>> HERO_MYSTRA_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "hero_mystra")
    );

    public static final ResourceKey<EntityType<?>> HERO_KELEMVOR_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "hero_kelemvor")
    );

    public static final ResourceKey<EntityType<?>> HERO_SILVANUS_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "hero_silvanus")
    );

    public static final ResourceKey<EntityType<?>> HERO_TEMPUS_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "hero_tempus")
    );

    public static final ResourceKey<EntityType<?>> HERO_TORM_KEY = ResourceKey.create(
            Registries.ENTITY_TYPE,
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "hero_torm")
    );

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomGuardEntity>> KINGDOM_GUARD =
            ENTITY_TYPES.register("kingdom_guard", () -> EntityType.Builder
                    .of(KingdomGuardEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(KINGDOM_GUARD_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> KINGDOM_KING =
            ENTITY_TYPES.register("kingdom_king", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(KINGDOM_KING_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_GUARD =
            ENTITY_TYPES.register("mestre_guarda", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_GUARD_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_MINE =
            ENTITY_TYPES.register("mestre_mina", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_MINE_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_FARM =
            ENTITY_TYPES.register("mestre_fazenda", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_FARM_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_CARPENTER =
            ENTITY_TYPES.register("mestre_carpinteiro", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_CARPENTER_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_CLERIC =
            ENTITY_TYPES.register("mestre_clerigo", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_CLERIC_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> KINGDOM_CLERIC =
            ENTITY_TYPES.register("clerigo", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(KINGDOM_CLERIC_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomNpcEntity>> MASTER_MAGE =
            ENTITY_TYPES.register("mestre_mago", () -> EntityType.Builder
                    .of(KingdomNpcEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MASTER_MAGE_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomMageEntity>> MAGE_FIRE =
            ENTITY_TYPES.register("mago_fogo", () -> EntityType.Builder
                    .of(KingdomMageEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MAGE_FIRE_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomMageEntity>> MAGE_ICE =
            ENTITY_TYPES.register("mago_gelo", () -> EntityType.Builder
                    .of(KingdomMageEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MAGE_ICE_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomMageEntity>> MAGE_LIGHTNING =
            ENTITY_TYPES.register("mago_eletrico", () -> EntityType.Builder
                    .of(KingdomMageEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MAGE_LIGHTNING_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomMageEntity>> MAGE_EARTH =
            ENTITY_TYPES.register("mago_terra", () -> EntityType.Builder
                    .of(KingdomMageEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(MAGE_EARTH_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> ORC_NV1 =
            ENTITY_TYPES.register("orc_nv1", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.9F, 2.3F)
                    .clientTrackingRange(8)
                    .build(ORC_NV1_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> FERA_DO_PANTANO =
            ENTITY_TYPES.register("fera_do_pantano", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.7F, 1.95F)
                    .clientTrackingRange(8)
                    .build(FERA_DO_PANTANO_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> VERME =
            ENTITY_TYPES.register("verme", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.75F, 0.7F)
                    .clientTrackingRange(8)
                    .build(VERME_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> DROW_1 =
            ENTITY_TYPES.register("drow_1", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(DROW_1_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> DROW_2 =
            ENTITY_TYPES.register("drow_2", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(DROW_2_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> DROW_3 =
            ENTITY_TYPES.register("drow_3", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(8)
                    .build(DROW_3_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<OrcInvasionMob>> ESCORPIAO_DROW =
            ENTITY_TYPES.register("escorpiao_drow", () -> EntityType.Builder
                    .of(OrcInvasionMob::new, MobCategory.MONSTER)
                    .sized(1.6F, 1.4F)
                    .clientTrackingRange(8)
                    .build(ESCORPIAO_DROW_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<TapeteVoadorEntity>> TAPETE_VOADOR =
            ENTITY_TYPES.register("tapete_voador", () -> EntityType.Builder
                    .of(TapeteVoadorEntity::new, MobCategory.MISC)
                    .sized(1.1F, 0.5F)
                    .clientTrackingRange(10)
                    .build(TAPETE_VOADOR_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DirigivelEntity>> DIRIGIVEL =
            ENTITY_TYPES.register("dirigivel", () -> EntityType.Builder
                    .of(DirigivelEntity::new, MobCategory.MISC)
                    .sized(9.0F, 4.0F)
                    .clientTrackingRange(16)
                    .build(DIRIGIVEL_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DeityHeroEntity>> HERO_MYSTRA =
            ENTITY_TYPES.register("hero_mystra", () -> EntityType.Builder
                    .of(DeityHeroEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(10)
                    .build(HERO_MYSTRA_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DeityHeroEntity>> HERO_KELEMVOR =
            ENTITY_TYPES.register("hero_kelemvor", () -> EntityType.Builder
                    .of(DeityHeroEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(10)
                    .build(HERO_KELEMVOR_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DeityHeroEntity>> HERO_SILVANUS =
            ENTITY_TYPES.register("hero_silvanus", () -> EntityType.Builder
                    .of(DeityHeroEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(10)
                    .build(HERO_SILVANUS_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DeityHeroEntity>> HERO_TEMPUS =
            ENTITY_TYPES.register("hero_tempus", () -> EntityType.Builder
                    .of(DeityHeroEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(10)
                    .build(HERO_TEMPUS_KEY));

    public static final DeferredHolder<EntityType<?>, EntityType<DeityHeroEntity>> HERO_TORM =
            ENTITY_TYPES.register("hero_torm", () -> EntityType.Builder
                    .of(DeityHeroEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.85F)
                    .clientTrackingRange(10)
                    .build(HERO_TORM_KEY));

    public static EntityType<DeityHeroEntity> getHeroTypeForDeity(KingdomDeity deity) {
        return switch (deity) {
            case MYSTRA -> HERO_MYSTRA.get();
            case KELEMVOR -> HERO_KELEMVOR.get();
            case SILVANUS -> HERO_SILVANUS.get();
            case TEMPUS -> HERO_TEMPUS.get();
            case TORM -> HERO_TORM.get();
        };
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(KINGDOM_GUARD.get(), KingdomGuardEntity.createAttributes().build());
        event.put(KINGDOM_KING.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_GUARD.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_MINE.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_FARM.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_CARPENTER.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_CLERIC.get(), KingdomNpcEntity.createAttributes().build());
        event.put(KINGDOM_CLERIC.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MASTER_MAGE.get(), KingdomNpcEntity.createAttributes().build());
        event.put(MAGE_FIRE.get(), KingdomMageEntity.createAttributes().build());
        event.put(MAGE_ICE.get(), KingdomMageEntity.createAttributes().build());
        event.put(MAGE_LIGHTNING.get(), KingdomMageEntity.createAttributes().build());
        event.put(MAGE_EARTH.get(), KingdomMageEntity.createAttributes().build());
        event.put(ORC_NV1.get(), OrcInvasionMob.createOrcAttributes().build());
        event.put(FERA_DO_PANTANO.get(), OrcInvasionMob.createFeraAttributes().build());
        event.put(VERME.get(), OrcInvasionMob.createVermeAttributes().build());
        event.put(DROW_1.get(), OrcInvasionMob.createDrowAttributes().build());
        event.put(DROW_2.get(), OrcInvasionMob.createDrowAttributes().build());
        event.put(DROW_3.get(), OrcInvasionMob.createDrowAttributes().build());
        event.put(ESCORPIAO_DROW.get(), OrcInvasionMob.createEscorpiaoAttributes().build());
        event.put(TAPETE_VOADOR.get(), TapeteVoadorEntity.createAttributes().build());
        event.put(DIRIGIVEL.get(), DirigivelEntity.createAttributes().build());
        event.put(HERO_MYSTRA.get(), DeityHeroEntity.createAttributes().build());
        event.put(HERO_KELEMVOR.get(), DeityHeroEntity.createAttributes().build());
        event.put(HERO_SILVANUS.get(), DeityHeroEntity.createAttributes().build());
        event.put(HERO_TEMPUS.get(), DeityHeroEntity.createAttributes().build());
        event.put(HERO_TORM.get(), DeityHeroEntity.createAttributes().build());
    }
}
