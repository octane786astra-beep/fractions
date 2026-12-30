import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import javax.imageio.ImageIO;

/**
 * Renders the launcher's own wallpapers by marching rays through signed distance fields.
 *
 * Usage: java Wallpapers.java OUTPUT_DIR WIDTH HEIGHT SAMPLES [theme ...]
 *   WIDTH and HEIGHT in pixels, SAMPLES is the anti-aliasing grid per side (1 to 4).
 *   Themes: forms, dunes, folds, orbit. All four when none is named.
 *
 * The shipped files use 1080 2400 3 for forms and orbit, 1080 2400 2 for dunes and folds.
 *
 * Each theme gives two PNG files, NAME_dark.png and NAME_light.png. Convert each one with
 *   ffmpeg -i NAME_dark.png -c:v libwebp -lossless 1 -q:v 100 -compression_level 6 wallpaper_NAME_dark.webp
 * Lossless on purpose: lossy WebP removes the fine dither, and the gradients then show bands and blocks.
 * The ordered dither repeats, so the lossless files stay small.
 */
public final class Wallpapers {

    static final int THREADS = 2;

    /** A scene: a distance field, a camera pitch, a light direction and tone settings. */
    abstract static class Scene {
        final String name;
        /** Camera pitch in radians; 0 looks along -z. */
        double pitch = 0.0;
        /** Direction towards the light. */
        double lx = -0.5, ly = 0.7, lz = 0.5;
        /** Higher is a harder shadow edge. */
        double shadowHardness = 5.0;
        /** Largest safe fraction of the field value to step by. */
        double stepScale = 1.0;
        double far = 9.0;
        double darkKey = 0.85, darkFill = 0.35, darkGamma = 1.0;
        double lightKey = 0.55, lightFill = 0.75, lightGamma = 0.9;

        Scene(String name) {
            this.name = name;
        }

        /** Centre and reach of the bright pool on screen, in screen widths from the middle. */
        double poolU = -0.2, poolV = 0.4, poolReach = 1.7;

        abstract double map(double x, double y, double z);

        /** The field that casts shadows. Very thin parts can be left out: a wide light hides their shadow. */
        double casters(double x, double y, double z) {
            return map(x, y, z);
        }

        /** Relative brightness of the surface at a point. */
        double tint(double x, double y, double z) {
            return 1.0;
        }

        final void light(double x, double y, double z) {
            double n = Math.sqrt(x * x + y * y + z * z);
            lx = x / n;
            ly = y / n;
            lz = z / n;
        }
    }

    // ---- Distance helpers ----

    static double smoothMin(double a, double b, double k) {
        double h = Math.max(k - Math.abs(a - b), 0.0) / k;
        return Math.min(a, b) - h * h * k * 0.25;
    }

    /** Upright cylinder from the given top downwards, with rounded edges. */
    static double column(double x, double y, double z, double cx, double cz, double r, double top, double round) {
        double dx = x - cx;
        double dz = z - cz;
        double side = Math.sqrt(dx * dx + dz * dz) - r + round;
        double cap = y - top + round;
        double ox = Math.max(side, 0.0);
        double oy = Math.max(cap, 0.0);
        return Math.min(Math.max(side, cap), 0.0) + Math.sqrt(ox * ox + oy * oy) - round;
    }

    static double sphere(double x, double y, double z, double cx, double cy, double cz, double r) {
        double dx = x - cx;
        double dy = y - cy;
        double dz = z - cz;
        return Math.sqrt(dx * dx + dy * dy + dz * dz) - r;
    }

    /** Ring around a centre, lying in the plane with the given unit normal. */
    static double ring(double x, double y, double z, double cx, double cy, double cz,
                       double nx, double ny, double nz, double r, double thick) {
        double dx = x - cx;
        double dy = y - cy;
        double dz = z - cz;
        double h = dx * nx + dy * ny + dz * nz;
        double flat = Math.sqrt(Math.max(dx * dx + dy * dy + dz * dz - h * h, 0.0)) - r;
        return Math.sqrt(flat * flat + h * h) - thick;
    }

    // ---- Scenes ----

    /** Upright matte columns cut at different heights, one of them carrying a sphere. */
    static final class Forms extends Scene {
        Forms() {
            super("forms");
            pitch = Math.toRadians(35);
            light(-0.62, 0.75, 0.42);
            shadowHardness = 4.0;
        }

        @Override
        double map(double x, double y, double z) {
            double d = Math.min(z + 1.0, y + 1.35);
            d = Math.min(d, column(x, y, z, -0.34, -0.25, 0.44, 0.62, 0.012));
            d = Math.min(d, column(x, y, z, 0.30, 0.38, 0.34, -0.42, 0.012));
            d = Math.min(d, column(x, y, z, -0.42, 0.72, 0.28, -0.62, 0.012));
            d = Math.min(d, sphere(x, y, z, 0.31, -0.18, 0.38, 0.24));
            return d;
        }
    }

    /** Long sand waves with one soft and one steep side. */
    static final class Dunes extends Scene {
        Dunes() {
            super("dunes");
            pitch = Math.toRadians(38);
            light(-0.80, 0.55, -0.22);
            shadowHardness = 2.5;
            poolV = 0.1;
            stepScale = 0.55;
        }

