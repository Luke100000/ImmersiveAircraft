package immersive_aircraft.client.hud;

import immersive_aircraft.Main;
import immersive_aircraft.config.Config;
import immersive_aircraft.entity.EngineVehicle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * War Thunder style flight HUD in the top-left corner.
 *
 * <pre>
 * THR   85
 * SPD  342
 * ALT 1204
 * RALT 156
 * </pre>
 *
 * <ul>
 *   <li><b>THR</b> throttle lever position, from {@code EngineVehicle#getEngineTarget()}.</li>
 *   <li><b>SPD</b> airspeed in km/h: {@code getDeltaMovement().length() * 20 * 3.6}.</li>
 *   <li><b>ALT</b> altitude, the entity Y coordinate.</li>
 *   <li><b>RALT</b> radar altitude = altitude minus the ground height below, clamped at 0.</li>
 * </ul>
 *
 * <p><b>Values refresh at 24 Hz, not every frame.</b> 24 Hz is well past the point where the
 * eye can follow a changing digit, so anything faster is waste. <b>Drawing still happens every
 * frame</b> though: Minecraft clears and redraws the GUI each frame, so the cached strings are
 * submitted again, just without recomputing values, widths or components.
 *
 * <p><b>ALT and RALT are smoothed for display.</b> In level flight the hull Y still breathes
 * slightly as lift and gravity balance out, and {@code getHeight} returns whole blocks, so it
 * jumps by one whenever the aircraft crosses a block boundary. Smoothing converges
 * exponentially against real elapsed time, so a dropped frame cannot make it jump either.
 *
 * <p>The font comes from {@code font/wt_hud.json} and is selected through {@code Style#withFont}.
 * The file is JetBrains Mono NL (SIL OFL 1.1); the JSON also carries a {@code minecraft:default}
 * reference as a fallback, so a failed font load degrades to the vanilla font instead of
 * rendering nothing.
 */
public final class WtFlightHud {
    private WtFlightHud() {
    }

    private static final ResourceLocation FONT_ID = Main.locate("wt_hud");
    private static final Style STYLE = Style.EMPTY.withFont(FONT_ID);

    private static final int COLOR = FastColor.ARGB32.color(255, 255, 255, 255);
    /** Colour of the throttle reading and the WEP tag while the afterburner is lit. */
    private static final int WEP_COLOR = FastColor.ARGB32.color(255, 255, 88, 88);

    /** Distance from the left and top screen edges, in GUI pixels. */
    private static final int X = 15;
    private static final int Y = 15;
    private static final int LINE = 12;
    /** Values are right-aligned to this x, so the four numbers share a left edge. */
    private static final int VALUE_RIGHT = X + 56;
    /** Small gap between the throttle number and the WEP tag. */
    private static final int TAG_GAP = 3;

    /** Value refresh interval: 24 Hz. */
    private static final long UPDATE_INTERVAL_NS = 1_000_000_000L / 24;
    /** Smoothing time constant lambda (per second), converted to a factor for the actual interval. */
    private static final double SMOOTH_LAMBDA = 8.0;

    private static final Component L_THR = Component.literal("THR").withStyle(STYLE);
    private static final Component L_SPD = Component.literal("SPD").withStyle(STYLE);
    private static final Component L_ALT = Component.literal("ALT").withStyle(STYLE);
    private static final Component L_RALT = Component.literal("RALT").withStyle(STYLE);
    private static final Component TAG_WEP = Component.literal("WEP").withStyle(STYLE);

    // -- Cached once per 24 Hz refresh -------------------------------------------
    private static Component thrText = Component.empty();
    private static Component spdText = Component.empty();
    private static Component altText = Component.empty();
    private static Component raltText = Component.empty();
    private static int thrColor = COLOR;
    private static boolean wepLit;
    private static int thrWidth;
    private static int spdWidth;
    private static int altWidth;
    private static int raltWidth;

    private static double altSmooth = Double.NaN;
    private static double raltSmooth = Double.NaN;
    private static int lastVehicleId = -1;
    private static long lastUpdateNs;

    public static void render(GuiGraphics graphics, Minecraft client, float partialTick, EngineVehicle vehicle) {
        if (!Config.getInstance().showWtFlightHud) {
            return;
        }
        if (client.player == null || client.player.getRootVehicle() != vehicle) {
            return;
        }

        // The overlay is wired with DeltaTracker#getGameTimeDeltaTicks() (the frame delta, about
        // 1.0), not the 0..1 partial tick, so sample the real one here.
        partialTick = client.getTimer().getGameTimeDeltaPartialTick(false);

        if (vehicle.getId() != lastVehicleId) {
            // Switched aircraft: drop the smoothing state so the new altitude is not
            // interpolated from the previous one.
            lastVehicleId = vehicle.getId();
            altSmooth = Double.NaN;
            raltSmooth = Double.NaN;
            lastUpdateNs = 0L;
        }

        long now = System.nanoTime();
        long elapsed = now - lastUpdateNs;
        if (elapsed >= UPDATE_INTERVAL_NS) {
            lastUpdateNs = now;
            // Clamp the first interval (and any long stall) so the smoothing factor stays sane.
            update(client.font, vehicle, partialTick, Math.min(elapsed, 250_000_000L) / 1e9);
        }

        Font font = client.font;
        draw(graphics, font, L_THR, thrText, thrWidth, Y, thrColor);
        draw(graphics, font, L_SPD, spdText, spdWidth, Y + LINE, COLOR);
        draw(graphics, font, L_ALT, altText, altWidth, Y + LINE * 2, COLOR);
        draw(graphics, font, L_RALT, raltText, raltWidth, Y + LINE * 3, COLOR);

        // The tag sits to the right of the number so the reading itself never shifts.
        if (wepLit) {
            graphics.drawString(font, TAG_WEP, VALUE_RIGHT + TAG_GAP, Y, WEP_COLOR, false);
        }
    }

    /** Runs once per 1/24 s: sample, smooth, build the strings and measure them. */
    private static void update(Font font, EngineVehicle vehicle, float partialTick, double dt) {
        double altitude = vehicle.getY(partialTick);
        int groundY = vehicle.level().getHeight(
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                vehicle.getBlockX(), vehicle.getBlockZ());

        double k = 1.0 - Math.exp(-SMOOTH_LAMBDA * dt);
        altSmooth = smooth(altSmooth, altitude, k);
        raltSmooth = smooth(raltSmooth, Math.max(0.0, altitude - groundY), k);

        int thr = Math.round(vehicle.getEngineTarget() * 100.0f);
        boolean wep = thr > 100;
        int spd = (int) Math.round(vehicle.getDeltaMovement().length() * 20.0 * 3.6);
        int alt = (int) Math.round(altSmooth);
        int ralt = (int) Math.round(raltSmooth);

        // Past 100% the reading turns red and a WEP tag is drawn after it.
        thrText = value(thr);
        thrColor = wep ? WEP_COLOR : COLOR;
        wepLit = wep;
        spdText = value(spd);
        altText = value(alt);
        raltText = value(ralt);

        thrWidth = font.width(thrText);
        spdWidth = font.width(spdText);
        altWidth = font.width(altText);
        raltWidth = font.width(raltText);
    }

    private static Component value(int v) {
        return Component.literal(Integer.toString(v)).withStyle(STYLE);
    }

    private static double smooth(double current, double target, double k) {
        if (Double.isNaN(current)) {
            return target;
        }
        return current + (target - current) * k;
    }

    private static void draw(GuiGraphics graphics, Font font, Component label, Component value,
                             int width, int y, int color) {
        graphics.drawString(font, label, X, y, COLOR, false);
        graphics.drawString(font, value, VALUE_RIGHT - width, y, color, false);
    }
}
