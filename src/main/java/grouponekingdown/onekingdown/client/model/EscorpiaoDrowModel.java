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

public class EscorpiaoDrowModel extends EntityModel<LivingEntityRenderState> {
    public static final ModelLayerLocation LAYER_LOCATION =
            new ModelLayerLocation(Identifier.fromNamespaceAndPath(Onekingdown.MODID, "escorpiao_drow"), "main");

    private final ModelPart patasEsquerda;
    private final ModelPart pataD;
    private final ModelPart pincae;

    public EscorpiaoDrowModel(ModelPart root) {
        super(root);
        this.patasEsquerda = root.getChild("PatasEsquerda");
        this.pataD = root.getChild("PataD");
        this.pincae = root.getChild("pincae");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        partdefinition.addOrReplaceChild("body1", CubeListBuilder.create()
                        .texOffs(0, 50).addBox(-5.92F, -5.32F, -8.04F, 12.0F, 9.0F, 11.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 14.88F, -10.64F));

        partdefinition.addOrReplaceChild("body2", CubeListBuilder.create()
                        .texOffs(0, 0).addBox(-8.88F, -5.28F, -7.6F, 18.0F, 12.0F, 15.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 11.84F, 0.0F));

        partdefinition.addOrReplaceChild("body3", CubeListBuilder.create()
                        .texOffs(46, 50).addBox(-4.44F, -5.5096F, -3.2515F, 9.0F, 9.0F, 13.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(0.0F, 14.88F, 9.12F, 0.2182F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body4", CubeListBuilder.create()
                        .texOffs(66, 0).addBox(-2.69F, -5.1418F, -5.52F, 7.0F, 7.0F, 13.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.75F, 11.88F, 21.12F, 0.5236F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body5", CubeListBuilder.create()
                        .texOffs(52, 72).addBox(-2.19F, -6.7716F, -8.2671F, 6.0F, 5.0F, 8.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.75F, 2.88F, 33.62F, 1.0036F, 0.0F, 0.0F));

        PartDefinition body6 = partdefinition.addOrReplaceChild("body6", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-0.75F, -6.87F, 37.62F, 1.6144F, 0.0F, 0.0F));

        body6.addOrReplaceChild("body6_r1", CubeListBuilder.create()
                        .texOffs(80, 72).addBox(-0.44F, -8.349F, -0.3924F, 5.0F, 4.0F, 9.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-1.25F, -2.32F, -9.12F, 0.0002F, -0.0038F, -0.0872F));

        partdefinition.addOrReplaceChild("body7", CubeListBuilder.create()
                        .texOffs(52, 85).addBox(-1.69F, -15.1901F, -7.8668F, 5.0F, 4.0F, 9.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.75F, -18.37F, 35.37F, 2.2253F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body8", CubeListBuilder.create()
                        .texOffs(58, 98).addBox(-1.69F, -18.0474F, -3.5906F, 5.0F, 4.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.75F, -26.62F, 26.12F, 2.8798F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body9", CubeListBuilder.create()
                        .texOffs(80, 91).addBox(-1.69F, -18.0474F, -3.5906F, 5.0F, 7.0F, 6.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-0.75F, -25.12F, 20.12F, 2.8798F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body10", CubeListBuilder.create()
                        .texOffs(120, 98).addBox(-1.69F, -18.0474F, 0.4094F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.5F, -23.37F, 20.12F, 2.8798F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body11", CubeListBuilder.create()
                        .texOffs(120, 102).addBox(-1.69F, -18.2896F, 1.7828F, 1.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.5F, -23.37F, 18.37F, 3.0543F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("body12", CubeListBuilder.create()
                        .texOffs(46, 95).addBox(-1.69F, -18.2896F, 1.7828F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(1.5F, -22.37F, 17.37F, 3.0543F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("PatasEsquerda", CubeListBuilder.create()
                        .texOffs(90, 62).addBox(12.7016F, -8.4129F, -1.0F, 13.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(90, 56).addBox(12.7016F, -8.4129F, 6.0F, 13.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(106, 0).addBox(13.0071F, -8.78F, 15.25F, 7.0F, 3.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-4.0F, 26.25F, -4.25F, 0.0F, 0.0F, -0.5672F));

        partdefinition.addOrReplaceChild("PatasEsquerda2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-4.0F, 26.25F, 3.75F, 0.0F, 0.0F, -0.5672F));

        PartDefinition patasEsquerda3 = partdefinition.addOrReplaceChild("PatasEsquerda3", CubeListBuilder.create()
                        .texOffs(92, 42).addBox(15.3228F, -26.7297F, 0.0F, 13.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-22.25F, 10.0F, 11.75F, 0.0F, 0.0F, 1.0036F));

        patasEsquerda3.addOrReplaceChild("cube_r1", CubeListBuilder.create()
                        .texOffs(92, 46).addBox(-5.3585F, 2.525F, 6.0F, 13.0F, 2.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 95).addBox(-5.3585F, 2.525F, -1.0F, 13.0F, 2.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(20.9429F, -34.7226F, -15.25F, 0.0F, 0.0F, 0.1309F));

        patasEsquerda3.addOrReplaceChild("bone", CubeListBuilder.create(),
                PartPose.offset(20.9429F, -34.7226F, -15.25F));

        PartDefinition patafE = partdefinition.addOrReplaceChild("patafE", CubeListBuilder.create()
                        .texOffs(18, 101).addBox(13.6523F, 7.2278F, 11.75F, 5.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(19.0F, 4.0F, 0.5F, 0.0F, 0.0F, 1.3526F));

        patafE.addOrReplaceChild("cube_r2", CubeListBuilder.create()
                        .texOffs(112, 88).addBox(1.7886F, -0.0194F, 6.0F, 7.0F, 1.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(114, 16).addBox(1.7886F, -0.0194F, -1.0F, 7.0F, 1.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(10.9893F, 3.2696F, -3.5F, 0.0F, 0.0F, 0.1309F));

        PartDefinition pataD = partdefinition.addOrReplaceChild("PataD", CubeListBuilder.create(),
                PartPose.offset(23.0F, 5.0F, 0.0F));

        pataD.addOrReplaceChild("cube_r3", CubeListBuilder.create()
                        .texOffs(96, 118).addBox(0.0F, 2.0F, -1.0F, 1.0F, 6.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-35.75F, 11.55F, 13.1F, 0.0F, 0.0F, 0.2182F));

        pataD.addOrReplaceChild("cube_r4", CubeListBuilder.create()
                        .texOffs(106, 6).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-30.5F, 4.3F, 12.6F, 0.0F, 0.0F, 0.48F));

        pataD.addOrReplaceChild("cube_r5", CubeListBuilder.create()
                        .texOffs(56, 108).addBox(-1.0F, 0.0F, -2.0F, 3.0F, 7.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-26.0F, 8.75F, 13.0F, 0.0F, 0.0F, 2.1817F));

        pataD.addOrReplaceChild("cube_r6", CubeListBuilder.create()
                        .texOffs(92, 118).addBox(0.0F, 0.0F, -1.0F, 1.0F, 8.0F, 1.0F, new CubeDeformation(0.0F))
                        .texOffs(62, 118).addBox(0.0F, 0.0F, 6.0F, 1.0F, 8.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-42.75F, 11.55F, -3.4F, 0.0F, 0.0F, 0.0873F));

        pataD.addOrReplaceChild("cube_r7", CubeListBuilder.create()
                        .texOffs(92, 104).addBox(-1.0F, 0.0F, -1.0F, 2.0F, 12.0F, 2.0F, new CubeDeformation(0.0F))
                        .texOffs(48, 104).addBox(-1.0F, 0.0F, 6.0F, 2.0F, 12.0F, 2.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-38.5F, 2.3F, -3.9F, 0.0F, 0.0F, 0.3491F));

        pataD.addOrReplaceChild("cube_r8", CubeListBuilder.create()
                        .texOffs(80, 104).addBox(-1.0F, 0.0F, -2.0F, 3.0F, 12.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(36, 104).addBox(-1.0F, 0.0F, 5.0F, 3.0F, 12.0F, 3.0F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-29.0F, 8.75F, -3.5F, 0.0F, 0.0F, 2.2689F));

        partdefinition.addOrReplaceChild("bone2", CubeListBuilder.create(),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        PartDefinition pincae = partdefinition.addOrReplaceChild("pincae", CubeListBuilder.create()
                        .texOffs(98, 20).addBox(9.08F, -14.44F, -10.68F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 27).addBox(17.08F, -14.44F, -27.68F, 3.0F, 3.0F, 20.0F, new CubeDeformation(0.0F))
                        .texOffs(0, 70).addBox(14.0068F, -17.4624F, -28.4996F, 6.48F, 10.08F, 7.92F, new CubeDeformation(0.0F))
                        .texOffs(30, 98).addBox(-11.58F, -14.44F, -10.68F, 11.0F, 3.0F, 3.0F, new CubeDeformation(0.0F))
                        .texOffs(46, 27).addBox(-11.58F, -14.44F, -27.68F, 3.0F, 3.0F, 20.0F, new CubeDeformation(0.0F))
                        .texOffs(26, 72).addBox(-11.9868F, -17.4624F, -28.4996F, 6.48F, 10.08F, 7.92F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-4.25F, 27.5F, -5.0F, -0.2618F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body4_r1", CubeListBuilder.create()
                        .texOffs(102, 103).addBox(-2.16F, -0.6624F, -13.4496F, 2.16F, 5.04F, 7.92F, new CubeDeformation(0.0F))
                        .texOffs(102, 91).addBox(23.8336F, -0.6624F, -13.4496F, 2.16F, 5.04F, 7.92F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -15.9F, -19.73F, -0.1309F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body5_r1", CubeListBuilder.create()
                        .texOffs(0, 119).addBox(-2.16F, -0.6624F, -9.8496F, 2.16F, 3.6F, 4.32F, new CubeDeformation(0.0F))
                        .texOffs(68, 115).addBox(23.8336F, -0.6624F, -9.8496F, 2.16F, 3.6F, 4.32F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -18.42F, -27.29F, 0.1309F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body6_r2", CubeListBuilder.create()
                        .texOffs(100, 115).addBox(-2.16F, -0.6624F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F))
                        .texOffs(114, 6).addBox(23.8336F, -0.6624F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -20.04F, -30.89F, 0.5236F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body6_r3", CubeListBuilder.create()
                        .texOffs(114, 115).addBox(-2.16F, -0.6624F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F))
                        .texOffs(112, 80).addBox(23.8336F, -0.6624F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -16.62F, -27.29F, 0.0436F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body7_r1", CubeListBuilder.create()
                        .texOffs(120, 90).addBox(-2.16F, 0.7776F, -11.2896F, 2.16F, 2.88F, 2.88F, new CubeDeformation(0.0F))
                        .texOffs(120, 68).addBox(23.8336F, 0.7776F, -11.2896F, 2.16F, 2.88F, 2.88F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -14.82F, -29.09F, -0.1309F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body8_r1", CubeListBuilder.create()
                        .texOffs(120, 94).addBox(-2.16F, -3.6576F, -11.2896F, 2.16F, 2.88F, 2.88F, new CubeDeformation(0.0F))
                        .texOffs(40, 119).addBox(23.8336F, -3.6576F, -11.2896F, 2.16F, 2.88F, 2.88F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -8.5F, -27.84F, 0.3927F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body7_r2", CubeListBuilder.create()
                        .texOffs(14, 116).addBox(-2.16F, -2.9376F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F))
                        .texOffs(0, 111).addBox(23.8336F, -2.9376F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -6.9F, -27.29F, 0.2182F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body7_r3", CubeListBuilder.create()
                        .texOffs(48, 118).addBox(-2.16F, -2.9376F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F))
                        .texOffs(108, 72).addBox(23.3336F, -2.9376F, -10.5696F, 2.16F, 3.6F, 5.04F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.4168F, -1.94F, -28.81F, -0.3927F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body6_r4", CubeListBuilder.create()
                        .texOffs(28, 119).addBox(-2.16F, -2.9376F, -9.8496F, 2.16F, 3.6F, 4.32F, new CubeDeformation(0.0F))
                        .texOffs(68, 108).addBox(23.8336F, -2.9376F, -9.8496F, 2.16F, 3.6F, 4.32F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -5.64F, -25.49F, 0.1309F, 0.0F, 0.0F));

        pincae.addOrReplaceChild("body5_r2", CubeListBuilder.create()
                        .texOffs(18, 104).addBox(-2.16F, -4.3776F, -13.4496F, 2.16F, 5.04F, 7.92F, new CubeDeformation(0.0F))
                        .texOffs(0, 99).addBox(23.8336F, -4.3776F, -13.4496F, 2.16F, 5.04F, 7.92F, new CubeDeformation(0.0F)),
                PartPose.offsetAndRotation(-7.6668F, -10.86F, -19.73F, 0.48F, 0.0F, 0.0F));

        partdefinition.addOrReplaceChild("olhos", CubeListBuilder.create()
                        .texOffs(80, 119).addBox(-2.92F, -15.44F, -15.68F, 1.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(0.0F, 24.0F, 0.0F));

        partdefinition.addOrReplaceChild("olhos2", CubeListBuilder.create()
                        .texOffs(80, 119).addBox(-2.92F, -15.44F, -15.68F, 1.0F, 2.0F, 4.0F, new CubeDeformation(0.0F)),
                PartPose.offset(6.0F, 24.0F, 0.0F));

        partdefinition.addOrReplaceChild("olhos3", CubeListBuilder.create()
                        .texOffs(108, 80).addBox(-2.92F, -15.44F, -12.68F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(4.0F, 24.0F, 2.0F));

        partdefinition.addOrReplaceChild("olhos4", CubeListBuilder.create()
                        .texOffs(108, 80).addBox(-2.92F, -15.44F, -12.68F, 1.0F, 2.0F, 1.0F, new CubeDeformation(0.0F)),
                PartPose.offset(2.0F, 24.0F, 2.0F));

        return LayerDefinition.create(meshdefinition, 256, 256);
    }

    @Override
    public void setupAnim(LivingEntityRenderState state) {
        super.setupAnim(state);
        float walk = Mth.cos(state.walkAnimationPos * 0.8F) * 0.12F * state.walkAnimationSpeed;
        this.patasEsquerda.yRot = walk;
        this.pataD.yRot = -walk;
        this.pincae.xRot = -0.2618F + Mth.sin(state.walkAnimationPos * 0.5F) * 0.08F * state.walkAnimationSpeed;
    }
}