        /** Periodic wave 0..1: rises over most of the period, then falls faster, with a rounded top. */
        static double crest(double t) {
            double angle = 2.0 * Math.PI * t;
            return 0.5 + 0.5 * Math.sin(angle + 0.55 * Math.sin(angle + 0.3));
        }

        @Override
        double map(double x, double y, double z) {
            double warp = 0.20 * Math.sin(x * 1.9 + z * 0.7) + 0.09 * Math.sin(z * 1.6 - x * 2.3 + 0.8);
            double p = z * 0.74 + x * 0.42 + warp + 0.10;
            double height = 0.30 + 0.08 * Math.sin(x * 1.7 + z * 0.9);
            return y - height * crest(p);
        }
    }

    /** A hanging sheet with wide curved folds. */
    static final class Folds extends Scene {
        Folds() {
            super("folds");
            light(-0.75, 0.45, 0.42);
            shadowHardness = 5.0;
            stepScale = 0.5;
        }

        @Override
        double map(double x, double y, double z) {
            double bend = 0.34 * Math.sin(y * 1.15 + 0.4) + 0.10 * Math.sin(y * 2.3 + x);
            double p = (x + 0.42 * y + bend) * 4.4;
            double wide = Math.sin(p + 0.7 * Math.sin(p * 0.5 + y * 0.7));
            double fine = Math.sin(p * 1.9 - y * 1.6 + 1.3);
            double strength = 0.10 + 0.045 * Math.sin(y * 1.4 + 1.0);
            return z - strength * wide - 0.020 * fine;
        }
    }

    /** One sphere and thin rings in front of a plain backdrop. */
    static final class Orbit extends Scene {
        Orbit() {
            super("orbit");
            light(-0.55, 0.70, 0.60);
            shadowHardness = 2.2;
            poolU = -0.35;
            poolV = 0.55;
            poolReach = 1.15;
        }

        @Override
        double map(double x, double y, double z) {
            double cx = 0.10, cy = 0.42;
            double d = z + 0.55;
            d = Math.min(d, sphere(x, y, z, cx, cy, 0.0, 0.25));
            d = Math.min(d, ring(x, y, z, cx, cy, 0.0, 0.342, 0.814, 0.470, 0.42, 0.0075));
            d = Math.min(d, ring(x, y, z, cx, cy, 0.0, 0.250, 0.612, 0.750, 0.70, 0.0065));
            d = Math.min(d, ring(x, y, z, cx, cy, 0.0, 0.150, 0.400, 0.904, 1.10, 0.0055));
            return d;
        }

        @Override
        double casters(double x, double y, double z) {
            return Math.min(z + 0.55, sphere(x, y, z, 0.10, 0.42, 0.0, 0.25));
        }

        @Override
        double tint(double x, double y, double z) {
            boolean backdrop = z < -0.54;
            boolean ball = sphere(x, y, z, 0.10, 0.42, 0.0, 0.25) < 0.003;
            return backdrop ? 0.80 : ball ? 1.0 : 1.5;
        }
    }

    // ---- Renderer ----

    static double march(Scene s, double ox, double oy, double oz, double dx, double dy, double dz) {
        double t = 0.0;
        for (int i = 0; i < 260 && t < s.far; i++) {
            double d = s.map(ox + dx * t, oy + dy * t, oz + dz * t);
            if (d < 0.0004) {
                return t;
            }
            t += d * s.stepScale;
        }
        return t;
    }

    static double shadow(Scene s, double ox, double oy, double oz) {
        double res = 1.0;
        double t = 0.012;
        for (int i = 0; i < 220 && t < 3.5; i++) {
            double h = s.casters(ox + s.lx * t, oy + s.ly * t, oz + s.lz * t);
            if (h < 0.0003) {
                return 0.0;
            }
            res = Math.min(res, s.shadowHardness * h / t);
            t += Math.min(Math.max(h * s.stepScale, 0.004), 0.04);
        }
        return res * res * (3.0 - 2.0 * res);
    }

    static double occlusion(Scene s, double x, double y, double z, double nx, double ny, double nz) {
        double sum = 0.0;
        double weight = 1.0;
        double total = 0.0;
        double h = 0.02;
        for (int i = 0; i < 6; i++) {
            double d = s.map(x + nx * h, y + ny * h, z + nz * h);
            sum += weight * Math.max(0.0, Math.min(1.0, d / h));
            total += weight;
            weight *= 0.85;
            h *= 1.75;
        }
        return sum / total;
    }

