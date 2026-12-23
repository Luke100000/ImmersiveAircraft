package immersive_aircraft.client.render.entity.renderer.bullet;

import immersive_aircraft.Main;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.TippableArrowRenderer;
import net.minecraft.client.renderer.entity.state.TippableArrowRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.projectile.arrow.Arrow;

/** Vanilla arrow model with the heavy bolt texture, fully lit so it reads in the dark. */
public class HeavyBoltRenderer extends TippableArrowRenderer {
    private static final Identifier TEXTURE = Main.locate("textures/entity/heavy_bolt.png");

    public HeavyBoltRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public void extractRenderState(Arrow entity, TippableArrowRenderState state, float partialTick) {
        super.extractRenderState(entity, state, partialTick);
        state.lightCoords = LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    protected Identifier getTextureLocation(TippableArrowRenderState state) {
        return TEXTURE;
    }

}
