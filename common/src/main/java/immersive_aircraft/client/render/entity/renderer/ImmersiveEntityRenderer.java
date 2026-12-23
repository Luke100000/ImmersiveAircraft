package immersive_aircraft.client.render.entity.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/**
 * Adapts this mod's entity-based renderers to the render-state API. The state keeps the entity and the frame values
 * captured when it is extracted, and {@link #renderImmersive} receives them back at submit time.
 */
public abstract class ImmersiveEntityRenderer<T extends Entity> extends EntityRenderer<T, ImmersiveEntityRenderer.State<T>> {
    public static class State<T extends Entity> extends EntityRenderState {
        public T entity;
        public float yaw;
        public float tickDelta;
    }

    protected ImmersiveEntityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public State<T> createRenderState() {
        return new State<>();
    }

    @Override
    public void extractRenderState(T entity, State<T> state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.entity = entity;
        state.yaw = Mth.rotLerp(partialTick, entity.yRotO, entity.getYRot());
        state.tickDelta = partialTick;
    }

    @Override
    public void submit(State<T> state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState cameraState) {
        renderImmersive(state.entity, state.yaw, state.tickDelta, poseStack, collector, state.lightCoords);
        super.submit(state, poseStack, collector, cameraState);
    }

    /** Renders the entity itself; name tags and leashes are handled by the superclass afterwards. */
    protected abstract void renderImmersive(T entity, float yaw, float tickDelta, PoseStack poseStack, SubmitNodeCollector collector, int packedLight);
}