    /** Fills key and fill light for one image row. */
    static void row(Scene s, int py, int w, int h, int aa, float[] key, float[] fill) {
        double sin = Math.sin(s.pitch);
        double cos = Math.cos(s.pitch);
        double back = 4.0;
        for (int px = 0; px < w; px++) {
            double keySum = 0.0;
            double fillSum = 0.0;
            for (int j = 0; j < aa; j++) {
                for (int i = 0; i < aa; i++) {
                    double u = (px + (i + 0.5) / aa) / w - 0.5;
                    double v = (0.5 * h - (py + (j + 0.5) / aa)) / w;
                    double ox = u;
                    double oy = v * cos + back * sin;
                    double oz = -v * sin + back * cos;
                    double t = march(s, ox, oy, oz, 0.0, -sin, -cos);
                    double x = ox;
                    double y = oy - sin * t;
                    double z = oz - cos * t;
                    double e = 0.0012;
                    double nx = s.map(x + e, y, z) - s.map(x - e, y, z);
                    double ny = s.map(x, y + e, z) - s.map(x, y - e, z);
                    double nz = s.map(x, y, z + e) - s.map(x, y, z - e);
                    double n = Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-12;
                    nx /= n;
                    ny /= n;
                    nz /= n;
                    double facing = nx * s.lx + ny * s.ly + nz * s.lz;
                    double lit = 0.0;
                    if (facing > 0.0) {
                        lit = facing * shadow(s, x + nx * 0.003, y + ny * 0.003, z + nz * 0.003);
                    }
                    double sky = 0.62 + 0.23 * ny + 0.15 * nz - 0.12 * nx;
                    double du = u - s.poolU;
                    double dv = v - s.poolV;
                    double pool = Math.exp(-(du * du + dv * dv) / (s.poolReach * s.poolReach));
                    double tint = s.tint(x, y, z);
                    keySum += tint * pool * lit;
                    fillSum += tint * sky * occlusion(s, x, y, z, nx, ny, nz);
                }
            }
            key[py * w + px] = (float) (keySum / (aa * aa));
            fill[py * w + px] = (float) (fillSum / (aa * aa));
        }
    }

    static double smooth(double a, double b, double x) {
        double t = Math.max(0.0, Math.min(1.0, (x - a) / (b - a)));
        return t * t * (3.0 - 2.0 * t);
    }

    /** Ordered dither threshold between 0 and 1 from an 8 x 8 Bayer matrix. */
    static double threshold(int x, int y) {
        int value = 0;
        for (int bit = 0; bit < 3; bit++) {
            int bx = (x >> bit) & 1;
            int by = (y >> bit) & 1;
            value = (value << 2) | ((bx ^ by) << 1) | by;
        }
        return (value + 0.5) / 64.0;
    }

    /** Turns the light buffers into grey levels between low and high, then dithers them to whole levels. */
    static void compose(Scene s, boolean light, int w, int h, float[] key, float[] fill, File out) throws Exception {
        double k = light ? s.lightKey : s.darkKey;
        double f = light ? s.lightFill : s.darkFill;
        double gamma = light ? s.lightGamma : s.darkGamma;
        float[] value = new float[w * h];
        for (int i = 0; i < value.length; i++) {
            value[i] = (float) (k * key[i] + f * fill[i]);
        }
        float[] sorted = value.clone();
        Arrays.sort(sorted);
        double lo = sorted[(int) (sorted.length * 0.002)];
        double hi = sorted[(int) (sorted.length * 0.998)];
        double low = light ? 0x76 : 0x0E;
        BufferedImage image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            double high = 0x2E;
            if (light) {
                // White text sits in the middle third, so the ceiling is lower there.
                double fromCentre = Math.abs((y + 0.5) / h - 0.5);
                high = 0x9C + (0xBC - 0x9C) * smooth(0.17, 0.50, fromCentre);
            }
            for (int x = 0; x < w; x++) {
                double t = Math.max(0.0, Math.min(1.0, (value[y * w + x] - lo) / (hi - lo)));
                double level = low + (high - low) * Math.pow(t, gamma);
                int g = (int) Math.floor(level + threshold(x, y));
                image.setRGB(x, y, g << 16 | g << 8 | g);
            }
        }
        ImageIO.write(image, "png", out);
    }

    public static void main(String[] args) throws Exception {
        File dir = new File(args[0]);
        dir.mkdirs();
        int w = Integer.parseInt(args[1]);
        int h = Integer.parseInt(args[2]);
        int aa = Integer.parseInt(args[3]);
        Scene[] scenes = {new Forms(), new Dunes(), new Folds(), new Orbit()};
        for (Scene s : scenes) {
            if (args.length > 4 && !Arrays.asList(args).subList(4, args.length).contains(s.name)) {
                continue;
            }
            long start = System.currentTimeMillis();
            float[] key = new float[w * h];
            float[] fill = new float[w * h];
            AtomicInteger next = new AtomicInteger();
            Thread[] threads = new Thread[THREADS];
            for (int i = 0; i < THREADS; i++) {
                threads[i] = new Thread(() -> {
                    int y;
                    while ((y = next.getAndIncrement()) < h) {
                        row(s, y, w, h, aa, key, fill);
                    }
                });
                threads[i].setPriority(Thread.MIN_PRIORITY);
                threads[i].start();
            }
            for (Thread t : threads) {
                t.join();
            }
            compose(s, false, w, h, key, fill, new File(dir, s.name + "_dark.png"));
            compose(s, true, w, h, key, fill, new File(dir, s.name + "_light.png"));
            System.out.println(s.name + " " + (System.currentTimeMillis() - start) + " ms");
        }
    }
}
