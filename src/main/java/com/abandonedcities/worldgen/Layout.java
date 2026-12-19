package com.abandonedcities.worldgen;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The deterministic plan of the whole world (pure function of the seed + terrain):
 * one site per 2000x2000 cell may hold a city (small / medium / giant), neighbouring cities are
 * joined by a curved highway, and a village stands beside every highway.
 * Cities have a hierarchical road grid (avenues + streets), irregular parcels and zoning.
 */
final class Layout {
    static final int CELL = 2000;
    static final int HW_HALF = 6;      // highway half width
    static final int VILLAGE_R = 22;
    static final int SMALL = 0, MEDIUM = 1, GIANT = 2;

    static final int K_BLDG = 0, K_SHOPS = 1, K_SUPER = 2, K_HOUSES = 3, K_WARE = 4,
            K_PARK = 5, K_LOT = 6, K_GARAGE = 7, K_PLAZA = 8;

    final long seed;
    final Terrain terrain;
    private final ConcurrentHashMap<Long, Optional<City>> cities = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Optional<Highway>> highways = new ConcurrentHashMap<>();

    Layout(long seed, Terrain terrain) {
        this.seed = seed;
        this.terrain = terrain;
        terrain.layout = this;
    }

    // ------------------------------------------------------------------ records

    record Lake(int cx, int cz, int rx, int rz, double phase) {
        boolean contains(int x, int z, int pad) {
            double dx = (x - cx) / (double) (rx + pad), dz = (z - cz) / (double) (rz + pad);
            double q = dx * dx + dz * dz;
            if (q > 1.6) return false;
            double ang = Math.atan2(dz, dx);
            double r = 1.0 + 0.12 * Math.sin(3 * ang + phase) + 0.07 * Math.sin(5 * ang + phase * 2);
            return q < r * r;
        }
    }

    record City(int cx, int cz, int type, int x0, int z0, int x1, int z1, int level, long seed,
                int[] xs, int[] xw, int[] zs, int[] zw, Lake lake) {
        boolean inside(int x, int z) { return x >= x0 && x < x1 && z >= z0 && z < z1; }

        int margin() { return type == SMALL ? 40 : type == MEDIUM ? 60 : 90; }

        /** 1 in the centre, 0 at the edge, with noise so downtown is not a perfect ellipse. */
        double zone(int x, int z) {
            double hx = (x1 - x0) / 2.0, hz = (z1 - z0) / 2.0;
            double dx = (x - cx) / hx, dz = (z - cz) / hz;
            double d = Math.sqrt(dx * dx + dz * dz);
            double n = Noise.fbm2(seed ^ 0x20EL, x / 140.0, z / 140.0, 2) - 0.5;
            return Math.max(0, Math.min(1, 1.2 - d + n * 0.6));
        }

        static int band(int[] pos, int[] wid, int v) {
            for (int i = 0; i < pos.length; i++) {
                if (Math.abs(v - pos[i]) <= wid[i] / 2) return i;
            }
            return -1;
        }

        int roadX(int x) { return band(xs, xw, x); }
        int roadZ(int z) { return band(zs, zw, z); }
    }

    record Parcel(int x0, int z0, int x1, int z1, long key) {}

    record Lot(int kind, int x0, int z0, int x1, int z1, long key, double zone, int floors, int style, double dm) {}

    record Village(int cx, int cz, int level, long seed, int px0, int pz0, int px1, int pz1) {}

    record ChunkData(City city, List<Highway> highways, List<Village> villages) {}

    static final class Highway {
        final City a, b;
        final double[] px, pz, cum;
        final double total;
        final Village village;
        final int minX, maxX, minZ, maxZ;

        Highway(City a, City b, double[] px, double[] pz, Village v) {
            this.a = a;
            this.b = b;
            this.px = px;
            this.pz = pz;
            this.village = v;
            cum = new double[px.length];
            double s = 0;
            double mnx = 1e18, mxx = -1e18, mnz = 1e18, mxz = -1e18;
            for (int i = 0; i < px.length; i++) {
                if (i > 0) s += Math.hypot(px[i] - px[i - 1], pz[i] - pz[i - 1]);
                cum[i] = s;
                mnx = Math.min(mnx, px[i]); mxx = Math.max(mxx, px[i]);
                mnz = Math.min(mnz, pz[i]); mxz = Math.max(mxz, pz[i]);
            }
            total = s;
            minX = (int) mnx - HW_HALF - 2; maxX = (int) mxx + HW_HALF + 2;
            minZ = (int) mnz - HW_HALF - 2; maxZ = (int) mxz + HW_HALF + 2;
        }

