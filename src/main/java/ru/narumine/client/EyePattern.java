package ru.narumine.client;

import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

/**
 * Original procedural eye designs, drawn as triangles in a unit circle (y down).
 * The same code draws them on the face and on the screen.
 */
@OnlyIn(Dist.CLIENT)
public final class EyePattern {
    public interface Canvas {
        /** layer: 0 is the back, higher numbers are drawn on top. */
        void triangle(int layer, float ax, float ay, float bx, float by, float cx, float cy, int argb);
    }

    private static final int DARK = 0xFF12000A, WHITE = 0xFFFFF0F0;

    public static int color(int stage) {
        return stage == 6 ? 0x8A2BE2 : stage == 0 ? 0xB0303A : 0xDC143C;
    }

    public static void draw(Canvas c, int stage, float spin) {
        int iris = 0xFF000000 | color(stage);
        polygon(c, 0, 0, 0, 1f, 24, 0, DARK);
        polygon(c, 1, 0, 0, 0.88f, 24, 0, iris);
        switch (stage) {
            case 1, 2, 3 -> {
                // A square pupil with one blade for every level.
                polygon(c, 2, 0, 0, 0.26f, 4, spin, DARK);
                for (int i = 0; i < stage; i++) blade(c, 3, spin + i * turn(stage), 0.34f, 0.82f, 0.22f, DARK);
            }
            case 4 -> {
                // Four curved blades.
                for (int i = 0; i < 4; i++) {
                    float a = spin + i * turn(4);
                    blade(c, 2, a, 0.05f, 0.84f, 0.34f, DARK);
                    blade(c, 2, a + 0.45f, 0.45f, 0.84f, 0.16f, DARK);
                }
                polygon(c, 3, 0, 0, 0.14f, 4, -spin, WHITE);
            }
            case 5 -> {
                // Two crossed squares and eight spikes.
                polygon(c, 2, 0, 0, 0.62f, 4, spin, DARK);
                polygon(c, 2, 0, 0, 0.62f, 4, spin + turn(8), DARK);
                for (int i = 0; i < 8; i++) blade(c, 3, spin + turn(16) + i * turn(8), 0.55f, 0.86f, 0.1f, DARK);
                polygon(c, 4, 0, 0, 0.3f, 8, -spin, iris);
                polygon(c, 5, 0, 0, 0.13f, 4, -spin, DARK);
            }
            case 6 -> {
                // Nested hexagons with six studs.
                polygon(c, 2, 0, 0, 0.74f, 6, spin, DARK);
                polygon(c, 3, 0, 0, 0.64f, 6, spin, iris);
                polygon(c, 4, 0, 0, 0.4f, 6, -spin, DARK);
                polygon(c, 5, 0, 0, 0.3f, 6, -spin, iris);
                polygon(c, 6, 0, 0, 0.1f, 6, spin, DARK);
                for (int i = 0; i < 6; i++) dot(c, 7, spin + i * turn(6), 0.52f, 0.075f, DARK);
            }
            case 7 -> {
                // Triangles with nine studs.
                polygon(c, 2, 0, 0, 0.66f, 3, spin, DARK);
                polygon(c, 3, 0, 0, 0.66f, 3, spin + turn(6), DARK);
                polygon(c, 4, 0, 0, 0.3f, 3, -spin, iris);
                polygon(c, 5, 0, 0, 0.12f, 3, -spin, DARK);
                for (int i = 0; i < 9; i++) dot(c, 6, -spin + i * turn(9), 0.76f, 0.075f, WHITE);
            }
            default -> {
                // Shin: a plus-shaped seal.
                for (int i = 0; i < 4; i++) blade(c, 2, spin + i * turn(4), 0f, 0.78f, 0.14f, DARK);
                polygon(c, 3, 0, 0, 0.18f, 4, spin + turn(8), WHITE);
            }
        }
    }

    private static float turn(int n) { return (float) (Math.PI * 2 / n); }

    private static void polygon(Canvas c, int layer, float cx, float cy, float r, int sides, float rotation, int argb) {
        for (int i = 0; i < sides; i++) {
            float a = rotation + i * turn(sides), b = rotation + (i + 1) * turn(sides);
            c.triangle(layer, cx, cy, cx + cos(a) * r, cy + sin(a) * r, cx + cos(b) * r, cy + sin(b) * r, argb);
        }
    }

    private static void blade(Canvas c, int layer, float angle, float from, float to, float width, int argb) {
        float px = -sin(angle) * width, py = cos(angle) * width;
        float bx = cos(angle) * from, by = sin(angle) * from;
        c.triangle(layer, bx + px, by + py, cos(angle) * to, sin(angle) * to, bx - px, by - py, argb);
    }

    private static void dot(Canvas c, int layer, float angle, float distance, float r, int argb) {
        polygon(c, layer, cos(angle) * distance, sin(angle) * distance, r, 8, 0, argb);
    }

    private static float cos(float a) { return (float) Math.cos(a); }

    private static float sin(float a) { return (float) Math.sin(a); }
}
