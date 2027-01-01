package immersive_aircraft.client.render.entity.renderer.utils;

import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Random;

/**
 * Deterministic, real-time damage appearance for the biplane texture and faces.
 *
 * <p>Health is mapped to five discrete damage stages (pristine, scratched, sooted,
 * broken, wrecked). Each stage derives a new ARGB texture from the pristine biplane
 * PNG by adding fine scratches, soot/engine scorching, jagged missing-panel holes and
 * chipped edges without ever turning transparent texels opaque. The companion
 * {@link #faceDamage(int, String, int)} gives per-face soot tinting and rare hidden
 * (broken-off) faces so damage reads from the actual pixels and geometry rather than
 * from a blanket vertex-colour darkening.</p>
 *
 * <p>Pure Java 8 with only {@code java.awt.image.BufferedImage}; no Minecraft or
 * client-only imports so the transform is unit-testable on the test classpath.</p>
 */
public final class DamageAppearance {
    /** Health thresholds for stages 0 (pristine), 1, 2, 3 and 4 (wrecked). */
    public static final float[] STAGE_THRESHOLDS = {0.85f, 0.65f, 0.40f, 0.18f};
    public static final int STAGE_COUNT = STAGE_THRESHOLDS.length + 1;
    public static final int TEXTURE_SIZE = 128;
    /** Engine / propeller / nose region in 128x128 biplane.png pixel coordinates. */
    public static final int ENGINE_X0 = 60;
    public static final int ENGINE_Y0 = 0;
    public static final int ENGINE_X1 = 88;
    public static final int ENGINE_Y1 = 48;
    /** Engine RGB multiplier per stage (stage 1..4). */
    public static final float[] ENGINE_MULTIPLIER = {1.0f, 0.75f, 0.55f, 0.38f, 0.22f};
    /** Maximum share of opaque texels that may be punched out as missing panels. */
    public static final float MAX_HOLES_FRACTION = 0.12f;
    private static final int SOOT_R = 24;
    private static final int SOOT_G = 20;
    private static final int SOOT_B = 18;
    private static final String[] STAGE_NAMES = {"PRISTINE", "SCRATCHED", "SOOTED", "BROKEN", "WRECKED"};

    /** Per-face appearance adjustment derived from damage stage, object name and face index. */
    public static final class FaceDamage {
        /** True when the panel is broken off and the face should not be submitted. */
        public final boolean hidden;
        /** Additional RGB darkening in 0..0.60 applied to the face's vertices. */
        public final float soot;

        public FaceDamage(boolean hidden, float soot) {
            this.hidden = hidden;
            this.soot = soot;
        }
    }

    private DamageAppearance() {
    }

    /** Maps normalized health to a stable damage stage 0..4 (NaN is pristine). */
    public static int stageFor(float health) {
        if (Float.isNaN(health)) {
            return 0;
        }
        for (int i = 0; i < STAGE_THRESHOLDS.length; i++) {
            if (health >= STAGE_THRESHOLDS[i]) {
                return i;
            }
        }
        return STAGE_THRESHOLDS.length;
    }

    public static String stageName(int stage) {
        return stage >= 0 && stage < STAGE_NAMES.length ? STAGE_NAMES[stage] : "UNKNOWN";
    }

    /** Returns a description of one face's damage, deterministic for the given inputs. */
    public static FaceDamage faceDamage(int stage, String objectName, int faceIndex) {
        int s = clampStage(stage);
        String name = objectName == null ? "" : objectName;
        String lower = name.toLowerCase(Locale.ROOT);
        boolean banner = lower.contains("banner");
        boolean engine = name.equals("mesh");
        long hash = hash(name, faceIndex, s);
        int roll = (int) (((hash >>> 16) & 0x7FFFFFFFL) % 100L);
        float jitter = (hash & 0xFFFFL) / 65535.0f;

        // Never hide face 0 of an object and never hide banner faces: every object
        // retains at least one face, and hidden faces stay below 15% of all faces.
        boolean hidden = s >= 3 && !banner && faceIndex > 0 && roll < (s == 3 ? 8 : 12);

        float soot = 0.0f;
        if (s >= 1) {
            soot = (s - 1) * 0.08f + jitter * (0.06f + s * 0.04f);
            if (engine) {
                soot += 0.06f + s * 0.07f;
            }
            if (banner) {
                soot *= 0.25f;
            }
            soot = Math.min(0.60f, soot);
        }
        return new FaceDamage(hidden, soot);
    }

