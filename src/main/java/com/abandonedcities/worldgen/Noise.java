package com.abandonedcities.worldgen;

/** Cheap deterministic value noise (no Minecraft dependencies). Results are in [0, 1). */
final class Noise {
    private Noise() {}

    private static double sm(double t) { return t * t * (3 - 2 * t); }
    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    static double value2(long seed, double x, double z) {
        int x0 = (int) Math.floor(x), z0 = (int) Math.floor(z);
        double fx = sm(x - x0), fz = sm(z - z0);
        double a = Rng.d(seed, x0, z0, 0), b = Rng.d(seed, x0 + 1, z0, 0);
        double c = Rng.d(seed, x0, z0 + 1, 0), d = Rng.d(seed, x0 + 1, z0 + 1, 0);
        return lerp(lerp(a, b, fx), lerp(c, d, fx), fz);
    }

    static double fbm2(long seed, double x, double z, int octaves) {
        double sum = 0, amp = 1, norm = 0, f = 1;
        for (int i = 0; i < octaves; i++) {
            sum += value2(seed + i * 131L, x * f, z * f) * amp;
            norm += amp;
            amp *= 0.5;
            f *= 2;
        }
        return sum / norm;
    }

    static double value3(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = sm(x - x0), fy = sm(y - y0), fz = sm(z - z0);
        double[][] c = new double[2][2];
        for (int dz = 0; dz < 2; dz++) {
            for (int dy = 0; dy < 2; dy++) {
                c[dz][dy] = lerp(Rng.d(seed, x0, y0 + dy, z0 + dz), Rng.d(seed, x0 + 1, y0 + dy, z0 + dz), fx);
            }
        }
        return lerp(lerp(c[0][0], c[0][1], fy), lerp(c[1][0], c[1][1], fy), fz);
    }
}
