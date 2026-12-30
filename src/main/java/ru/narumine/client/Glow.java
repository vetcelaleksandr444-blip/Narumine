package ru.narumine.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.joml.Matrix4f;

/** Additive boxes and beams for RenderType.lightning(). */
@OnlyIn(Dist.CLIENT)
final class Glow {
    private final VertexConsumer buffer;
    private final Matrix4f matrix;
    private final float r, g, b, a;

    Glow(VertexConsumer buffer, Matrix4f matrix, int rgb, float alpha) {
        this.buffer = buffer;
        this.matrix = matrix;
        this.r = (rgb >> 16 & 255) / 255f;
        this.g = (rgb >> 8 & 255) / 255f;
        this.b = (rgb & 255) / 255f;
        this.a = alpha;
    }

    /** Both windings are sent; face culling keeps exactly the one that looks at the camera. */
    void quad(Vec3 p, Vec3 q, Vec3 s, Vec3 t) {
        v(p); v(q); v(s); v(t);
        v(t); v(s); v(q); v(p);
    }

    /** A square bar from one point to another, w0 and w1 are the half widths at its ends. */
    void beam(Vec3 from, Vec3 to, double w0, double w1) {
        Vec3 axis = to.subtract(from).normalize();
        Vec3 up = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
        Vec3 u = axis.cross(up).normalize();
        Vec3 w = axis.cross(u).normalize();
        Vec3[] s = {u.add(w), u.subtract(w), u.scale(-1).subtract(w), w.subtract(u)};
        for (int i = 0; i < 4; i++) {
            Vec3 i0 = s[i], i1 = s[(i + 1) % 4];
            quad(from.add(i0.scale(w0)), from.add(i1.scale(w0)), to.add(i1.scale(w1)), to.add(i0.scale(w1)));
        }
    }

    void beam(double x0, double y0, double z0, double x1, double y1, double z1, double w0, double w1) {
        beam(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), w0, w1);
    }

    private void v(Vec3 p) {
        buffer.vertex(matrix, (float) p.x, (float) p.y, (float) p.z).color(r, g, b, a).endVertex();
    }
}