    /**
     * Produces a NEW ARGB image with stage-specific damage; never mutates {@code pristine}.
     * Fully transparent pixels are never made opaque.
     */
    public static BufferedImage applyDamage(BufferedImage pristine, int stage) {
        if (pristine == null) {
            throw new IllegalArgumentException("pristine image must not be null");
        }
        int s = clampStage(stage);
        int w = pristine.getWidth();
        int h = pristine.getHeight();
        int[] pixels = pristine.getRGB(0, 0, w, h, null, 0, w);
        BufferedImage result = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        if (s == 0) {
            result.setRGB(0, 0, w, h, pixels, 0, w);
            return result;
        }

        Random random = new Random(3301L + s * 97L);
        float sx = w / (float) TEXTURE_SIZE;
        float sy = h / (float) TEXTURE_SIZE;
        int engineX0 = (int) (ENGINE_X0 * sx);
        int engineY0 = (int) (ENGINE_Y0 * sy);
        int engineX1 = Math.min(w, (int) Math.ceil(ENGINE_X1 * sx));
        int engineY1 = Math.min(h, (int) Math.ceil(ENGINE_Y1 * sy));

        int opaqueCount = 0;
        for (int p : pixels) {
            if ((p >>> 24) != 0) {
                opaqueCount++;
            }
        }
        int remainingHoles = (int) (opaqueCount * MAX_HOLES_FRACTION);

        // Stage 1+: fine diagonal scratches and small soot speckles across painted areas.
        int scratches = s == 1 ? 14 : s == 2 ? 28 : s == 3 ? 44 : 60;
        for (int i = 0; i < scratches; i++) {
            int x = random.nextInt(w);
            int y = random.nextInt(h);
            int length = 10 + random.nextInt(28) + s * 4;
            int dx = random.nextBoolean() ? 1 : -1;
            int dy = random.nextBoolean() ? 1 : -1;
            boolean bright = random.nextBoolean();
            float strength = 0.25f + random.nextFloat() * 0.45f;
            int tr = bright ? 220 : 48;
            int tg = bright ? 224 : 44;
            int tb = bright ? 230 : 40;
            for (int step = 0; step < length; step++) {
                int px = x + dx * step;
                int py = y + dy * step;
                if (px < 0 || px >= w || py < 0 || py >= h) {
                    break;
                }
                int idx = py * w + px;
                if ((pixels[idx] >>> 24) != 0) {
                    pixels[idx] = blend(pixels[idx], tr, tg, tb, strength);
                }
            }
        }
        int speckles = 60 * s;
        for (int i = 0; i < speckles; i++) {
            int px;
            int py;
            if (random.nextFloat() < 0.45f) {
                px = engineX0 + random.nextInt(Math.max(1, engineX1 - engineX0));
                py = engineY0 + random.nextInt(Math.max(1, engineY1 - engineY0));
            } else {
                px = random.nextInt(w);
                py = random.nextInt(h);
            }
            int idx = py * w + px;
            if ((pixels[idx] >>> 24) != 0) {
                pixels[idx] = blend(pixels[idx], SOOT_R, SOOT_G, SOOT_B, 0.35f + random.nextFloat() * 0.45f);
            }
        }

        // Stage 2+: radial soot patches concentrated on the engine plus scattered fuselage/wings.
        if (s >= 2) {
            int patches = 6 + s * 4;
            for (int i = 0; i < patches; i++) {
                int cx;
                int cy;
                if (i < patches / 2) {
                    cx = engineX0 + random.nextInt(Math.max(1, engineX1 - engineX0));
                    cy = engineY0 + random.nextInt(Math.max(1, engineY1 - engineY0));
                } else {
                    cx = random.nextInt(w);
                    cy = random.nextInt(h);
                }
                int radius = (int) Math.round((3 + random.nextInt(6) + s) * Math.min(sx, sy));
                float centerStrength = 0.45f + 0.10f * s;
                int r2 = Math.max(1, radius * radius);
                for (int dy = -radius; dy <= radius; dy++) {
                    int py = cy + dy;
                    if (py < 0 || py >= h) {
                        continue;
                    }
                    for (int dx = -radius; dx <= radius; dx++) {
                        int px = cx + dx;
                        if (px < 0 || px >= w) {
                            continue;
                        }
                        int d2 = dx * dx + dy * dy;
                        if (d2 > r2) {
                            continue;
                        }
                        int idx = py * w + px;
                        if ((pixels[idx] >>> 24) != 0) {
                            float falloff = 1.0f - (float) d2 / r2;
                            pixels[idx] = blend(pixels[idx], SOOT_R, SOOT_G, SOOT_B, centerStrength * falloff);
                        }
                    }
                }
            }

            // Jagged missing-panel holes (alpha = 0) on painted areas only.
            int clusters = (s - 1) * 7;
            for (int i = 0; i < clusters && remainingHoles > 0; i++) {
                int cx = random.nextInt(w);
                int cy = s >= 3 && random.nextFloat() < 0.3f ? random.nextInt(Math.max(1, engineY1)) : random.nextInt(h);
                int radius = 2 + s / 2 + random.nextInt(2 + s);
                int r2 = Math.max(1, radius * radius);
                for (int dy = -radius; dy <= radius && remainingHoles > 0; dy++) {
                    int py = cy + dy;
                    if (py < 0 || py >= h) {
                        continue;
                    }
                    for (int dx = -radius; dx <= radius && remainingHoles > 0; dx++) {
                        int px = cx + dx;
                        if (px < 0 || px >= w || dx * dx + dy * dy > r2) {
                            continue;
                        }
                        if (random.nextFloat() < 0.72f) {
                            int idx = py * w + px;
                            if ((pixels[idx] >>> 24) != 0) {
                                pixels[idx] = 0;
                                remainingHoles--;
                            }
                        }
                    }
                }
            }
        }

        // Stage 3+: chipped leading edges along the silhouette of the painted area.
        if (s >= 3) {
            float chipChance = 0.03f * (s - 2);
            for (int y = 0; y < h && remainingHoles > 0; y++) {
                for (int edge = 0; edge < 2 && remainingHoles > 0; edge++) {
                    for (int x = 0; x < w; x++) {
                        int px = edge == 0 ? x : w - 1 - x;
                        int idx = y * w + px;
                        if ((pixels[idx] >>> 24) != 0) {
                            if (random.nextFloat() < chipChance) {
                                pixels[idx] = 0;
                                remainingHoles--;
                            }
                            break;
                        }
                    }
                }
            }
            for (int x = 0; x < w && remainingHoles > 0; x++) {
                for (int edge = 0; edge < 2 && remainingHoles > 0; edge++) {
                    for (int y = 0; y < h; y++) {
                        int py = edge == 0 ? y : h - 1 - y;
                        int idx = py * w + x;
                        if ((pixels[idx] >>> 24) != 0) {
                            if (random.nextFloat() < chipChance) {
                                pixels[idx] = 0;
                                remainingHoles--;
                            }
                            break;
                        }
                    }
                }
            }
        }

        // Engine rectangle is progressively darkened so the engine reads as soot-blackened.
        float engineMult = ENGINE_MULTIPLIER[s];
        for (int y = engineY0; y < engineY1; y++) {
            for (int x = engineX0; x < engineX1; x++) {
                int idx = y * w + x;
                int p = pixels[idx];
                if ((p >>> 24) != 0) {
                    pixels[idx] = scaleRGB(p, engineMult);
                }
            }
        }

        result.setRGB(0, 0, w, h, pixels, 0, w);
        return result;
    }