        boolean near(int x0, int z0, int x1, int z1) {
            return maxX >= x0 && minX <= x1 && maxZ >= z0 && minZ <= z1;
        }

        /** out[0] = signed distance from the centre line, out[1] = distance along the road. */
        boolean hit(int x, int z, int half, double[] out) {
            if (x < minX || x > maxX || z < minZ || z > maxZ) return false;
            double best = 1e18, bestS = 0, bestSign = 1;
            for (int i = 0; i + 1 < px.length; i++) {
                double dx = px[i + 1] - px[i], dz = pz[i + 1] - pz[i];
                double len2 = dx * dx + dz * dz;
                double qx = x - px[i], qz = z - pz[i];
                double t = (qx * dx + qz * dz) / len2;
                t = t < 0 ? 0 : (t > 1 ? 1 : t);
                double ex = qx - dx * t, ez = qz - dz * t;
                double d2 = ex * ex + ez * ez;
                if (d2 < best) {
                    best = d2;
                    bestS = cum[i] + t * Math.sqrt(len2);
                    bestSign = (dx * qz - dz * qx) >= 0 ? 1 : -1;
                }
            }
            double d = Math.sqrt(best);
            if (d > half + 0.5) return false;
            out[0] = bestSign * d;
            out[1] = bestS;
            return true;
        }

        int deck(double s) {
            double u = total <= 0 ? 0 : Math.max(0, Math.min(1, s / total));
            u = u * u * (3 - 2 * u);
            return (int) Math.round(a.level() + (b.level() - a.level()) * u);
        }
    }

    // ------------------------------------------------------------------ cities

    Optional<City> city(int ci, int cj) {
        long key = ((long) ci << 32) ^ (cj & 0xFFFFFFFFL);
        return cities.computeIfAbsent(key, k -> makeCity(ci, cj));
    }

    private static int[][] axis(long s, int center, int half, int type) {
        int local = type == GIANT ? 13 : 11;
        int ave = type == SMALL ? 15 : type == MEDIUM ? 19 : 23;
        List<int[]> neg = new ArrayList<>(), pos = new ArrayList<>();
        for (int dir = -1; dir <= 1; dir += 2) {
            int p = center, pw = ave;
            for (int k = 1; k < 80; k++) {
                int w = (k % 3 == 0) ? ave : local;
                double br = Rng.d(s, dir, k, 1);
                int block = k <= 3 ? 28 + (int) (br * 32)                 // dense downtown blocks
                        : 32 + (int) (br * br * 70) + Math.min(30, (k - 3) * 5);   // bigger, more varied blocks outwards
                p += dir * (pw / 2 + block + 1 + w / 2);
                if (Math.abs(p - center) > half) break;
                (dir < 0 ? neg : pos).add(new int[]{p, w});
                pw = w;
            }
        }
        int n = neg.size() + 1 + pos.size();
        int[] xs = new int[n], xw = new int[n];
        int i = 0;
        for (int q = neg.size() - 1; q >= 0; q--) { xs[i] = neg.get(q)[0]; xw[i++] = neg.get(q)[1]; }
        xs[i] = center; xw[i++] = ave;
        for (int[] e : pos) { xs[i] = e[0]; xw[i++] = e[1]; }
        return new int[][]{xs, xw};
    }

