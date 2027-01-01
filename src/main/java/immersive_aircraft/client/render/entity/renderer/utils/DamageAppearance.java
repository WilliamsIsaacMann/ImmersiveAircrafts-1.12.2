package immersive_aircraft.client.render.entity.renderer.utils;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * Deterministic, cumulative, reversible real-time damage appearance for the biplane.
 *
 * <p>Health maps to five discrete stages (pristine, scratched, sooted, broken, wrecked).
 * All damage is expressed as ONE fixed ordered list of events built once from a single
 * {@code new Random(3301)}: thin diagonal scratches on canonical non-wing anchors,
 * reinforcements that darken/widen those same scratch lines, small charcoal soot streaks
 * around those anchors, and finally small chips at those anchors. Stage {@code k} simply
 * applies events {@code 0 .. MARKS_PER_STAGE[k]-1} to a fresh copy of the pristine PNG,
 * followed by the stage's gentle engine multiplier. Consequently damage only ever builds
 * on existing marks, repairing strips exactly the same events in reverse (no new marks
 * appear), and every pixel's luminance is monotonically non-increasing with stage.</p>
 *
 * <p>The wing UV rectangle ({@code x >= WING_X0}) is strictly excluded from every event,
 * so wings never acquire random dark spots; they keep their pristine pixels at all stages.
 * Companion {@link #faceDamage(int, String, int)} uses a stage-independent hash so per-face
 * soot and hidden panels never reshuffle on repair.</p>
 *
 * <p>Pure Java 8 with only {@code java.awt.image.BufferedImage}; no Minecraft or
 * client-only imports so the transform is unit-testable on the test classpath.</p>
 */
public final class DamageAppearance {
    /** Health thresholds for stages 0 (pristine), 1, 2, 3 and 4 (wrecked). */
    public static final float[] STAGE_THRESHOLDS = {0.85f, 0.65f, 0.40f, 0.18f};
    public static final int STAGE_COUNT = STAGE_THRESHOLDS.length + 1;
    public static final int TEXTURE_SIZE = 128;
    /** First wing pixel x in 128x128 biplane.png; x &gt;= WING_X0 is never damaged. */
    public static final int WING_X0 = 88;
    /** Engine / propeller / nose region in 128x128 biplane.png pixel coordinates. */
    public static final int ENGINE_X0 = 60;
    public static final int ENGINE_Y0 = 0;
    public static final int ENGINE_X1 = 88;
    public static final int ENGINE_Y1 = 48;
    /** Gentle, moderate engine RGB multiplier per stage; never blackens the engine. */
    public static final float[] ENGINE_MULTIPLIER = {1.0f, 0.94f, 0.86f, 0.77f, 0.68f};
    /** Number of canonical scratch anchors shared by every damage event. */
    public static final int SCRATCH_COUNT = 16;
    /** Canonical event prefix length for each stage (monotonic, cumulative). */
    public static final int[] MARKS_PER_STAGE = {0, 16, 32, 52, 72};
    /** Maximum share of opaque non-wing texels that may be punched out as chips. */
    public static final float MAX_HOLES_FRACTION = 0.05f;
    /** Charcoal colour targeted by soot streaks (darken-only, never brightens). */
    public static final int SOOT_R = 60;
    public static final int SOOT_G = 52;
    public static final int SOOT_B = 46;
    /** Hard cap on per-face vertex soot. */
    public static final float MAX_FACE_SOOT = 0.25f;
    /** Lower bound on any damaged RGB channel so pixels never turn pure black. */
    private static final int MIN_DAMAGED_CHANNEL = 32;
    private static final String[] STAGE_NAMES = {"PRISTINE", "SCRATCHED", "SOOTED", "BROKEN", "WRECKED"};

    /** Event kinds in canonical order. */
    public static final int EVENT_SCRATCH = 0;
    public static final int EVENT_REINFORCE = 1;
    public static final int EVENT_SOOT = 2;
    public static final int EVENT_CHIP = 3;

    /** One canonical diagonal scratch anchor in 128x128 texture space. */
    public static final class ScratchAnchor {
        public final int x;
        public final int y;
        public final int dx;
        public final int dy;
        public final int length;
        public final float strength;

        private ScratchAnchor(int x, int y, int dx, int dy, int length, float strength) {
            this.x = x;
            this.y = y;
            this.dx = dx;
            this.dy = dy;
            this.length = length;
            this.strength = strength;
        }
    }

    /** One deterministic, cumulative damage event tied to a {@link ScratchAnchor}. */
    public static final class DamageEvent {
        public final int kind;
        public final int anchorIndex;
        public final int radius;
        public final float strength;
        public final int seed;

        private DamageEvent(int kind, int anchorIndex, int radius, float strength, int seed) {
            this.kind = kind;
            this.anchorIndex = anchorIndex;
            this.radius = radius;
            this.strength = strength;
            this.seed = seed;
        }
    }

    /** Per-face appearance adjustment derived from damage stage, object name and face index. */
    public static final class FaceDamage {
        /** True when the panel is broken off and the face should not be submitted. */
        public final boolean hidden;
        /** Additional RGB darkening in 0..0.25 applied to the face's vertices. */
        public final float soot;

        public FaceDamage(boolean hidden, float soot) {
            this.hidden = hidden;
            this.soot = soot;
        }
    }

    /** Curated painted, non-wing centres (nose/engine, fuselage, tail/canopy). */
    private static final int[][] ANCHOR_SEEDS = {
            {68, 4}, {80, 10}, {74, 16}, {68, 22}, {80, 28}, {74, 34}, {68, 40},
            {14, 4}, {26, 10}, {20, 22}, {14, 46}, {26, 52},
            {38, 64}, {50, 70}, {68, 76}, {62, 82}
    };

    private static final ScratchAnchor[] ANCHORS;
    private static final DamageEvent[] EVENTS;
    private static final List<ScratchAnchor> ANCHOR_LIST;
    private static final List<DamageEvent> EVENT_LIST;

    static {
        Random random = new Random(3301L);
        ANCHORS = buildAnchors(random);
        EVENTS = buildEvents(random);
        ANCHOR_LIST = Collections.unmodifiableList(Arrays.asList(ANCHORS));
        EVENT_LIST = Collections.unmodifiableList(Arrays.asList(EVENTS));
    }

    private DamageAppearance() {
    }

    private static ScratchAnchor[] buildAnchors(Random random) {
        ScratchAnchor[] anchors = new ScratchAnchor[SCRATCH_COUNT];
        for (int i = 0; i < anchors.length; i++) {
            int seedX = ANCHOR_SEEDS[i][0];
            int seedY = ANCHOR_SEEDS[i][1];
            int x = clamp(seedX + random.nextInt(5) - 2, 8, WING_X0 - 8);
            int y = clamp(seedY + random.nextInt(5) - 2, 2, 105);
            int dx = random.nextBoolean() ? 1 : -1;
            int dy = random.nextBoolean() ? 1 : -1;
            int length = 8 + random.nextInt(9);
            float strength = 0.14f + random.nextFloat() * 0.16f;
            anchors[i] = new ScratchAnchor(x, y, dx, dy, length, strength);
        }
        return anchors;
    }

    private static DamageEvent[] buildEvents(Random random) {
        int total = MARKS_PER_STAGE[MARKS_PER_STAGE.length - 1];
        DamageEvent[] events = new DamageEvent[total];
        for (int i = 0; i < total; i++) {
            int anchor = i % SCRATCH_COUNT;
            int kind;
            int radius = 0;
            float strength;
            if (i < MARKS_PER_STAGE[1]) {
                kind = EVENT_SCRATCH;
                strength = ANCHORS[anchor].strength;
            } else if (i < MARKS_PER_STAGE[2]) {
                kind = EVENT_REINFORCE;
                radius = 1;
                strength = 0.10f + random.nextFloat() * 0.10f;
            } else if (i < MARKS_PER_STAGE[3]) {
                kind = EVENT_SOOT;
                radius = 2 + random.nextInt(4);
                strength = 0.20f + random.nextFloat() * 0.20f;
            } else {
                kind = EVENT_CHIP;
                radius = 1 + random.nextInt(2);
                strength = 0.55f + random.nextFloat() * 0.30f;
            }
            events[i] = new DamageEvent(kind, anchor, radius, strength, random.nextInt());
        }
        return events;
    }

    /** Immutable canonical scratch anchors shared by all damage events. */
    public static List<ScratchAnchor> scratchAnchors() {
        return ANCHOR_LIST;
    }

    /** Immutable canonical ordered damage event list (stage k uses its first MARKS_PER_STAGE[k]). */
    public static List<DamageEvent> damageEvents() {
        return EVENT_LIST;
    }

    /** Anchor index reused by the given canonical damage event. */
    public static int damageEventAnchor(int eventIndex) {
        return EVENTS[clamp(eventIndex, 0, EVENTS.length - 1)].anchorIndex;
    }

    /** Kind of the given canonical damage event ({@code EVENT_SCRATCH/REINFORCE/SOOT/CHIP}). */
    public static int damageEventKind(int eventIndex) {
        return EVENTS[clamp(eventIndex, 0, EVENTS.length - 1)].kind;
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

    /**
     * Returns a description of one face's damage. The hash excludes {@code stage}, so
     * hidden panels and soot jitter are fixed per face and never reshuffle when repairing.
     */
    public static FaceDamage faceDamage(int stage, String objectName, int faceIndex) {
        int s = clampStage(stage);
        String name = objectName == null ? "" : objectName;
        String lower = name.toLowerCase(Locale.ROOT);
        boolean banner = lower.contains("banner");
        boolean engine = name.equals("mesh");
        long hash = hash(name, faceIndex);
        int roll = (int) (((hash >>> 16) & 0x7FFFFFFFL) % 100L);
        float jitter = (hash & 0xFFFFL) / 65535.0f;

        // Never hide face 0 of an object and never hide banner faces: every object
        // retains at least one face, hidden faces stay below 8% of all faces, and
        // stage 3 hidden faces are a strict subset of stage 4 hidden faces.
        boolean hidden = s >= 3 && !banner && faceIndex > 0 && roll < (s == 3 ? 4 : 7);

        float soot = 0.0f;
        if (s >= 1) {
            soot = (s - 1) * 0.035f + jitter * (0.04f + 0.015f * s);
            if (engine) {
                soot += 0.015f + s * 0.015f;
            }
            if (banner) {
                soot *= 0.25f;
            }
            soot = Math.min(MAX_FACE_SOOT, soot);
        }
        return new FaceDamage(hidden, soot);
    }

    /**
     * Produces a NEW ARGB image by applying a canonical prefix of damage events to
     * {@code pristine}; never mutates {@code pristine}. Fully transparent pixels are
     * never made opaque, and no pixel is ever brightened.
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

        float sx = w / (float) TEXTURE_SIZE;
        float sy = h / (float) TEXTURE_SIZE;
        int wingX0 = Math.min(w, Math.round(WING_X0 * sx));
        int engineX0 = (int) (ENGINE_X0 * sx);
        int engineY0 = (int) (ENGINE_Y0 * sy);
        int engineX1 = Math.min(wingX0, (int) Math.ceil(ENGINE_X1 * sx));
        int engineY1 = Math.min(h, (int) Math.ceil(ENGINE_Y1 * sy));

        int nonWingOpaque = 0;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < wingX0; x++) {
                if ((pixels[y * w + x] >>> 24) != 0) {
                    nonWingOpaque++;
                }
            }
        }
        int[] remainingHoles = {Math.round(nonWingOpaque * MAX_HOLES_FRACTION)};

        int eventCount = MARKS_PER_STAGE[s];
        for (int i = 0; i < eventCount; i++) {
            applyEvent(pixels, w, h, sx, sy, wingX0, remainingHoles, EVENTS[i], ANCHORS[EVENTS[i].anchorIndex]);
        }

        // Gentle engine darkening applied once from the cumulative event result.
        float engineMult = ENGINE_MULTIPLIER[s];
        for (int y = engineY0; y < engineY1; y++) {
            for (int x = engineX0; x < engineX1; x++) {
                int idx = y * w + x;
                int p = pixels[idx];
                if ((p >>> 24) != 0) {
                    pixels[idx] = darkenMultiply(p, engineMult, MIN_DAMAGED_CHANNEL);
                }
            }
        }

        result.setRGB(0, 0, w, h, pixels, 0, w);
        return result;
    }

    private static void applyEvent(int[] pixels, int w, int h, float sx, float sy, int wingX0,
                                   int[] remainingHoles, DamageEvent event, ScratchAnchor anchor) {
        int ax = Math.round(anchor.x * sx);
        int ay = Math.round(anchor.y * sy);
        int length = Math.max(1, Math.round(anchor.length * Math.min(sx, sy)));
        int radius = Math.max(0, Math.round(event.radius * Math.min(sx, sy)));
        switch (event.kind) {
            case EVENT_SCRATCH:
                drawScratch(pixels, w, h, wingX0, ax, ay, anchor.dx, anchor.dy, length,
                        0, 1.0f - event.strength);
                break;
            case EVENT_REINFORCE:
                // Same scratch line, slightly widened and darker at the same spot.
                drawScratch(pixels, w, h, wingX0, ax, ay, anchor.dx, anchor.dy, length,
                        radius, 1.0f - event.strength);
                break;
            case EVENT_SOOT:
                drawSoot(pixels, w, h, wingX0, ax, ay, anchor.dx * radius, anchor.dy * radius,
                        radius, event.strength);
                break;
            case EVENT_CHIP:
                drawChip(pixels, w, h, wingX0, ax, ay, radius, event.strength, event.seed, remainingHoles);
                break;
            default:
                break;
        }
    }

    private static void drawScratch(int[] pixels, int w, int h, int wingX0,
                                    int x, int y, int dx, int dy, int length,
                                    int halfWidth, float factor) {
        for (int step = 0; step < length; step++) {
            int cx = x + dx * step;
            int cy = y + dy * step;
            for (int ox = -halfWidth; ox <= halfWidth; ox++) {
                for (int oy = -halfWidth; oy <= halfWidth; oy++) {
                    if (Math.abs(ox) + Math.abs(oy) > halfWidth + 1) {
                        continue;
                    }
                    int px = cx + ox;
                    int py = cy + oy;
                    if (px < 0 || px >= wingX0 || py < 0 || py >= h) {
                        continue;
                    }
                    int idx = py * w + px;
                    if ((pixels[idx] >>> 24) != 0) {
                        pixels[idx] = darkenMultiply(pixels[idx], factor, MIN_DAMAGED_CHANNEL);
                    }
                }
            }
        }
    }

    private static void drawSoot(int[] pixels, int w, int h, int wingX0,
                                 int ax, int ay, int stretchX, int stretchY,
                                 int radius, float strength) {
        int r = Math.max(1, radius);
        int r2 = r * r;
        for (int dy = -r; dy <= r; dy++) {
            int py = ay + dy;
            if (py < 0 || py >= h) {
                continue;
            }
            for (int dx = -r; dx <= r; dx++) {
                int px = ax + dx;
                if (px < 0 || px >= wingX0) {
                    continue;
                }
                int d2 = dx * dx + dy * dy;
                if (d2 > r2) {
                    continue;
                }
                // Slight streak along the scratch direction, still within the small radius.
                int sx = ax + stretchX;
                int sy = ay + stretchY;
                int sd2 = (px - sx) * (px - sx) + (py - sy) * (py - sy);
                int best = Math.min(d2, sd2);
                if (best > r2) {
                    continue;
                }
                float falloff = 1.0f - best / (float) r2;
                int idx = py * w + px;
                if ((pixels[idx] >>> 24) != 0) {
                    pixels[idx] = darkenToward(pixels[idx], SOOT_R, SOOT_G, SOOT_B, strength * falloff);
                }
            }
        }
    }

    private static void drawChip(int[] pixels, int w, int h, int wingX0,
                                 int ax, int ay, int radius, float density, int seed,
                                 int[] remainingHoles) {
        if (radius < 1 || remainingHoles[0] <= 0) {
            return;
        }
        Random random = new Random(seed);
        int r = Math.max(1, radius);
        int r2 = r * r;
        for (int dy = -r; dy <= r && remainingHoles[0] > 0; dy++) {
            int py = ay + dy;
            if (py < 0 || py >= h) {
                continue;
            }
            for (int dx = -r; dx <= r && remainingHoles[0] > 0; dx++) {
                int px = ax + dx;
                if (px < 0 || px >= wingX0 || dx * dx + dy * dy > r2) {
                    continue;
                }
                if (random.nextFloat() < density) {
                    int idx = py * w + px;
                    if ((pixels[idx] >>> 24) != 0) {
                        pixels[idx] = 0;
                        remainingHoles[0]--;
                    }
                }
            }
        }
    }

    private static int clampStage(int stage) {
        return clamp(stage, 0, STAGE_COUNT - 1);
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    /** Darkening-only blend; a channel can never increase and never falls below {@code floor}. */
    private static int darkenToward(int argb, int tr, int tg, int tb, float amount) {
        float a = Math.max(0.0f, Math.min(1.0f, amount));
        int r = channelDarken((argb >>> 16) & 0xFF, (int) (((argb >>> 16) & 0xFF) * (1.0f - a) + tr * a));
        int g = channelDarken((argb >>> 8) & 0xFF, (int) (((argb >>> 8) & 0xFF) * (1.0f - a) + tg * a));
        int b = channelDarken(argb & 0xFF, (int) ((argb & 0xFF) * (1.0f - a) + tb * a));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    /** Multiplicative darkening with a brightness floor; never brightens a pixel. */
    private static int darkenMultiply(int argb, float factor, int floor) {
        int r = channelDarken((argb >>> 16) & 0xFF, (int) (((argb >>> 16) & 0xFF) * factor));
        int g = channelDarken((argb >>> 8) & 0xFF, (int) (((argb >>> 8) & 0xFF) * factor));
        int b = channelDarken(argb & 0xFF, (int) ((argb & 0xFF) * factor));
        return (argb & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int channelDarken(int original, int candidate) {
        return Math.min(original, Math.max(MIN_DAMAGED_CHANNEL, Math.min(255, candidate)));
    }

    /** Stage-independent face hash so marks never reshuffle when damage is repaired. */
    private static long hash(String name, int faceIndex) {
        long h = 0xC2B2AE3D27D4EB4FL;
        for (int i = 0; i < name.length(); i++) {
            h = (h ^ name.charAt(i)) * 0x100000001B3L;
        }
        h ^= (faceIndex + 1L) * 0x9E3779B97F4A7C15L;
        h ^= h >>> 33;
        h *= 0xFF51AFD7ED558CCDL;
        h ^= h >>> 33;
        h *= 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return h;
    }
}
