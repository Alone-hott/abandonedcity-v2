package com.abandonedcities.worldgen;

/**
 * Our own terrain: height of the surface block for every column.
 * It is shaped from the vanilla climate noises (so biomes still match the land), but the
 * relief itself is custom: gentle hills, rivers, mountains in remote areas, and perfectly flat
 * ground where a city or village will stand (smoothly blended, no cliffs).
 */
final class Terrain {
    interface Climate {
        double continents(int x, int z);
        double erosion(int x, int z);
        double weirdness(int x, int z);
    }

    static final int SEA = 63;

    final long seed;
    final Climate climate;
    Layout layout; // set by Layout

    Terrain(long seed, Climate climate) {
        this.seed = seed;
        this.climate = climate;
    }

    static double smooth(double a, double b, double v) {
        double t = (v - a) / (b - a);
        t = t < 0 ? 0 : (t > 1 ? 1 : t);
        return t * t * (3 - 2 * t);
    }

    /** Natural height (before cities/villages flatten it). */
    double base(int x, int z) {
        double c = climate.continents(x, z), e = climate.erosion(x, z), w = climate.weirdness(x, z);
        double pv = -3 * (Math.abs(Math.abs(w) - 2.0 / 3.0) - 1.0 / 3.0);
        double land = smooth(-0.25, 0.08, c);
        double ocean = 56 - Math.max(0, -0.2 - c) * 45;
        double relief = 1 - (e + 1) / 2;
        double hills = Noise.fbm2(seed ^ 0x5EEDL, x / 110.0, z / 110.0, 3) - 0.5;
        double detail = Noise.fbm2(seed ^ 0xD37AL, x / 18.0, z / 18.0, 2) - 0.5;
        double mountain = relief * relief * smooth(0.0, 0.55, c) * (0.75 + 0.5 * Math.max(pv, -0.5));
        double landH = 66 + hills * 16 * (0.3 + relief) + detail * 3 + mountain * 85;
        double riv = smooth(0.11, 0.0, Math.abs(w)) * smooth(-0.1, 0.15, c) * (1 - Math.min(1, mountain * 2.5));
        landH = landH + (60.5 - landH) * riv * 0.92;
        return ocean + (landH - ocean) * land;
    }

    /** Final surface height, with city / village platforms blended in. */
    int height(int x, int z, Layout.ChunkData cd) {
        double h = base(x, z);
        Layout.City c = cd.city();
        if (c != null) {
            int dx = Math.max(Math.max(c.x0() - x, x - (c.x1() - 1)), 0);
            int dz = Math.max(Math.max(c.z0() - z, z - (c.z1() - 1)), 0);
            double d = Math.hypot(dx, dz);
            int m = c.margin();
            if (d < m) {
                double u = d / m;
                double t = u * u * (3 - 2 * u);
                h = c.level() + (h - c.level()) * t;
            }
        }
        for (Layout.Village v : cd.villages()) {
            double d = Math.max(Math.abs(x - v.cx()), Math.abs(z - v.cz())) - Layout.VILLAGE_R;
            if (d < 26) {
                double u = Math.max(d, 0) / 26.0;
                double t = u * u * (3 - 2 * u);
                h = v.level() + (h - v.level()) * t;
            }
        }
        return (int) Math.round(h);
    }
}
