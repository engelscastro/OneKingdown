package grouponekingdown.onekingdown.npc;

import grouponekingdown.onekingdown.Onekingdown;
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

    public static final DeferredHolder<EntityType<?>, EntityType<KingdomGuardEntity>> KINGDOM_GUARD =
            ENTITY_TYPES.register("kingdom_guard", () -> EntityType.Builder
                    .of(KingdomGuardEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.8F)
                    .clientTrackingRange(8)
                    .build(KINGDOM_GUARD_KEY));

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

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(KINGDOM_GUARD.get(), KingdomGuardEntity.createAttributes().build());
        event.put(ORC_NV1.get(), OrcInvasionMob.createOrcAttributes().build());
        event.put(FERA_DO_PANTANO.get(), OrcInvasionMob.createFeraAttributes().build());
        event.put(VERME.get(), OrcInvasionMob.createVermeAttributes().build());
    }
}