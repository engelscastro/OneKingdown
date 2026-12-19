package grouponekingdown.onekingdown.client.renderer;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.client.model.TapeteVoadorModel;
import grouponekingdown.onekingdown.npc.TapeteVoadorEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public class TapeteVoadorRenderer extends MobRenderer<TapeteVoadorEntity, LivingEntityRenderState, TapeteVoadorModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "textures/entity/tapete_voador.png");

    public TapeteVoadorRenderer(EntityRendererProvider.Context context) {
        super(context, new TapeteVoadorModel(context.bakeLayer(TapeteVoadorModel.LAYER_LOCATION)), 0.5F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }

    @Override
    protected boolean shouldShowName(TapeteVoadorEntity entity, double distanceToCameraSq) {
        return entity.hasCustomName() && super.shouldShowName(entity, distanceToCameraSq);
    }
}
