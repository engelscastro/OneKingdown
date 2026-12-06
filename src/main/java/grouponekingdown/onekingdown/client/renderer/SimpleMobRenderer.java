package grouponekingdown.onekingdown.client.renderer;

import grouponekingdown.onekingdown.npc.OrcInvasionMob;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;

public class SimpleMobRenderer<M extends EntityModel<LivingEntityRenderState>>
        extends MobRenderer<OrcInvasionMob, LivingEntityRenderState, M> {

    private final Identifier texture;

    public SimpleMobRenderer(EntityRendererProvider.Context context, M model, float shadowRadius, Identifier texture) {
        super(context, model, shadowRadius);
        this.texture = texture;
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public Identifier getTextureLocation(LivingEntityRenderState state) {
        return this.texture;
    }
}