    private static int clampStage(int stage) {
        return Math.max(0, Math.min(STAGE_COUNT - 1, stage));
    }

    private static int blend(int argb, int tr, int tg, int tb, float amount) {
        float a = Math.max(0.0f, Math.min(1.0f, amount));
        int r = (int) (((argb >>> 16) & 0xFF) * (1.0f - a) + tr * a);
        int g = (int) (((argb >>> 8) & 0xFF) * (1.0f - a) + tg * a);
        int b = (int) ((argb & 0xFF) * (1.0f - a) + tb * a);
        return (argb & 0xFF000000)
                | (Math.max(0, Math.min(255, r)) << 16)
                | (Math.max(0, Math.min(255, g)) << 8)
                | Math.max(0, Math.min(255, b));
    }

    private static int scaleRGB(int argb, float mult) {
        int r = (int) (((argb >>> 16) & 0xFF) * mult);
        int g = (int) (((argb >>> 8) & 0xFF) * mult);
        int b = (int) ((argb & 0xFF) * mult);
        return (argb & 0xFF000000)
                | (Math.max(0, Math.min(255, r)) << 16)
                | (Math.max(0, Math.min(255, g)) << 8)
                | Math.max(0, Math.min(255, b));
    }

    private static long hash(String name, int faceIndex, int stage) {
        long h = 0xC2B2AE3D27D4EB4FL;
        for (int i = 0; i < name.length(); i++) {
            h = (h ^ name.charAt(i)) * 0x100000001B3L;
        }
        h ^= (faceIndex + 1L) * 0x9E3779B97F4A7C15L;
        h ^= (stage + 1L) * 0xBF58476D1CE4E5B9L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }
}
