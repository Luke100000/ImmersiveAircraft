package immersive_aircraft.entity.misc;

import immersive_aircraft.config.Config;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector4f;

public class Trail {
    public final double[] buffer;
    public final int size;
    public final float gray;
    public int lastIndex;
    public int entries;
    public int nullEntries;

    public Trail(int length) {
        this(length, 1.0f);
    }

    public Trail(int length, float gray) {
        buffer = new double[7 * length];
        size = length;
        this.gray = gray;
    }

    public void add(Vector4f first, Vector4f second, float alpha) {
        add(new Vec3(first.x, first.y, first.z), new Vec3(second.x, second.y, second.z), alpha);
    }

    public void add(Vec3 first, Vec3 second, float alpha) {
        if (!Config.getInstance().enableTrails) {
            return;
        }

        if (alpha <= 0.0) {
            nullEntries++;
        } else {
            nullEntries = 0;
        }

        if (nullEntries < size) {
            int i = lastIndex * 7;
            buffer[i] = first.x;
            buffer[i + 1] = first.y;
            buffer[i + 2] = first.z;
            buffer[i + 3] = second.x;
            buffer[i + 4] = second.y;
            buffer[i + 5] = second.z;
            buffer[i + 6] = alpha;
        }

        lastIndex = (lastIndex + 1) % size;
        entries++;
    }
}
