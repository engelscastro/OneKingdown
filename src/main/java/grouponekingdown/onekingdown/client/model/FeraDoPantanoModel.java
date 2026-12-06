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

public class FeraDoPantanoModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "fera_do_pantano"), "main");

    private final ModelPart head;
    private final ModelPart body;
    private final ModelPart rightArm;
    private final ModelPart leftArm;
    private final ModelPart rightLeg;
    private final ModelPart leftLeg;
    private final ModelPart bbMain;

    public FeraDoPantanoModel(ModelPart root) {
        super(root);
        this.head = root.getChild("Head");
        this.body = root.getChild("Body");
        this.rightArm = root.getChild("RightArm");
        this.leftArm = root.getChild("LeftArm");
        this.rightLeg = root.getChild("RightLeg");
        this.leftLeg = root.getChild("LeftLeg");
        this.bbMain = root.getChild("bb_main");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        partdefinition.addOrReplaceChild("Head", CubeListBuilder.create()
                        .texOffs(32, 0).addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F, new CubeDeformation(0.5F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("Body", CubeListBuilder.create()
                        .texOffs(32, 18).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(16, 32).addBox(-4.0F, 0.0F, -2.0F, 8.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(0.0F, 0.0F, 0.0F));

        PartDefinition rightArm = partdefinition.addOrReplaceChild("RightArm", CubeListBuilder.create()
                        .texOffs(32, 34).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(40, 32).addBox(-3.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F))
                        .texOffs(0, 0).addBox(-2.0F, 8.0F, -7.0F, 1.0F, 1.0F, 14.0F, new CubeDeformation(0.0F))
                        .texOffs(54, 55).addBox(-2.5F, 7.5F, -8.0F, 2.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(-5.0F, 2.0F, 0.0F));

        float[] zOffsets = {-10.25F, -9.75F, -9.25F, -8.75F, -8.25F, -7.75F, -7.25F};
        for (int i = 0; i < zOffsets.length; i++) {
            rightArm.addOrReplaceChild("Azagaia_r" + (i + 1), CubeListBuilder.create()
                            .texOffs(56, 18).addBox(-1.0F, -2.0F, 0.0F, 1.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                    PartPose.offsetAndRotation(-1.0F, 10.0F, zOffsets[i], 0.7418F, 0.0F, 0.0F));
        }

        partdefinition.addOrReplaceChild("LeftArm", CubeListBuilder.create()
                        .texOffs(0, 38).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(48, 48).addBox(-1.0F, -2.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(5.0F, 2.0F, 0.0F));

        partdefinition.addOrReplaceChild("RightLeg", CubeListBuilder.create()
                        .texOffs(16, 38).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 32).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(-1.9F, 12.0F, 0.0F));

        partdefinition.addOrReplaceChild("LeftLeg", CubeListBuilder.create()
                        .texOffs(48, 34).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 48).addBox(-2.0F, 0.0F, -2.0F, 4.0F, 12.0F, 4.0F, new CubeDeformation(0.25F)),
                PartPose.offset(1.9F, 12.0F, 0.0F));

        partdefinition.addOrReplaceChild("bb_main", CubeListBuilder.create()
                        .texOffs(0, 27).addBox(-3.5F, -26.0F, -4.0F, 7.0F, 2.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(30, 0).addBox(-3.5F, -26.0F, -4.0F, 7.0F, 0.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(32, 9).addBox(-3.5F, -28.0F, -4.0F, 7.0F, 0.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 15).addBox(-3.5F, -29.0F, -4.0F, 7.0F, 3.0F, 9.0F, new CubeDeformation(0.0F))
                        .texOffs(20, 54).addBox(-3.5F, -31.0F, -3.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(54, 50).addBox(0.5F, -31.0F, -3.0F, 3.0F, 2.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 54).addBox(-3.5F, -26.1F, -3.9F, 7.0F, 2.0F, 3.0F, new CubeDeformation(-0.1F))
                        .texOffs(32, 50).addBox(-2.0F, -26.1F, -2.1F, 4.0F, 0.0F, 7.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 128, 128);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        this.head.yRot = state.yRot * ((float) Math.PI / 180F);
        this.head.xRot = state.xRot * ((float) Math.PI / 180F);

        float walkPos = state.walkAnimationPos;
        float walkSpeed = state.walkAnimationSpeed;
        this.rightLeg.xRot = Mth.cos(walkPos * 0.6662F) * 1.2F * walkSpeed;
        this.leftLeg.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 1.2F * walkSpeed;
        this.rightArm.xRot = Mth.cos(walkPos * 0.6662F + (float) Math.PI) * 0.9F * walkSpeed;
        this.leftArm.xRot = Mth.cos(walkPos * 0.6662F) * 0.9F * walkSpeed;
    }
}