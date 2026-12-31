package grouponekingdown.onekingdown.client.renderer;

import grouponekingdown.onekingdown.Onekingdown;
import grouponekingdown.onekingdown.client.model.DirigivelModel;
import grouponekingdown.onekingdown.npc.DirigivelEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;

public class DirigivelRenderer extends MobRenderer<DirigivelEntity, LivingEntityRenderState, DirigivelModel> {

    private static final Identifier TEXTURE =
            Identifier.fromNamespaceAndPath(Onekingdown.MODID, "textures/entity/dirigivel.png");

    public DirigivelRenderer(EntityRendererProvider.Context context) {
        super(context, new DirigivelModel(context.bakeLayer(DirigivelModel.LAYER_LOCATION)), 2.5F);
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
    protected boolean shouldShowName(DirigivelEntity entity, double distanceToCameraSq) {
        return entity.hasCustomName() && super.shouldShowName(entity, distanceToCameraSq);
    }

    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && mc.player.getVehicle() instanceof DirigivelEntity) {
            if (mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
                event.setDistance(44.0F);
            } else {
                event.setDistance(26.0F);
            }
        }
    }
}
