package com.abandonedcities.worldgen;

/** Stateless deterministic hash-based random numbers: same inputs always give the same output. */
final class Rng {
    private Rng() {}

    static long h(long seed, long a, long b, long c) {
        long x = seed + a * 0x9E3779B97F4A7C15L + b * 0xC2B2AE3D27D4EB4FL + c * 0x165667B19E3779F9L;
        x ^= x >>> 33;
        x *= 0xFF51AFD7ED558CCDL;
        x ^= x >>> 33;
        x *= 0xC4CEB9FE1A85EC53L;
        x ^= x >>> 33;
        return x;
    }

    /** Uniform double in [0, 1). */
    static double d(long seed, long a, long b, long c) {
        return (h(seed, a, b, c) >>> 11) * (1.0 / (1L << 53));
    }
}
