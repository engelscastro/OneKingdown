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

public class VermeModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "verme"), "main");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart presad;
    private final ModelPart bbMain;

    public VermeModel(ModelPart root) {
        super(root);
        this.head = root.getChild("head");
        this.body = root.getChild("body");
        this.presad = root.getChild("presad");
        this.bbMain = root.getChild("bb_main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create()
                        .texOffs(0, 30).addBox(-5.0F, -2.5F, -0.5F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F))
                        .texOffs(16, 37).addBox(-4.5F, -2.0F, 5.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(2.0F, 17.5F, 7.0F, 0.0F, -0.5236F, 0.0F));

        head.addOrReplaceChild("presa_r1", CubeListBuilder.create()
                        .texOffs(16, 37).addBox(-1.0F, 0.0F, 0.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-4.0F, -2.0F, 7.5F, 0.0F, 1.1345F, 0.0F));

        partdefinition.addOrReplaceChild("body", CubeListBuilder.create()
                        .texOffs(26, 15).addBox(-3.0F, 3.0F, -3.0F, 6.0F, 6.0F, 6.0F, new CubeDeformation(0.0F))
                        .texOffs(26, 27).addBox(-3.0F, -1.0F, -2.5F, 6.0F, 5.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(28, 0).addBox(-3.0F, -4.5F, -2.25F, 6.0F, 4.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(28, 8).addBox(-3.0F, -7.5F, -1.75F, 6.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(-1, 15).addBox(-3.8F, 9.1F, -4.45F, 7.6F, 8.8F, 7.7F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 16.0F, -6.0F, 1.5708F, 0.0F, 0.0F));

        PartDefinition presad = partdefinition.addOrReplaceChild("presad", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-7.0F, 24.0F, 2.0F, 0.0F, 0.6109F, 0.0F));

        presad.addOrReplaceChild("presa_r2", CubeListBuilder.create()
                        .texOffs(16, 37).addBox(2.0F, 3.0F, -9.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-5.5F, -11.5F, 14.0F, 0.0F, -1.4835F, 0.0F));

        presad.addOrReplaceChild("presa_r3", CubeListBuilder.create()
                        .texOffs(16, 37).addBox(2.0F, 3.0F, -9.5F, 1.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.0F, -11.5F, 21.0F, 0.0F, -0.3927F, 0.0F));

        presad.addOrReplaceChild("presa_r4", CubeListBuilder.create()
                        .texOffs(0, 30).addBox(2.0F, 2.0F, -10.5F, 2.0F, 2.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.0F, -11.0F, 17.0F, 0.0F, -0.2182F, 0.0F));

        PartDefinition bbMain = partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create(),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r1", CubeListBuilder.create()
                        .texOffs(24, 37).addBox(0.0F, -3.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.5F, -2.75F, 13.0F, -1.0036F, 0.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r2", CubeListBuilder.create()
                        .texOffs(24, 37).addBox(0.0F, -3.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.5F, -3.0F, 11.0F, -1.6581F, 0.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r3", CubeListBuilder.create()
                        .texOffs(24, 37).addBox(0.0F, -3.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.5F, -14.5F, 13.0F, -2.0944F, 0.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r4", CubeListBuilder.create()
                        .texOffs(24, 37).addBox(0.0F, -3.0F, 0.0F, 1.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.5F, -13.5F, 10.0F, -1.2217F, 0.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r5", CubeListBuilder.create()
                        .texOffs(16, 30).addBox(-1.0F, -5.0F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -5.0F, 7.0F, -2.138F, 0.0F, 0.0F));

        bbMain.addOrReplaceChild("cube_r6", CubeListBuilder.create()
                        .texOffs(16, 30).addBox(-1.0F, -5.0F, -1.0F, 2.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, -11.0F, 7.0F, -1.0472F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        this.root().yRot = Mth.PI; // gira o modelo inteiro 180 graus

        // Movimento suave de rastejar
        this.body.yRot = Mth.cos(state.walkAnimationPos * 0.8F) * 0.15F * state.walkAnimationSpeed;
    }
}