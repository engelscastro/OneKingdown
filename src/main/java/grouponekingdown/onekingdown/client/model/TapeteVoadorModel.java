package grouponekingdown.onekingdown.client.model;

import grouponekingdown.onekingdown.Onekingdown;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public class TapeteVoadorModel extends EntityModel<LivingEntityRenderState> {

    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "tapete_voador"), "main");

    private final ModelPart cape;
    private final ModelPart bb_main;

    public TapeteVoadorModel(ModelPart root) {
        super(root);
        this.cape = root.getChild("cape");
        this.bb_main = root.getChild("bb_main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition cape = partdefinition.addOrReplaceChild(
                "cape",
                CubeListBuilder.create(),
                PartPose.offset(0.0F, 8.0F, 0.5F)
        );

        cape.addOrReplaceChild(
                "cape_r1",
                CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-5.0F, -16.0F, -0.5F, 10.0F, 16.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 9.0F, -6.5F, -1.5708F, 0.0F, 0.0F)
        );

        partdefinition.addOrReplaceChild(
                "bb_main",
                CubeListBuilder.create()
                        .texOffs(0, 17)
                        .addBox(-5.0F, -9.0F, -6.0F, 10.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 24.0F, 0.0F)
        );

        return LayerDefinition.create(meshdefinition, 32, 32);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);

        // Flutuacao suave continua do tapete
        float bob = Mth.sin(state.ageInTicks * 0.14F) * 0.7F;
        this.cape.y = 8.0F + bob;
        this.bb_main.y = 24.0F + bob;

        // Leve ondulacao na parte de tecido do tapete
        this.cape.xRot = Mth.sin(state.ageInTicks * 0.22F) * 0.06F;
    }
}
