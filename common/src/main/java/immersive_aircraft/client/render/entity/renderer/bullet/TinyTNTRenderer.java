package immersive_aircraft.client.render.entity.renderer.bullet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import immersive_aircraft.client.render.entity.renderer.ImmersiveEntityRenderer;
import immersive_aircraft.entity.bullet.TinyTNT;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TntMinecartRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;

public class TinyTNTRenderer extends ImmersiveEntityRenderer<TinyTNT> {
    private final BlockModelResolver blockModelResolver;

    public TinyTNTRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.2f;
        this.blockModelResolver = context.getBlockModelResolver();
    }

    @Override
    protected void renderImmersive(TinyTNT entity, float entityYaw, float partialTicks, PoseStack matrixStack, SubmitNodeCollector buffer, int packedLight) {
        matrixStack.pushPose();
        matrixStack.translate(0.0, 0.5, 0.0);
        int i = entity.getFuse();
        if ((float)i - partialTicks + 1.0f < 10.0f) {
            float f = 1.0f - ((float)i - partialTicks + 1.0f) / 10.0f;
            f = Mth.clamp(f, 0.0f, 1.0f);
            f *= f;
            f *= f;
            float g = 1.0f + f * 0.3f;
            matrixStack.scale(g, g, g);
        }
        matrixStack.scale(0.375f, 0.375f, 0.375f);
        matrixStack.mulPose(Axis.YP.rotationDegrees(-90.0f));
        matrixStack.translate(-0.5, -0.5, 0.5);
        matrixStack.mulPose(Axis.YP.rotationDegrees(90.0f));
        BlockModelRenderState tnt = new BlockModelRenderState();
        blockModelResolver.update(tnt, Blocks.TNT.defaultBlockState(), BlockDisplayContext.create());
        TntMinecartRenderer.submitWhiteSolidBlock(tnt, matrixStack, buffer, packedLight, i / 5 % 2 == 0, OverlayTexture.NO_OVERLAY);
        matrixStack.popPose();
    }

    public Identifier getTextureLocation(TinyTNT entity) {
        return TextureAtlas.LOCATION_BLOCKS;
    }
}

