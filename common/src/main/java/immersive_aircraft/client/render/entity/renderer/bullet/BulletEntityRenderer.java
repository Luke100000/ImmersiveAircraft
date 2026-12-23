package immersive_aircraft.client.render.entity.renderer.bullet;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import immersive_aircraft.Main;
import immersive_aircraft.client.render.entity.renderer.ImmersiveEntityRenderer;
import immersive_aircraft.entity.bullet.BulletEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public class BulletEntityRenderer<T extends BulletEntity> extends ImmersiveEntityRenderer<T> {
    private static final Identifier TEXTURE = Main.locate("textures/entity/bullet.png");
    private static final RenderType RENDER_TYPE = RenderTypes.entityCutout(TEXTURE, false);
    private static final float VISUAL_SCALE = 1.6f;

    public BulletEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    protected void renderImmersive(T entity, float entityYaw, float partialTicks, PoseStack matrixStack, SubmitNodeCollector buffer, int packedLight) {
        matrixStack.pushPose();
        // Slightly larger than the hitbox-scale so the tracer is readable at distance.
        float scale = entity.getScale() * VISUAL_SCALE;
        matrixStack.scale(scale, scale, scale);
        matrixStack.translate(0.0, 0.5, 0.0);
        matrixStack.mulPose(this.entityRenderDispatcher.camera.rotation());
        matrixStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        buffer.submitCustomGeometry(matrixStack, RENDER_TYPE, (pose, vertexConsumer) -> {
            Matrix4f matrix4f = pose.pose();
            Matrix3f matrix3f = pose.normal();
            // The tracer glows, so it ignores the surrounding light and stays visible in dark areas.
            vertex(vertexConsumer, matrix4f, matrix3f, LightCoordsUtil.FULL_BRIGHT, 0.0f, 0.0f, 0.0f, 1.0f);
            vertex(vertexConsumer, matrix4f, matrix3f, LightCoordsUtil.FULL_BRIGHT, 1.0f, 0.0f, 1.0f, 1.0f);
            vertex(vertexConsumer, matrix4f, matrix3f, LightCoordsUtil.FULL_BRIGHT, 1.0f, 1.0f, 1.0f, 0.0f);
            vertex(vertexConsumer, matrix4f, matrix3f, LightCoordsUtil.FULL_BRIGHT, 0.0f, 1.0f, 0.0f, 0.0f);
        });
        matrixStack.popPose();
    }

    private static void vertex(VertexConsumer vertexConsumer, Matrix4f matrix4f, Matrix3f matrix3f, int light, float x, float y, float u, float v) {
        Vector3f n = matrix3f.transform(new Vector3f(0.0f, 1.0f, 0.0f));
        vertexConsumer.addVertex(matrix4f, x - 0.5f, y - 0.5f, 0.0f)
                .setColor(255, 255, 255, 255)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(n.x(), n.y(), n.z());
    }

    public Identifier getTextureLocation(T entity) {
        return TEXTURE;
    }
}