    private Optional<City> makeCity(int ci, int cj) {
        long s = Rng.h(seed, ci, cj, 0xC17L);
        boolean spawn = ci == 0 && cj == 0;
        double roll = Rng.d(s, 1, 0, 0);
        int type = spawn ? GIANT : roll < 0.15 ? GIANT : roll < 0.55 ? MEDIUM : SMALL;
        double hr = Rng.d(s, 2, 0, 0);
        int half = type == SMALL ? 150 + (int) (hr * 50) : type == MEDIUM ? 270 + (int) (hr * 60) : 470 + (int) (hr * 90);

        int[][] offs = {{0, 0}, {-220, 0}, {220, 0}, {0, -220}, {0, 220}, {-220, -220}, {220, 220}, {-220, 220}, {220, -220}};
        int goodIdx = -1, bestIdx = 0;
        double bestScore = -1e9;
        for (int i = 0; i < offs.length && goodIdx < 0; i++) {
            int cx = ci * CELL + offs[i][0], cz = cj * CELL + offs[i][1];
            int r = (int) (half * 0.7);
            double mn = 1e9, mx = -1e9;
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    double h = terrain.base(cx + dx * r, cz + dz * r);
                    mn = Math.min(mn, h);
                    mx = Math.max(mx, h);
                }
            }
            if (mn >= 65.5 && mx - mn <= (type == GIANT ? 55 : 40)) goodIdx = i;
            if (mn > bestScore) { bestScore = mn; bestIdx = i; }
        }
        int pick = goodIdx >= 0 ? goodIdx : (spawn ? bestIdx : -1);
        if (pick < 0) return Optional.empty();

        int cx = ci * CELL + offs[pick][0], cz = cj * CELL + offs[pick][1];
        int halfX = (int) (half * (0.9 + 0.2 * Rng.d(s, 3, 0, 0)));
        int halfZ = (int) (half * (0.9 + 0.2 * Rng.d(s, 4, 0, 0)));
        int[][] ax = axis(Rng.h(s, 5, 0, 0), cx, halfX, type);
        int[][] az = axis(Rng.h(s, 6, 0, 0), cz, halfZ, type);
        int[] xs = ax[0], xw = ax[1], zs = az[0], zw = az[1];
        int x0 = xs[0] - xw[0] / 2, x1 = xs[xs.length - 1] + xw[xw.length - 1] / 2 + 1;
        int z0 = zs[0] - zw[0] / 2, z1 = zs[zs.length - 1] + zw[zw.length - 1] / 2 + 1;

        double sum = 0;
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                sum += terrain.base(cx + dx * halfX / 3, cz + dz * halfZ / 3);
                n++;
            }
        }
        int level = (int) Math.max(67, Math.min(82, Math.round(sum / n)));

        Lake lake = null;
        double pl = type == GIANT ? 1.0 : type == MEDIUM ? 0.5 : 0.2;
        if (Rng.d(s, 10, 0, 0) < pl) {
            int lr = type == GIANT ? 70 + (int) (Rng.d(s, 11, 0, 0) * 70)
                    : type == MEDIUM ? 40 + (int) (Rng.d(s, 11, 0, 0) * 40) : 22 + (int) (Rng.d(s, 11, 0, 0) * 14);
            double sx = Rng.d(s, 12, 0, 0) < 0.5 ? -1 : 1, sz = Rng.d(s, 13, 0, 0) < 0.5 ? -1 : 1;
            int lx = cx + (int) (sx * (0.15 + 0.25 * Rng.d(s, 14, 0, 0)) * (x1 - x0));
            int lz = cz + (int) (sz * (0.15 + 0.25 * Rng.d(s, 15, 0, 0)) * (z1 - z0));
            lake = new Lake(lx, lz, lr, (int) (lr * (0.7 + 0.5 * Rng.d(s, 16, 0, 0))), Rng.d(s, 17, 0, 0) * 6.28);
        }
        return Optional.of(new City(cx, cz, type, x0, z0, x1, z1, level, s, xs, xw, zs, zw, lake));
    }

    // ------------------------------------------------------------------ parcels and lots

    private static int blockIdx(int[] pos, int[] wid, int v) {
        for (int i = 0; i + 1 < pos.length; i++) {
            if (v > pos[i] + wid[i] / 2 && v < pos[i + 1] - wid[i + 1] / 2) return i;
        }
        return -1;
    }

    /** The building parcel covering (x, z), or null when the column is on a road. */
    Parcel parcelAt(City c, int x, int z) {
        int i = blockIdx(c.xs(), c.xw(), x);
        if (i < 0) return null;
        int j = blockIdx(c.zs(), c.zw(), z);
        if (j < 0) return null;
        int rx0 = c.xs()[i] + c.xw()[i] / 2 + 1, rx1 = c.xs()[i + 1] - c.xw()[i + 1] / 2 - 1;
        int rz0 = c.zs()[j] + c.zw()[j] / 2 + 1, rz1 = c.zs()[j + 1] - c.zw()[j + 1] / 2 - 1;
        long key = Rng.h(c.seed(), i, j, 77);
        for (int depth = 0; depth < 3; depth++) {
            int w = rx1 - rx0 + 1, h = rz1 - rz0 + 1;
            boolean splitX = w >= h;
            int len = splitX ? w : h;
            if (len < 40 || Rng.d(key, depth, 1, 2) > 0.6) break;
            int cut = (int) (len * (0.38 + 0.24 * Rng.d(key, depth, 3, 4)));
            long nk = Rng.h(key, depth, 5, 6);
            if (splitX) {
                int m = rx0 + cut;
                if (x < m) { rx1 = m - 1; key = nk * 2 + 1; } else { rx0 = m; key = nk * 2 + 2; }
            } else {
                int m = rz0 + cut;
                if (z < m) { rz1 = m - 1; key = nk * 2 + 1; } else { rz0 = m; key = nk * 2 + 2; }
            }
        }
        return new Parcel(rx0, rz0, rx1, rz1, key);
    }

    Lot lotOf(City c, Parcel p) {
        int mx = (p.x0() + p.x1()) / 2, mz = (p.z0() + p.z1()) / 2;
        double zone = c.zone(mx, mz);
        long k = p.key();
        double r = Rng.d(k, 1, 2, 3), r2 = Rng.d(k, 4, 5, 6), r3 = Rng.d(k, 7, 8, 9);
        int w = p.x1() - p.x0() + 1, h = p.z1() - p.z0() + 1;
        boolean big = Math.min(w, h) >= 24;
        int kind;
        if (zone > 0.62) {
            if (r < 0.70) kind = K_BLDG;
            else if (r < 0.80) kind = K_PLAZA;
            else if (r < 0.90 && big) kind = K_GARAGE;
            else kind = K_PARK;
        } else if (zone > 0.36) {
            if (r < 0.40) kind = K_BLDG;
            else if (r < 0.60) kind = K_SHOPS;
            else if (r < 0.70 && big) kind = K_SUPER;
            else if (r < 0.78 && big) kind = K_GARAGE;
            else if (r < 0.86) kind = K_PARK;
            else if (r < 0.93) kind = K_LOT;
            else kind = K_PLAZA;
        } else if (zone > 0.16) {
            if (r < 0.22) kind = K_BLDG;
            else if (r < 0.42) kind = K_SHOPS;
            else if (r < 0.62) kind = K_HOUSES;
            else if (r < 0.74 && big) kind = K_SUPER;
            else if (r < 0.84 && big) kind = K_WARE;
            else if (r < 0.92) kind = K_LOT;
            else kind = K_PARK;
        } else {
            if (r < 0.50) kind = K_HOUSES;
            else if (r < 0.68 && big) kind = K_WARE;
            else if (r < 0.80) kind = K_PARK;
            else if (r < 0.90) kind = K_LOT;
            else kind = K_SHOPS;
        }
        int floors = 0, style = 0;
        if (kind == K_BLDG) {
            if (c.type() == SMALL) {
                floors = 3 + (int) (r2 * 5);
                style = 1 + (int) (r3 * 3);
            } else {
                double tall = Math.max(0, (zone - 0.55) / 0.45);
                int maxF = c.type() == GIANT ? 54 : 26;
                if (zone > 0.6) {
                    style = r3 < 0.7 ? 0 : 1;
                    floors = 8 + (int) (tall * (maxF - 8) * (0.35 + 0.65 * r2));
                } else {
                    style = 1 + (int) (r3 * 3);
                    floors = 4 + (int) (r2 * (c.type() == GIANT ? 14 : 9));
                }
            }
        } else if (kind == K_GARAGE) {
            floors = 3 + (int) (r2 * 4);
        }
        double dm = 0.02 + Rng.d(k, 10, 0, 0) * 0.09;
        return new Lot(kind, p.x0(), p.z0(), p.x1(), p.z1(), k, zone, floors, style, dm);
    }

    // ------------------------------------------------------------------ highways and villages

    Optional<Highway> highway(int ci, int cj, boolean east) {
        long key = (((long) ci << 32) ^ (cj & 0xFFFFFFFFL)) * 2 + (east ? 1 : 0);
        return highways.computeIfAbsent(key, k -> buildHighway(ci, cj, east));
    }

    private Optional<Highway> buildHighway(int ci, int cj, boolean east) {
        Optional<City> oa = city(ci, cj);
        Optional<City> ob = east ? city(ci + 1, cj) : city(ci, cj + 1);
        if (oa.isEmpty() || ob.isEmpty()) return Optional.empty();
        City a = oa.get(), b = ob.get();
        double p0x, p0z, p3x, p3z;
        if (east) { p0x = a.x1() - 8; p0z = a.cz(); p3x = b.x0() + 8; p3z = b.cz(); }
        else { p0x = a.cx(); p0z = a.z1() - 8; p3x = b.cx(); p3z = b.z0() + 8; }
        double dist = Math.hypot(p3x - p0x, p3z - p0z);
        long s = Rng.h(seed, ci, cj, east ? 501 : 502);
        double k = 0.36 * dist;
        double w1 = (Rng.d(s, 1, 0, 0) - 0.5) * Math.min(500, dist * 0.45);
        double w2 = (Rng.d(s, 2, 0, 0) - 0.5) * Math.min(500, dist * 0.45);
        double p1x, p1z, p2x, p2z;
        if (east) { p1x = p0x + k; p1z = p0z + w1; p2x = p3x - k; p2z = p3z + w2; }
        else { p1x = p0x + w1; p1z = p0z + k; p2x = p3x + w2; p2z = p3z - k; }
        int n = (int) Math.max(12, Math.min(160, dist / 16));
        double[] px = new double[n + 1], pz = new double[n + 1];
        for (int i = 0; i <= n; i++) {
            double t = i / (double) n, u = 1 - t;
            px[i] = u * u * u * p0x + 3 * u * u * t * p1x + 3 * u * t * t * p2x + t * t * t * p3x;
            pz[i] = u * u * u * p0z + 3 * u * u * t * p1z + 3 * u * t * t * p2z + t * t * t * p3z;
        }
        int wet = 0, tot = 0;
        for (int i = 0; i <= n; i += 4) {
            tot++;
            if (terrain.base((int) px[i], (int) pz[i]) < 62.5) wet++;
        }
        if (wet > tot * 0.30) return Optional.empty();   // no endless bridges over the ocean
        return Optional.of(new Highway(a, b, px, pz, makeVillage(s, px, pz, a, b)));
    }

    private Village makeVillage(long s, double[] px, double[] pz, City a, City b) {
        int n = px.length - 1;
        for (int attempt = 0; attempt < 4; attempt++) {
            double t = 0.28 + 0.44 * Rng.d(s, 20 + attempt, 0, 0);
            int i = Math.max(1, Math.min(n - 1, (int) (t * n)));
            double tx = px[i + 1] - px[i - 1], tz = pz[i + 1] - pz[i - 1];
            double len = Math.hypot(tx, tz);
            double nx = -tz / len, nz = tx / len;
            double side = ((attempt + (Rng.d(s, 30, 0, 0) < 0.5 ? 0 : 1)) & 1) == 0 ? 1 : -1;
            int vx = (int) Math.round(px[i] + nx * side * 50), vz = (int) Math.round(pz[i] + nz * side * 50);
            int m = VILLAGE_R + 50;
            if (insideMargin(a, vx, vz, m) || insideMargin(b, vx, vz, m)) continue;
            double mn = 1e9;
            double sum = 0;
            int[][] pr = {{0, 0}, {VILLAGE_R, 0}, {-VILLAGE_R, 0}, {0, VILLAGE_R}, {0, -VILLAGE_R}};
            for (int[] o : pr) {
                double h = terrain.base(vx + o[0], vz + o[1]);
                mn = Math.min(mn, h);
                sum += h;
            }
            if (mn < 65.5) continue;
            int level = (int) Math.max(66, Math.min(96, Math.round(sum / pr.length)));
            int sx = (int) Math.round(px[i] + nx * side * (HW_HALF + 2)), sz = (int) Math.round(pz[i] + nz * side * (HW_HALF + 2));
            return new Village(vx, vz, level, Rng.h(s, 40, vx, vz), sx, sz, vx, vz);
        }
        return null;
    }

    private static boolean insideMargin(City c, int x, int z, int m) {
        return x >= c.x0() - m && x < c.x1() + m && z >= c.z0() - m && z < c.z1() + m;
    }

    // ------------------------------------------------------------------ per chunk data

    ChunkData chunkData(int chunkX, int chunkZ) {
        int ci = Math.floorDiv(chunkX * 16 + 8 + CELL / 2, CELL);
        int cj = Math.floorDiv(chunkZ * 16 + 8 + CELL / 2, CELL);
        City c = city(ci, cj).orElse(null);
        int bx0 = chunkX * 16, bz0 = chunkZ * 16;
        List<Highway> hs = new ArrayList<>();
        List<Village> vs = new ArrayList<>();
        for (int di = -1; di <= 1; di++) {
            for (int dj = -1; dj <= 1; dj++) {
                for (int e = 0; e < 2; e++) {
                    Optional<Highway> oh = highway(ci + di, cj + dj, e == 0);
                    if (oh.isEmpty()) continue;
                    Highway h = oh.get();
                    if (h.near(bx0 - 4, bz0 - 4, bx0 + 20, bz0 + 20)) hs.add(h);
                    Village v = h.village;
                    if (v != null && v.cx() >= bx0 - 90 && v.cx() <= bx0 + 106 && v.cz() >= bz0 - 90 && v.cz() <= bz0 + 106) vs.add(v);
                }
            }
        }
        return new ChunkData(c, hs, vs);
    }
}
