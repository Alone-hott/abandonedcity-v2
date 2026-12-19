package com.abandonedcities.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Everything that stands on a city parcel. One call builds one column (x, z) of one parcel. */
final class Buildings {
    private Buildings() {}

    private static BlockState S(Block b) { return b.defaultBlockState(); }

    private static final ResourceLocation LOOT_OFFICE = Util.loot("chests/village/village_toolsmith");
    private static final ResourceLocation LOOT_SHOP = Util.loot("chests/village/village_butcher");
    private static final ResourceLocation LOOT_HOUSE = Util.loot("chests/village/village_plains_house");
    private static final ResourceLocation LOOT_WARE = Util.loot("chests/simple_dungeon");

    private static final Block[] WALLS_GRID = {Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.GRAY_CONCRETE,
            Blocks.LIGHT_GRAY_TERRACOTTA, Blocks.TERRACOTTA, Blocks.SMOOTH_SANDSTONE};
    private static final Block[] WALLS_BRICK = {Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.MUD_BRICKS, Blocks.BRICKS};
    private static final Block[] WALLS_APT = {Blocks.WHITE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_SANDSTONE,
            Blocks.YELLOW_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA, Blocks.WHITE_TERRACOTTA};
    private static final Block[] PILLARS = {Blocks.GRAY_CONCRETE, Blocks.BLACK_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.CYAN_TERRACOTTA};
    private static final Block[] GLASS = {Blocks.LIGHT_BLUE_STAINED_GLASS, Blocks.GRAY_STAINED_GLASS, Blocks.GLASS, Blocks.CYAN_STAINED_GLASS};
    private static final Block[] ACCENT = {Blocks.RED_TERRACOTTA, Blocks.BLUE_TERRACOTTA, Blocks.GRAY_CONCRETE,
            Blocks.ORANGE_TERRACOTTA, Blocks.GREEN_TERRACOTTA, Blocks.BROWN_TERRACOTTA};
    private static final Block[] WOOL = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL, Blocks.ORANGE_WOOL,
            Blocks.WHITE_WOOL, Blocks.YELLOW_WOOL, Blocks.PURPLE_WOOL, Blocks.CYAN_WOOL};
    private static final Block[] BRAND = {Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE,
            Blocks.ORANGE_CONCRETE, Blocks.YELLOW_CONCRETE, Blocks.PURPLE_CONCRETE};
    private static final Block[] CONTAINER = {Blocks.RED_CONCRETE, Blocks.BLUE_CONCRETE, Blocks.GREEN_CONCRETE,
            Blocks.ORANGE_CONCRETE, Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_CONCRETE, Blocks.BROWN_CONCRETE, Blocks.YELLOW_CONCRETE};
    private static final Block[] HOUSE_WALL = {Blocks.WHITE_CONCRETE, Blocks.YELLOW_TERRACOTTA, Blocks.OAK_PLANKS,
            Blocks.SPRUCE_PLANKS, Blocks.BRICKS, Blocks.LIGHT_GRAY_CONCRETE, Blocks.WHITE_TERRACOTTA, Blocks.LIGHT_BLUE_TERRACOTTA};
    private static final Block[] ROOF_STAIRS = {Blocks.OAK_STAIRS, Blocks.SPRUCE_STAIRS, Blocks.DARK_OAK_STAIRS,
            Blocks.BRICK_STAIRS, Blocks.COBBLESTONE_STAIRS, Blocks.STONE_BRICK_STAIRS};
    private static final Block[] ROOF_SLAB = {Blocks.OAK_SLAB, Blocks.SPRUCE_SLAB, Blocks.DARK_OAK_SLAB,
            Blocks.BRICK_SLAB, Blocks.COBBLESTONE_SLAB, Blocks.STONE_BRICK_SLAB};
    private static final Block[] ROOF_FULL = {Blocks.OAK_PLANKS, Blocks.SPRUCE_PLANKS, Blocks.DARK_OAK_PLANKS,
            Blocks.BRICKS, Blocks.COBBLESTONE, Blocks.STONE_BRICKS};

    private static <T> T pick(T[] a, long key, int salt) {
        return a[(int) (Rng.d(key, salt, 0, 0) * a.length)];
    }

    static void column(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.City c, Layout.Lot l,
                       int x, int z, double wild) {
        int G = c.level() + 1;
        switch (l.kind()) {
            case Layout.K_BLDG -> bldg(lv, p, l, x, z, G, wild);
            case Layout.K_SHOPS -> shops(lv, p, l, x, z, G, wild);
            case Layout.K_SUPER -> big(lv, p, l, x, z, G, wild, true);
            case Layout.K_WARE -> big(lv, p, l, x, z, G, wild, false);
            case Layout.K_HOUSES -> houses(lv, p, l, x, z, G, wild);
            case Layout.K_PARK -> park(lv, p, l, x, z, G, wild);
            case Layout.K_LOT -> {
                lotSurface(lv, p, l, x, z, G, l.x0() + 1, l.z0() + 1, l.x1() - l.x0() - 1, l.z1() - l.z0() - 1, wild);
            }
            case Layout.K_GARAGE -> garage(lv, p, l, x, z, G, wild);
            default -> plaza(lv, p, l, x, z, G, wild);
        }
    }

    // ------------------------------------------------------------------ helpers

    private static void pave(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G,
                             Block base, double wild) {
        double r = Rng.d(l.key(), x, z, 91);
        BlockState s = Util.wear(S(base), r, wild);
        Util.set(lv, p, x, G, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(l.key(), x, z, 92));
            if (pl != null) Util.set(lv, p, x, G + 1, z, pl);
        }
    }

    private static boolean ruin(Layout.Lot l, int x, int d0, int z, int top) {
        double r = Rng.d(l.key(), x, d0, z);
        if (r < l.dm()) return true;
        double hf = d0 / (double) Math.max(1, top);
        if (r < l.dm() + 0.06 * hf * hf) return true;
        for (int b = 0; b < 2; b++) {
            if (Rng.d(l.key(), 100 + b, 0, 0) > 0.55) continue;
            int bx = l.x0() + 3 + (int) (Rng.d(l.key(), 101 + b, 1, 0) * Math.max(1, l.x1() - l.x0() - 6));
            int bz = l.z0() + 3 + (int) (Rng.d(l.key(), 102 + b, 2, 0) * Math.max(1, l.z1() - l.z0() - 6));
            int by = (int) (top * (0.3 + 0.65 * Rng.d(l.key(), 105 + b, 3, 0)));
            double rad = 4 + Rng.d(l.key(), 106 + b, 4, 0) * 6 * (1 + top / 80.0);
            double dx = x - bx, dz = z - bz, dd = (d0 - by) * 0.6;
            if (Math.sqrt(dx * dx + dz * dz + dd * dd) < rad * (0.8 + 0.4 * Rng.d(l.key(), x * 3 + b, d0, z))) return true;
        }
        return false;
    }

    /** Gable roof. c = coordinate across the ridge (0..cMax), a = along the ridge (0..aMax), dr = height above the walls. */
    static BlockState gable(int c, int a, int cMax, int aMax, int dr, Block stairs, Block planks, Block slab,
                            Direction towardPlus) {
        int e = Math.min(c, cMax - c);
        if (dr == e) {
            if (c * 2 == cMax) return S(slab);
            Direction dir = c * 2 < cMax ? towardPlus : towardPlus.getOpposite();
            return S(stairs).setValue(StairBlock.FACING, dir);
        }
        if (dr < e && (a == 0 || a == aMax)) return S(planks);
        return null;
    }

    // ------------------------------------------------------------------ office / apartment buildings

    private static int insFor(Layout.Lot l, int f, int fx0, int fx1, int fz0, int fz1) {
        int ins = 0;
        if (l.style() == 0) {
            int fl = l.floors();
            int pod = fl >= 12 ? 2 : 0;
            int t2 = (int) (fl * 0.66);
            if (pod > 0 && f >= pod) ins = 3 + (int) (l.key() & 1);
            if (f >= t2) ins += 3;
        }
        int cap = (Math.min(fx1 - fx0, fz1 - fz0) - 5) / 2;
        return Math.max(0, Math.min(ins, cap));
    }

    private static void bldg(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int fx0 = l.x0() + 3, fx1 = l.x1() - 3, fz0 = l.z0() + 3, fz1 = l.z1() - 3;
        boolean inFoot = x >= fx0 && x <= fx1 && z >= fz0 && z <= fz1;
        pave(lv, p, l, x, z, G, l.style() == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE, wild);
        if (!inFoot) {
            double r = Rng.d(l.key(), x, z, 93);
            if (r < 0.05) {
                Util.set(lv, p, x, G + 1, z, Util.leaves(false, false));
                if (r < 0.02) Util.set(lv, p, x, G + 2, z, Util.leaves(false, false));
            }
            if (l.style() == 3) { // balcony ledges
                boolean adjX = (x == fx0 - 1 || x == fx1 + 1) && z >= fz0 && z <= fz1;
                boolean adjZ = (z == fz0 - 1 || z == fz1 + 1) && x >= fx0 && x <= fx1;
                if (adjX || adjZ) {
                    int pos = adjX ? z - fz0 : x - fx0;
                    if (pos % 4 == 1 || pos % 4 == 2) {
                        for (int f = 1; f < l.floors(); f++) {
                            if (Rng.d(l.key(), x, f * 4, z) < 0.25) continue;
                            Util.set(lv, p, x, G + f * 4, z, S(Blocks.SMOOTH_STONE_SLAB));
                        }
                    }
                }
            }
            return;
        }
        int maxDy = l.floors() * 4 + 16;
        for (int dy = 1; dy <= maxDy; dy++) {
            BlockState s = bldgBlock(l, fx0, fx1, fz0, fz1, x, dy, z);
            if (s != null) Util.put(lv, p, x, G + dy, z, s, LOOT_OFFICE);
        }
    }

    private static BlockState bldgBlock(Layout.Lot l, int fx0, int fx1, int fz0, int fz1, int x, int dy, int z) {
        int fl = l.floors(), top = fl * 4, d0 = dy - 1;
        long k = l.key();
        int style = l.style();
        if (d0 >= top) { // roof level: parapet, machinery, antenna
            int rt = d0 - top;
            int ins = insFor(l, fl - 1, fx0, fx1, fz0, fz1);
            int rx0 = fx0 + ins, rx1 = fx1 - ins, rz0 = fz0 + ins, rz1 = fz1 - ins;
            if (x < rx0 || x > rx1 || z < rz0 || z > rz1) return null;
            if (Rng.d(k, x, d0, z) < l.dm() * 2) return null;
            boolean edge = x == rx0 || x == rx1 || z == rz0 || z == rz1;
            if (rt == 0 && edge) return S(style == 0 ? Blocks.GRAY_CONCRETE : wallMat(l));
            int cx = (rx0 + rx1) / 2, cz = (rz0 + rz1) / 2;
            if (style == 0 && fl >= 14 && x == cx && z == cz) {
                int h = 8 + (int) (Rng.d(k, 55, 0, 0) * 10);
                if (rt == 0) return S(Blocks.IRON_BLOCK);
                if (rt <= h) return S(Blocks.END_ROD);
                return null;
            }
            if (!edge && rt <= 1) {
                int bx = (x - rx0) >> 2, bz = (z - rz0) >> 2;
                if (Rng.d(k, bx, bz, 57) < 0.28 && ((x - rx0) & 3) < 3 && ((z - rz0) & 3) < 3) {
                    return S(Rng.d(k, bx, bz, 58) < 0.5 ? Blocks.IRON_BLOCK : Blocks.GRAY_CONCRETE);
                }
            }
            return null;
        }
        int f = d0 >> 2, lvl = d0 & 3;
        int ins = insFor(l, f, fx0, fx1, fz0, fz1);
        int rx0 = fx0 + ins, rx1 = fx1 - ins, rz0 = fz0 + ins, rz1 = fz1 - ins;
        if (x < rx0 || x > rx1 || z < rz0 || z > rz1) return null;
        boolean onX = x == rx0 || x == rx1, onZ = z == rz0 || z == rz1;
        boolean wall = onX || onZ, corner = onX && onZ;
        int pos = onX ? z - rz0 : x - rx0;
        int len = onX ? rz1 - rz0 : rx1 - rx0;
        if (ruin(l, x, d0, z, top)) return null;
        if (lvl == 3) {
            if (wall) return S(style == 0 ? Blocks.LIGHT_GRAY_CONCRETE : accentOrWall(l, true));
            return S(d0 == top - 1 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
        }
        if (wall) {
            if (f == 0 && lvl < 2 && !corner && Math.abs(pos - len / 2) <= 1) return null; // entrance
            switch (style) {
                case 0 -> {
                    if (corner || pos % 4 == 0) return S(pick(PILLARS, k, 61));
                    return glass(l, x, d0, z);
                }
                case 1 -> {
                    if (lvl >= 1 && !corner && pos % 3 != 0) return glass(l, x, d0, z);
                    return S(wallMat(l));
                }
                case 2 -> {
                    if (lvl >= 1 && !corner && (pos & 1) == 1) return glass(l, x, d0, z);
                    return S(wallMat(l));
                }
                default -> {
                    if (lvl >= 1 && !corner && (pos % 4 == 1 || pos % 4 == 2)) return glass(l, x, d0, z);
                    return pos % 8 == 0 ? S(pick(ACCENT, k, 62)) : S(wallMat(l));
                }
            }
        }
        // interior
        int cx = (rx0 + rx1) / 2, cz = (rz0 + rz1) / 2;
        if (len >= 8 && Math.abs(x - cx) <= 1 && Math.abs(z - cz) <= 1) return S(Blocks.GRAY_CONCRETE);
        if (style <= 1 && (x - rx0) % 5 == 0 && (z - rz0) % 5 == 0) return S(Blocks.LIGHT_GRAY_CONCRETE);
        if (lvl == 0) {
            double r = Rng.d(k, x, d0 * 13 + 5, z);
            if (r < 0.0025) return S(Blocks.CHEST);
            if (r < 0.02) return S(Blocks.OAK_SLAB);
        }
        return null;
    }

    private static Block wallMat(Layout.Lot l) {
        return switch (l.style()) {
            case 0 -> pick(PILLARS, l.key(), 63);
            case 1 -> pick(WALLS_GRID, l.key(), 64);
            case 2 -> pick(WALLS_BRICK, l.key(), 65);
            default -> pick(WALLS_APT, l.key(), 66);
        };
    }

    private static BlockState accentOrWall(Layout.Lot l, boolean band) {
        return S(band ? pick(ACCENT, l.key(), 67) : wallMat(l));
    }

    private static BlockState glass(Layout.Lot l, int x, int d0, int z) {
        if (Rng.d(l.key(), x, d0 * 7 + 1, z) < 0.30 + l.dm() * 3) return null; // broken window
        return S(l.style() == 0 ? pick(GLASS, l.key(), 68) : Blocks.GLASS);
    }

    // ------------------------------------------------------------------ shop rows

    private static void shops(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int fx0 = l.x0() + 2, fx1 = l.x1() - 2, fz0 = l.z0() + 2, fz1 = l.z1() - 2;
        boolean alongX = (fx1 - fx0) >= (fz1 - fz0);
        int total = alongX ? fx1 - fx0 + 1 : fz1 - fz0 + 1;
        int depthLen = alongX ? fz1 - fz0 + 1 : fx1 - fx0 + 1;
        int along = alongX ? x - fx0 : z - fz0;
        int dep = alongX ? z - fz0 : x - fx0;
        pave(lv, p, l, x, z, G, Blocks.SMOOTH_STONE, wild);
        if (along < 0 || along >= total || dep < -1 || dep > depthLen) return;

        int idx = 0, acc = 0, w;
        while (true) {
            w = 7 + (int) (Rng.d(l.key(), idx, 1, 1) * 4);
            if (acc + w > total - 5) { w = total - acc; break; }
            if (along < acc + w) break;
            acc += w;
            idx++;
        }
        int ua = along - acc;
        long uk = Rng.h(l.key(), idx, 9, 9);
        int floors = 2 + (int) (Rng.d(uk, 1, 0, 0) * 2.6);
        if (dep == -1 || dep == depthLen) { // awning over the shop window
            if (ua >= 1 && ua <= w - 2 && Rng.d(uk, 2, 0, 0) < 0.7 && Rng.d(uk, ua, 3, 0) > 0.2) {
                Util.set(lv, p, x, G + 3, z, S(WOOL[(int) (Rng.d(uk, 4, 0, 0) * WOOL.length)]));
            }
            return;
        }
        Block wallB = Rng.d(uk, 5, 0, 0) < 0.5 ? pick(WALLS_BRICK, uk, 6) : pick(WALLS_APT, uk, 7);
        BlockState band = S(WOOL.length > 0 ? BRAND[(int) (Rng.d(uk, 8, 0, 0) * BRAND.length)] : wallB);
        int top = floors * 4;
        boolean front = dep == 0 || dep == depthLen - 1;
        boolean wallPos = ua == 0 || ua == w - 1 || front;
        for (int dy = 1; dy <= top + 1; dy++) {
            int d0 = dy - 1, lvl = d0 & 3, f = d0 >> 2;
            BlockState s = null;
            if (d0 > top) continue;
            if (d0 == top) { // parapet
                if (wallPos) s = S(wallB);
            } else if (Rng.d(uk, x * 5 + dep, d0, z) < l.dm() * 1.3) {
                s = null;
            } else if (lvl == 3) {
                s = (front && f == 0) ? band : S(d0 == top - 1 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE);
            } else if (wallPos) {
                if (front && f == 0 && lvl < 3) {
                    if (ua == w / 2 && lvl < 2) s = null;
                    else if (ua >= 1 && ua <= w - 2) s = Rng.d(uk, x, d0, z) < 0.55 ? null : S(Blocks.GLASS);
                    else s = S(wallB);
                } else if (front && lvl >= 1 && ua >= 1 && ua <= w - 2 && (ua & 1) == 1) {
                    s = Rng.d(uk, x, d0, z) < 0.4 ? null : S(Blocks.GLASS);
                } else {
                    s = S(wallB);
                }
            } else if (f == 0 && lvl == 0 && dep >= 3 && dep <= depthLen - 4) {
                if (ua % 3 == 1 && Rng.d(uk, x, z, 10) < 0.6) s = S(Blocks.BARREL);
                else if (dep == 3 && ua > 1 && ua < w - 2) s = S(Blocks.SPRUCE_PLANKS);
                else if (ua == 1 && dep == depthLen - 4 && Rng.d(uk, 11, 0, 0) < 0.5) s = S(Blocks.CHEST);
            }
            if (s != null) Util.put(lv, p, x, G + dy, z, s, LOOT_SHOP);
        }
    }

    // ------------------------------------------------------------------ supermarkets and warehouses

    private static void big(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G,
                            double wild, boolean market) {
        int ix0 = l.x0() + 1, ix1 = l.x1() - 1, iz0 = l.z0() + 1, iz1 = l.z1() - 1;
        boolean lx = (ix1 - ix0) >= (iz1 - iz0);
        int len = lx ? ix1 - ix0 + 1 : iz1 - iz0 + 1;
        int bLen = (int) (len * (market ? 0.55 : 0.6));
        boolean atStart = ((l.key() >> 1) & 1) == 0;
        int a0 = lx ? ix0 : iz0;
        int bs = atStart ? a0 : a0 + len - bLen;
        int bx0, bx1, bz0, bz1, qx0, qz0, qw, qh;
        if (lx) {
            bx0 = bs; bx1 = bs + bLen - 1; bz0 = iz0 + 1; bz1 = iz1 - 1;
            qx0 = atStart ? bx1 + 1 : ix0; qz0 = iz0; qw = len - bLen; qh = iz1 - iz0 + 1;
        } else {
            bz0 = bs; bz1 = bs + bLen - 1; bx0 = ix0 + 1; bx1 = ix1 - 1;
            qz0 = atStart ? bz1 + 1 : iz0; qx0 = ix0; qh = len - bLen; qw = ix1 - ix0 + 1;
        }
        boolean inB = x >= bx0 && x <= bx1 && z >= bz0 && z <= bz1;
        if (!inB) {
            if (market) {
                lotSurface(lv, p, l, x, z, G, qx0, qz0, qw, qh, wild);
                // pylon sign at the far corner of the car park
                int sx = lx ? (atStart ? ix1 : ix0) : ix0, sz = lx ? iz0 : (atStart ? iz1 : iz0);
                if (x == sx && z == sz) for (int dy = 1; dy <= 7; dy++) Util.set(lv, p, x, G + dy, z, S(Blocks.GRAY_CONCRETE));
                if (z == sz && Math.abs(x - sx) <= 1) for (int dy = 8; dy <= 10; dy++) Util.set(lv, p, x, G + dy, z, S(pick(BRAND, l.key(), 70)));
            } else {
                yard(lv, p, l, x, z, G, qx0, qz0, qw, qh, wild);
            }
            return;
        }
        pave(lv, p, l, x, z, G, market ? Blocks.SMOOTH_STONE : Blocks.LIGHT_GRAY_CONCRETE, wild);
        Util.set(lv, p, x, G, z, S(market ? Blocks.SMOOTH_STONE : Blocks.LIGHT_GRAY_CONCRETE));
        int H = market ? 8 : 10;
        boolean onX = x == bx0 || x == bx1, onZ = z == bz0 || z == bz1;
        boolean wall = onX || onZ;
        int ax = lx ? x : z;
        int front = lx ? (atStart ? bx1 : bx0) : (atStart ? bz1 : bz0);
        boolean isFront = ax == front && (lx ? onX : onZ);
        int pos = lx ? z - bz0 : x - bx0;
        int plen = lx ? bz1 - bz0 : bx1 - bx0;
        BlockState brand = S(pick(BRAND, l.key(), 70));
        for (int dy = 1; dy <= H + 3; dy++) {
            int d0 = dy - 1;
            BlockState s = null;
            if (Rng.d(l.key(), x, d0, z) < l.dm() * 1.2) continue;
            if (d0 == H - 1) { // roof
                s = S(Blocks.LIGHT_GRAY_CONCRETE);
                if (!market && pos % 6 == 3 && !wall && Rng.d(l.key(), x / 3, z / 3, 71) < 0.4) s = S(Blocks.GLASS);
            } else if (d0 == H) {
                if (wall) s = S(Blocks.GRAY_CONCRETE);
                else if (Rng.d(l.key(), (x - bx0) >> 3, (z - bz0) >> 3, 72) < 0.25 && ((x - bx0) & 7) < 4 && ((z - bz0) & 7) < 4) s = S(Blocks.IRON_BLOCK);
            } else if (d0 > H) {
                continue;
            } else if (wall) {
                if (market) {
                    if (isFront && dy <= 5 && pos >= 2 && pos <= plen - 2) {
                        if (Math.abs(pos - plen / 2) <= 1 && dy <= 3) s = null;
                        else s = Rng.d(l.key(), x, d0, z) < 0.35 ? null : S(Blocks.GLASS);
                    } else {
                        s = dy >= 6 ? brand : S(Blocks.WHITE_CONCRETE);
                    }
                } else {
                    boolean bay = isFront && pos % 10 >= 3 && pos % 10 <= 8 && dy <= 5;
                    if (bay) s = S(Blocks.BLACK_CONCRETE);
                    else s = S(pos % 4 == 0 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
                }
            } else if (d0 < 3) {
                if (market) {
                    int ac = lx ? z - bz0 : x - bx0;
                    int inAx = lx ? Math.abs(x - front) : Math.abs(z - front);
                    if (ac % 4 == 2 && inAx >= 5 && inAx <= bLen - 4 && Rng.d(l.key(), x, z, 73) < 0.8) s = (d0 == 0) ? S(Blocks.BARREL) : (d0 == 1 && Rng.d(l.key(), x, z, 74) < 0.4 ? S(Blocks.BARREL) : null);
                    else if (inAx == 3 && ac % 5 == 1 && d0 == 0) s = S(Blocks.SPRUCE_SLAB);
                    else if (d0 == 0 && Rng.d(l.key(), x, z, 75) < 0.002) s = S(Blocks.CHEST);
                } else if (d0 == 0 && Rng.d(l.key(), x, z, 76) < 0.006) {
                    s = S(Blocks.CHEST);
                } else if (!market && d0 < 2 && (x - bx0) % 6 == 3 && (z - bz0) % 6 == 3) {
                    s = S(Blocks.GRAY_CONCRETE); // pallets / columns
                }
            }
            if (s != null) Util.put(lv, p, x, G + dy, z, s, market ? LOOT_SHOP : LOOT_WARE);
        }
    }

    private static void yard(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G,
                             int rx0, int rz0, int rw, int rh, double wild) {
        pave(lv, p, l, x, z, G, Blocks.GRAVEL, wild + 0.1);
        int rx = x - rx0, rz = z - rz0;
        if (rx < 1 || rz < 1 || rx >= rw - 1 || rz >= rh - 1) return;
        int cx = Math.floorDiv(rx, 10), cz = Math.floorDiv(rz, 5);
        int lx = Math.floorMod(rx, 10), lz = Math.floorMod(rz, 5);
        if (lx > 7 || lz > 2) return;
        if (cx * 10 + 7 >= rw - 1 || cz * 5 + 2 >= rh - 1) return;
        long ck = Rng.h(l.key(), cx, cz, 80);
        if (Rng.d(ck, 1, 0, 0) > 0.5) return;
        int hgt = 1 + (int) (Rng.d(ck, 2, 0, 0) * 2.6);
        BlockState cs = S(pick(CONTAINER, ck, 3));
        for (int dy = 1; dy <= hgt * 2; dy++) {
            if (lx == 0 || lx == 7 || lz == 0 || lz == 2 || dy % 2 == 1 || true) Util.set(lv, p, x, G + dy, z, cs);
        }
    }

    // ------------------------------------------------------------------ car parks

    /** Parking lot surface + parked vehicles in rect (rx0, rz0, rw, rh). */
    private static void lotSurface(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G,
                                   int rx0, int rz0, int rw, int rh, double wild) {
        int rx = x - rx0, rz = z - rz0;
        double r = Rng.d(l.key(), x, z, 94);
        int zr = Math.floorMod(rz, 16);
        boolean inRows = (zr >= 1 && zr <= 5) || (zr >= 11 && zr <= 15);
        boolean line = Math.floorMod(rx, 3) == 0 && inRows;
        BlockState s = (line && r > 0.15 + wild * 0.3) ? S(Blocks.WHITE_CONCRETE) : Util.asphalt(r, 0.04 + 0.4 * wild);
        Util.set(lv, p, x, G, z, s);
        if (s.is(Blocks.GRASS_BLOCK)) {
            BlockState pl = Util.plant(Rng.d(l.key(), x, z, 96));
            if (pl != null) Util.set(lv, p, x, G + 1, z, pl);
        }
        int row = (zr >= 1 && zr <= 5) ? 0 : (zr >= 11 && zr <= 15) ? 1 : -1;
        int xr = Math.floorMod(rx, 3);
        if (row < 0 || xr == 0) return;
        int slotX = Math.floorDiv(rx, 3), rowBlock = Math.floorDiv(rz, 16);
        if (slotX * 3 + 2 >= rw || rowBlock * 16 + (row == 0 ? 5 : 15) >= rh) return;
        long vk = Rng.h(l.key(), slotX, rowBlock * 2L + row, 95);
        if (Rng.d(vk, 1, 1, 1) >= 0.30 + 0.2 * wild) return;
        int kind = Vehicles.kind(vk);
        if (kind == Vehicles.TRUCK) kind = Vehicles.CAR;
        int u = zr - (row == 0 ? 1 : 11);
        for (int dy = 1; dy <= 3; dy++) {
            BlockState st = Vehicles.block(vk, kind, u, xr - 1, dy);
            if (st != null) Util.set(lv, p, x, G + dy, z, st);
        }
    }

    private static void garage(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int fx0 = l.x0() + 2, fx1 = l.x1() - 2, fz0 = l.z0() + 2, fz1 = l.z1() - 2;
        pave(lv, p, l, x, z, G, Blocks.LIGHT_GRAY_CONCRETE, wild);
        if (x < fx0 || x > fx1 || z < fz0 || z > fz1) return;
        int fl = l.floors(), top = fl * 4;
        boolean edge = x == fx0 || x == fx1 || z == fz0 || z == fz1;
        int rx = x - fx0, rz = z - fz0;
        for (int dy = 1; dy <= top; dy++) {
            int d0 = dy - 1, lvl = d0 & 3, f = d0 >> 2;
            BlockState s = null;
            if (Rng.d(l.key(), x, d0, z) < l.dm()) continue;
            if (lvl == 3) {
                boolean ramp = f < fl - 1 && rx >= 2 && rx <= 5 && rz >= 2 && rz <= 9;
                if (!ramp) s = S(d0 == top - 1 ? Blocks.GRAY_CONCRETE : Blocks.LIGHT_GRAY_CONCRETE);
            } else if (rx % 6 == 0 && rz % 6 == 0) {
                s = S(Blocks.GRAY_CONCRETE);
            } else if (lvl == 0 && edge) {
                s = S(Blocks.POLISHED_ANDESITE);
            } else if (lvl < 2) {
                int rowZ = Math.floorMod(rz, 7), colX = Math.floorMod(rx, 7);
                if ((rowZ == 2 || rowZ == 3) && colX >= 1 && colX <= 5 && rx > 6 && rz > 1) {
                    long vk = Rng.h(l.key(), Math.floorDiv(rx, 7), Math.floorDiv(rz, 7) * 8L + f, 81);
                    if (Rng.d(vk, 1, 1, 1) < 0.35 && rx / 7 * 7 + 6 < fx1 - fx0) {
                        s = Vehicles.block(vk, Vehicles.CAR, colX - 1, rowZ - 2, lvl + 1);
                    }
                }
            }
            if (s != null) Util.set(lv, p, x, G + dy, z, s);
        }
    }

    // ------------------------------------------------------------------ houses

    private static void houses(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int px0 = l.x0() + 1, px1 = l.x1() - 1, pz0 = l.z0() + 1, pz1 = l.z1() - 1;
        boolean alongX = (px1 - px0) >= (pz1 - pz0);
        int total = alongX ? px1 - px0 + 1 : pz1 - pz0 + 1;
        int depth = alongX ? pz1 - pz0 + 1 : px1 - px0 + 1;
        int along = alongX ? x - px0 : z - pz0;
        int dep = alongX ? z - pz0 : x - px0;
        int idx = 0, acc = 0, w;
        while (true) {
            w = 13 + (int) (Rng.d(l.key(), idx, 2, 1) * 4);
            if (acc + w > total - 6) { w = total - acc; break; }
            if (along < acc + w) break;
            acc += w;
            idx++;
        }
        int ua = along - acc;
        long hk = Rng.h(l.key(), idx, 7, 7);
        pave(lv, p, l, x, z, G, Blocks.GRASS_BLOCK, wild * 0.5);
        Util.set(lv, p, x, G, z, Util.wear(S(Blocks.GRASS_BLOCK), Rng.d(hk, x, z, 3) , wild * 0.4));

        int fw = Math.max(7, w - 5), fa0 = (w - fw) / 2;
        int fd = Math.max(7, Math.min(10, depth - 6)), fdp0 = 3;
        int lx0 = ua - fa0, ld = dep - fdp0;
        boolean inH = lx0 >= 0 && lx0 < fw && ld >= 0 && ld < fd;
        if (!inH) {
            if (ua == 0 || ua == w - 1) { // hedge
                if (Rng.d(hk, x, z, 4) < 0.6) Util.set(lv, p, x, G + 1, z, Util.leaves(false, false));
            } else if (ua == w / 2 && dep < fdp0) {
                Util.set(lv, p, x, G, z, S(Blocks.DIRT_PATH));
            } else if (Rng.d(hk, 5, 0, 0) < 0.6) { // yard tree behind the house
                int ta = fa0 + 2 + (int) (Rng.d(hk, 6, 0, 0) * Math.max(1, fw - 4));
                int td = fdp0 + fd + 3;
                if (td < depth - 1) {
                    long tk = Rng.h(hk, 8, 8, 8);
                    int dx = ua - ta, dz = dep - td;
                    if (Math.abs(dx) <= 3 && Math.abs(dz) <= 3) {
                        for (int dy = 1; dy <= Trees.maxDy(tk); dy++) {
                            BlockState s = Trees.block(tk, ua, dep, ta, td, dy);
                            if (s != null) Util.set(lv, p, x, G + dy, z, s);
                        }
                    }
                }
            }
            return;
        }
        int floors = 1 + (Rng.d(hk, 1, 0, 0) < 0.4 ? 1 : 0);
        int wallTop = 3 + 4 * (floors - 1);
        Block wallB = pick(HOUSE_WALL, hk, 2);
        int ri = (int) (Rng.d(hk, 9, 0, 0) * ROOF_STAIRS.length);
        boolean ridgeAlong = Rng.d(hk, 10, 0, 0) < 0.5;
        int cMax = ridgeAlong ? fd - 1 : fw - 1, aMax = ridgeAlong ? fw - 1 : fd - 1;
        int c = ridgeAlong ? ld : lx0, a = ridgeAlong ? lx0 : ld;
        Direction plus = ridgeAlong ? (alongX ? Direction.SOUTH : Direction.EAST) : (alongX ? Direction.EAST : Direction.SOUTH);
        boolean wall = lx0 == 0 || lx0 == fw - 1 || ld == 0 || ld == fd - 1;
        boolean corner = (lx0 == 0 || lx0 == fw - 1) && (ld == 0 || ld == fd - 1);
        Util.set(lv, p, x, G, z, S(Blocks.COBBLESTONE));
        int roofMax = Math.min(cMax, 6) + 2;
        for (int dy = 1; dy <= wallTop + roofMax; dy++) {
            BlockState s = null;
            double r = Rng.d(hk, x, dy, z);
            if (dy <= wallTop) {
                int lvl = (dy - 1) & 3;
                if (floors == 2 && dy == 4) {
                    s = S(Blocks.OAK_PLANKS);
                } else if (wall) {
                    boolean door = ld == 0 && lx0 == fw / 2 && dy <= 2;
                    int pos = (lx0 == 0 || lx0 == fw - 1) ? ld : lx0;
                    if (door) s = null;
                    else if (r < 0.06 + l.dm()) s = null;
                    else if (corner) s = S(Blocks.OAK_LOG);
                    else if (lvl == 1 && pos % 3 == 1) s = r < 0.5 ? null : S(Blocks.GLASS);
                    else s = S(wallB);
                } else if (dy == 1 && lx0 == 1 && ld == fd - 2 && Rng.d(hk, 11, 0, 0) < 0.5) {
                    s = S(Blocks.CHEST);
                }
            } else {
                int dr = dy - wallTop - 1;
                s = gable(c, a, cMax, aMax, dr, ROOF_STAIRS[ri], ROOF_FULL[ri], ROOF_SLAB[ri], plus);
                if (s != null && r < 0.10 + l.dm()) s = null;
            }
            if (s != null) Util.put(lv, p, x, G + dy, z, s, LOOT_HOUSE);
        }
    }

    // ------------------------------------------------------------------ parks, plazas

    private static void park(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int cx = (l.x0() + l.x1()) / 2, cz = (l.z0() + l.z1()) / 2;
        long k = l.key();
        double r = Rng.d(k, x, z, 97);
        boolean path = Math.abs(x - cx) <= 1 || Math.abs(z - cz) <= 1;
        // pond
        boolean pond = Rng.d(k, 1, 1, 1) < 0.4 && Math.hypot(x - (cx + 7), z - (cz + 7)) < 5.5;
        if (pond) {
            int L = G - 1;
            Util.set(lv, p, x, L - 1, z, S(Blocks.CLAY));
            Util.set(lv, p, x, L, z, S(Blocks.WATER));
            Util.set(lv, p, x, G, z, Util.AIR);
            return;
        }
        BlockState s = path ? S(r < 0.6 ? Blocks.DIRT_PATH : Blocks.GRAVEL) : S(r < 0.04 ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK);
        Util.set(lv, p, x, G, z, s);
        if (!path) {
            BlockState pl = Util.plant(Rng.d(k, x, z, 98) * 0.9);
            if (pl != null) Util.set(lv, p, x, G + 1, z, pl);
        }
        // trees on a jittered 7x7 grid
        if (path) return;
        int gx = Math.floorDiv(x - l.x0(), 7), gz = Math.floorDiv(z - l.z0(), 7);
        for (int i = -1; i <= 1; i++) {
            for (int j = -1; j <= 1; j++) {
                long tk = Rng.h(k, gx + i, gz + j, 99);
                if (Rng.d(tk, 1, 1, 1) > 0.62) continue;
                int ax = l.x0() + (gx + i) * 7 + 1 + (int) (Rng.d(tk, 2, 2, 2) * 5);
                int az = l.z0() + (gz + j) * 7 + 1 + (int) (Rng.d(tk, 3, 3, 3) * 5);
                if (Math.abs(ax - cx) <= 2 || Math.abs(az - cz) <= 2) continue;
                if (ax < l.x0() + 3 || ax > l.x1() - 3 || az < l.z0() + 3 || az > l.z1() - 3) continue;
                if (Math.abs(x - ax) > 3 || Math.abs(z - az) > 3) continue;
                for (int dy = 1; dy <= Trees.maxDy(tk); dy++) {
                    BlockState ts = Trees.block(tk, x, z, ax, az, dy);
                    if (ts != null) Util.set(lv, p, x, G + dy, z, ts);
                }
            }
        }
    }

    private static void plaza(WorldGenLevel lv, BlockPos.MutableBlockPos p, Layout.Lot l, int x, int z, int G, double wild) {
        int cx = (l.x0() + l.x1()) / 2, cz = (l.z0() + l.z1()) / 2;
        double r = Rng.d(l.key(), x, z, 100);
        Block base = ((x + z) & 3) < 2 ? Blocks.STONE_BRICKS : Blocks.SMOOTH_STONE;
        double d = Math.hypot(x - cx, z - cz);
        if (d < 5.5) {
            if (d >= 4.0) { // fountain wall
                Util.set(lv, p, x, G, z, S(Blocks.STONE_BRICKS));
                Util.set(lv, p, x, G + 1, z, S(r < 0.2 ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS));
            } else {
                Util.set(lv, p, x, G, z, S(Blocks.WATER));
                if (x == cx && z == cz) {
                    for (int dy = 1; dy <= 4; dy++) Util.set(lv, p, x, G + dy, z, S(Blocks.QUARTZ_PILLAR));
                    Util.set(lv, p, x, G + 5, z, S(Blocks.CHISELED_STONE_BRICKS));
                }
            }
            return;
        }
        pave(lv, p, l, x, z, G, base, wild);
        // trees in the corners
        int[][] corners = {{l.x0() + 4, l.z0() + 4}, {l.x1() - 4, l.z0() + 4}, {l.x0() + 4, l.z1() - 4}, {l.x1() - 4, l.z1() - 4}};
        for (int i = 0; i < 4; i++) {
            int ax = corners[i][0], az = corners[i][1];
            if (Math.abs(x - ax) > 3 || Math.abs(z - az) > 3) continue;
            long tk = Rng.h(l.key(), i, 5, 5);
            if (Rng.d(tk, 1, 1, 1) > 0.75) continue;
            if (x == ax && z == az) Util.set(lv, p, x, G, z, S(Blocks.COARSE_DIRT));
            for (int dy = 1; dy <= Trees.maxDy(tk); dy++) {
                BlockState ts = Trees.block(tk, x, z, ax, az, dy);
                if (ts != null) Util.set(lv, p, x, G + dy, z, ts);
            }
        }
    }
}
