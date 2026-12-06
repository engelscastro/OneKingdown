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

public class OrcNv1Model extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "orc_nv1"), "main");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;

    public OrcNv1Model(ModelPart root) {
        super(root);
        this.head = root.getChild("Head");
        this.body = root.getChild("Body");
        this.rightArm = root.getChild("RightArm");
        this.leftArm = root.getChild("LeftArm");
        this.rightLeg = root.getChild("RightLeg");
        this.leftLeg = root.getChild("LeftLeg");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition head = partdefinition.addOrReplaceChild("Head", CubeListBuilder.create()
                        .texOffs(38, 26).addBox(-4.48F, -19.12F, -4.52F, 9.0F, 9.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(26, 73).addBox(-4.48F, -14.12F, -6.52F, 9.0F, 4.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F))
                        .texOffs(40, 23).addBox(-3.25F, -15.0F, -5.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(46, 23).addBox(2.5F, -15.0F, -5.0F, 1.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(48, 62).addBox(-1.5F, -16.0F, -6.0F, 3.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 29).addBox(-2.0F, -15.0F, -6.25F, 4.0F, 1.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        head.addOrReplaceChild("Orelhae_r1", CubeListBuilder.create()
                        .texOffs(48, 72).addBox(0.0F, -3.0F, -2.0F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(5.0F, -18.0F, 4.0F, 0.2618F, 1.0472F, 0.0F));

        head.addOrReplaceChild("Orelhad_r1", CubeListBuilder.create()
                        .texOffs(48, 66).addBox(-1.0F, -3.0F, -2.0F, 1.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-5.0F, -18.0F, 4.0F, 0.2182F, -0.9163F, 0.0F));

        PartDefinition body = partdefinition.addOrReplaceChild("Body", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-7.23F, -10.56F, -2.26F, 15.0F, 21.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(52, 23).addBox(-1.0F, 6.0F, -3.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        body.addOrReplaceChild("Barriga_r1", CubeListBuilder.create()
                        .texOffs(40, 0).addBox(-1.0F, -5.0F, -1.0F, 11.0F, 8.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-4.5F, 2.0F, -3.0F, -0.2618F, 0.0F, 0.0F));

        body.addOrReplaceChild("Peitoral_r1", CubeListBuilder.create()
                        .texOffs(20, 52).addBox(-1.0F, -2.0F, -1.0F, 5.0F, 5.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(20, 45).addBox(-8.25F, -2.0F, -1.0F, 5.0F, 5.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(2.5F, -7.0F, -3.0F, -0.2618F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("RightArm", CubeListBuilder.create()
                        .texOffs(0, 45).addBox(-3.52F, 1.19F, -2.26F, 5.0F, 12.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(40, 32).addBox(1.0F, 7.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(40, 12).addBox(-4.0F, -3.5F, -2.75F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
                        .texOffs(24, 62).addBox(-4.0F, 12.5F, -2.75F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 33).addBox(-2.25F, 13.25F, -10.5F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 33).addBox(-2.5F, 13.25F, 6.5F, 3.0F, 4.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 23).addBox(-2.25F, 12.25F, -12.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 23).addBox(-2.25F, 16.25F, -12.0F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 23).addBox(-2.5F, 12.5F, 4.75F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(74, 23).addBox(-2.5F, 16.25F, 4.75F, 3.0F, 2.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 26).addBox(-2.0F, 14.25F, -10.0F, 2.0F, 2.0F, 17.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-9.0F, -7.0F, 0.0F));

        partdefinition.addOrReplaceChild("LeftArm", CubeListBuilder.create()
                        .texOffs(38, 44).addBox(3.04F, 1.94F, -2.26F, 5.0F, 13.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(48, 48).addBox(-1.0F, 8.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(0, 62).addBox(3.0F, -2.5F, -2.75F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F))
                        .texOffs(64, 12).addBox(3.0F, 13.5F, -2.75F, 6.0F, 5.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(5.0F, -8.0F, 0.0F));

        partdefinition.addOrReplaceChild("RightLeg", CubeListBuilder.create()
                        .texOffs(58, 44).addBox(-4.737F, -1.5F, -2.26F, 6.0F, 10.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(70, 0).addBox(-5.5F, 8.5F, -2.75F, 7.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));

        partdefinition.addOrReplaceChild("LeftLeg", CubeListBuilder.create()
                        .texOffs(58, 59).addBox(-3.493F, -1.5F, -2.26F, 6.0F, 10.0F, 5.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 48).addBox(-5.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(0, 73).addBox(-3.55F, 8.75F, -2.75F, 7.0F, 3.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offset(4.9F, 12.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        this.head.yRot = state.yRot * ((float) Math.PI / 180F);
        this.head.xRot = state.xRot * ((float) Math.PI / 180F);

        float walkPos = state.walkAnimationPos;
        float walkSpeed = state.walkAnimationSpeed;
        this.rightLeg.xRot = Mth.cos(walkPos * 0.6662F) * 1.1F * walkSpeed;
        this.leftLeg.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 1.1F * walkSpeed;
        this.rightArm.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 0.8F * walkSpeed;
        this.leftArm.xRot = Mth.cos(walkPos * 0.6662F) * 0.8F * walkSpeed;
    }
}