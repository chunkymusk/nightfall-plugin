package dev.nightfall.preview;

import dev.nightfall.anim.Keyframe;
import dev.nightfall.anim.ModelPart;
import dev.nightfall.anim.Pose;
import dev.nightfall.anim.PoseMath;
import dev.nightfall.anim.Stage;
import dev.nightfall.scare.Scare;
import dev.nightfall.scare.ScareRegistry;
import dev.nightfall.scare.Space;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import javax.imageio.ImageIO;
import org.bukkit.Material;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Development tool, run with {@code gradlew previews}: draws every quick scare as flat-coloured
 * boxes from the target's point of view. It approximates the shapes only; there are no textures,
 * darkness effect or interpolation.
 */
public final class PreviewRenderer {

    static final int WIDTH = 480;
    static final int HEIGHT = 300;
    /** Tangent of half of the default 70 degree vertical field of view. */
    private static final float HALF_FOV = (float) Math.tan(Math.toRadians(35));

    /**
     * @param light   how brightly the faces turned to the light are drawn, 0 to 1
     * @param centre  middle of the box
     * @param radius  of a sphere around it, to skip rays that cannot hit
     */
    record Shape(Vector3f translation, Quaternionf inverse, Vector3f scale, Quaternionf rotation,
                 Color colour, float light, Vector3f centre, float radius) {
    }

    private PreviewRenderer() {
    }

    public static void main(String[] args) throws IOException {
        Path out = Path.of(args[0]);
        Files.createDirectories(out);
        for (Scare scare : ScareRegistry.defaults().all()) {
            writeQuickScare(scare, out);
        }
    }

    private static void writeQuickScare(Scare scare, Path out) throws IOException {
        List<Keyframe> frames = scare.keyframes(scare.defaultDurationTicks(), Space.OPEN);
        List<String> labels = new ArrayList<>();
        List<Pose> poses = new ArrayList<>();
        labels.add("spawn");
        poses.add(scare.spawnPose(Space.OPEN));
        Keyframe lastBuild = null;
        List<Keyframe> after = new ArrayList<>();
        for (Keyframe frame : frames) {
            if (frame.tick() < scare.hitTick()) {
                if (frame.pose().scale() > 0.1f) {
                    lastBuild = frame;
                }
            } else {
                after.add(frame);
            }
        }
        if (lastBuild != null) {
            labels.add("tick " + lastBuild.tick());
            poses.add(lastBuild.pose());
        }
        for (int i : new int[] {0, 1, 3, 5}) {
            if (i < after.size()) {
                labels.add("tick " + after.get(i).tick());
                poses.add(after.get(i).pose());
            }
        }

        int rows = (poses.size() + 2) / 3;
        BufferedImage sheet = new BufferedImage(3 * WIDTH, rows * HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = sheet.createGraphics();
        for (int i = 0; i < poses.size(); i++) {
            int x = i % 3 * WIDTH;
            int y = i / 3 * HEIGHT;
            graphics.drawImage(render(scare, poses.get(i)), x, y, null);
            graphics.setColor(Color.YELLOW);
            graphics.drawString(scare.id() + "  " + labels.get(i), x + 8, y + 16);
            graphics.drawRect(x, y, WIDTH - 1, HEIGHT - 1);
        }
        graphics.dispose();
        ImageIO.write(sheet, "png", out.resolve(scare.id() + ".png").toFile());
    }

    private static BufferedImage render(Scare scare, Pose pose) {
        List<Shape> shapes = new ArrayList<>();
        for (ModelPart part : scare.model().parts()) {
            add(shapes, PoseMath.transform(scare.model(), part, pose, 1f), part.material(),
                    part.glows() ? 1f : 0.99f, new Vector3f());
        }
        Vector3f eye = new Vector3f(0f, (float) -Stage.SCREEN_UP, (float) Stage.REST_DISTANCE);
        // An open floor and sky behind the figure.
        add(shapes, new PoseMath.PartTransform(new Vector3f(-12f, eye.y - 1.72f, -10f),
                new Quaternionf(), new Vector3f(24f, 0.1f, 22f)), Material.GRAY_WOOL, 0.9f,
                new Vector3f());
        return trace(shapes, eye, 0f, 0f);
    }

    /** Adds one box, shaped roughly like the block's model. */
    static void add(List<Shape> shapes, PoseMath.PartTransform t, Material material, float light,
                    Vector3f offset) {
        Vector3f translation = new Vector3f(t.translation()).add(offset);
        Vector3f scale = new Vector3f(t.scale());
        // Width and height of blocks whose model fills only part of their cube.
        float[] model = switch (material) {
            case END_ROD -> new float[] {0.125f, 1f};
            case IRON_CHAIN -> new float[] {0.19f, 1f};
            case LANTERN, SOUL_LANTERN -> new float[] {0.38f, 0.56f};
            case COBWEB -> new float[] {0.05f, 1f};
            case RED_MUSHROOM, BROWN_MUSHROOM -> new float[] {0.35f, 0.4f};
            case DEAD_BUSH, FERN, SHORT_GRASS -> new float[] {0.12f, 0.8f};
            case FLOWER_POT -> new float[] {0.38f, 0.38f};
            case CANDLE -> new float[] {0.12f, 0.45f};
            default -> null;
        };
        if (model != null) {
            float inset = (1f - model[0]) / 2f;
            translation.add(t.rotation().transform(
                    new Vector3f(scale.x * inset, 0f, scale.z * inset)));
            scale.mul(model[0], model[1], model[0]);
        }
        Vector3f half = t.rotation().transform(new Vector3f(scale).mul(0.5f));
        float shade = material == Material.GLASS || material.name().endsWith("STAINED_GLASS")
                ? Math.min(1f, light + 0.1f) : light;
        shapes.add(new Shape(translation, new Quaternionf(t.rotation()).invert(), scale,
                t.rotation(), colour(material), shade, new Vector3f(translation).add(half),
                scale.length() / 2f));
    }

    /**
     * @param yaw   degrees the view is turned to the right
     * @param pitch degrees the view is turned down
     */
    static BufferedImage trace(List<Shape> shapes, Vector3f eye, float yaw, float pitch) {
        Quaternionf view = new Quaternionf()
                .rotateY((float) Math.toRadians(-yaw))
                .rotateX((float) Math.toRadians(-pitch));
        int[] pixels = new int[WIDTH * HEIGHT];
        Vector3f sun = new Vector3f(0.35f, 0.65f, 0.68f).normalize();
        IntStream.range(0, HEIGHT).parallel().forEach(py -> {
            for (int px = 0; px < WIDTH; px++) {
                float sx = (2f * (px + 0.5f) / WIDTH - 1f) * HALF_FOV * WIDTH / HEIGHT;
                float sy = (1f - 2f * (py + 0.5f) / HEIGHT) * HALF_FOV;
                Vector3f ray = view.transform(new Vector3f(sx, sy, -1f));
                float length = ray.lengthSquared();
                float nearest = Float.MAX_VALUE;
                int pixel = 0x56626c;
                for (Shape shape : shapes) {
                    float cx = shape.centre().x - eye.x;
                    float cy = shape.centre().y - eye.y;
                    float cz = shape.centre().z - eye.z;
                    float along = cx * ray.x + cy * ray.y + cz * ray.z;
                    float miss = cx * cx + cy * cy + cz * cz - along * along / length;
                    if (miss > shape.radius() * shape.radius()) {
                        continue;
                    }
                    Vector3f origin = shape.inverse().transform(
                            new Vector3f(eye).sub(shape.translation())).div(shape.scale());
                    Vector3f direction = shape.inverse().transform(new Vector3f(ray))
                            .div(shape.scale());
                    float enter = 0f;
                    float leave = Float.MAX_VALUE;
                    int axis = 0;
                    for (int a = 0; a < 3; a++) {
                        float t1 = (0f - origin.get(a)) / direction.get(a);
                        float t2 = (1f - origin.get(a)) / direction.get(a);
                        if (Math.min(t1, t2) > enter) {
                            enter = Math.min(t1, t2);
                            axis = a;
                        }
                        leave = Math.min(leave, Math.max(t1, t2));
                    }
                    if (enter < leave && enter > 0.05f && enter < nearest) {
                        nearest = enter;
                        Vector3f normal = new Vector3f();
                        normal.setComponent(axis, direction.get(axis) > 0 ? -1f : 1f);
                        shape.rotation().transform(normal);
                        float light = shape.light() >= 1f ? 1f : shape.light()
                                * (0.72f + 0.28f * Math.max(0f, normal.dot(sun)));
                        Color c = shape.colour();
                        pixel = new Color((int) (c.getRed() * light), (int) (c.getGreen() * light),
                                (int) (c.getBlue() * light)).getRGB();
                    }
                }
                pixels[py * WIDTH + px] = pixel;
            }
        });
        BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, WIDTH, HEIGHT, pixels, 0, WIDTH);
        return image;
    }

    /** Rough average colour of the block's texture. */
    private static Color colour(Material material) {
        return new Color(switch (material) {
            case BROWN_WOOL -> 0x724728;
            case BROWN_TERRACOTTA -> 0x4d3323;
            case WHITE_TERRACOTTA -> 0xd1b2a1;
            case BLACK_CONCRETE -> 0x080a0f;
            case BLACK_WOOL -> 0x15151a;
            case RED_CONCRETE -> 0x8e2121;
            case RED_WOOL -> 0xa02722;
            case OCHRE_FROGLIGHT -> 0xfbf0b8;
            case END_ROD -> 0xf4eee0;
            case QUARTZ_BLOCK -> 0xece6df;
            case NETHER_WART_BLOCK -> 0x730303;
            case IRON_BLOCK -> 0xdcdcdc;
            case CALCITE -> 0xdfe0dc;
            case LIGHT_GRAY_WOOL -> 0x8e8e86;
            case LIGHT_BLUE_TERRACOTTA -> 0x716c89;
            case WHITE_WOOL -> 0xeaecec;
            case SMOOTH_SANDSTONE -> 0xdfd6aa;
            case OAK_PLANKS -> 0xa2834f;
            case SEA_LANTERN -> 0xdcefe8;
            case WHITE_CONCRETE -> 0xcfd5d6;
            case RED_NETHER_BRICKS -> 0x450709;
            case PINK_TERRACOTTA -> 0xa14e4e;
            case GREEN_WOOL -> 0x546d1b;
            case GREEN_CONCRETE -> 0x495b24;
            case GRAY_WOOL -> 0x3e4447;
            case RED_TERRACOTTA -> 0x8f3d2e;
            case BAMBOO_PLANKS -> 0xc1ad50;
            case BLUE_WOOL -> 0x35399d;
            case BLUE_CONCRETE_POWDER -> 0x4649a6;
            case BLUE_TERRACOTTA -> 0x4a3b5b;
            case MAGENTA_TERRACOTTA -> 0x95576c;
            case BONE_BLOCK -> 0xd1cdb3;
            case LIGHT_GRAY_CONCRETE -> 0x7d7d73;
            case REDSTONE_BLOCK -> 0xff2010;
            case GREEN_TERRACOTTA -> 0x4c532a;
            case SPRUCE_PLANKS -> 0x735531;
            case DARK_OAK_PLANKS -> 0x432b14;
            case STRIPPED_DARK_OAK_LOG -> 0x483924;
            case STRIPPED_OAK_LOG -> 0xb19056;
            case STRIPPED_SPRUCE_LOG -> 0x735a34;
            case IRON_CHAIN -> 0x5a6270;
            case SMOOTH_QUARTZ -> 0xece6df;
            case BROWN_CONCRETE -> 0x603c20;
            case LIGHT_GRAY_STAINED_GLASS -> 0x9d9d97;
            case PEARLESCENT_FROGLIGHT -> 0xf5ebf0;
            case GOLD_BLOCK -> 0xf6d03d;
            case COPPER_BLOCK -> 0xc06b4f;
            case EXPOSED_COPPER -> 0xa17d67;
            case WEATHERED_COPPER -> 0x6c996e;
            case OXIDIZED_COPPER -> 0x52a384;
            case POLISHED_ANDESITE -> 0x848786;
            case CAULDRON -> 0x4a4a4b;
            case GLASS -> 0xc0d8dc;
            case FLOWER_POT -> 0x7c4536;
            case BROWN_STAINED_GLASS -> 0x664c33;
            case GREEN_STAINED_GLASS -> 0x667f33;
            case BOOKSHELF -> 0x75603b;
            case ORANGE_WOOL -> 0xf17614;
            case SHROOMLIGHT -> 0xf19347;
            case PURPLE_WOOL -> 0x7a2aad;
            case CYAN_WOOL -> 0x158a91;
            case YELLOW_TERRACOTTA -> 0xba8523;
            case YELLOW_CONCRETE -> 0xf1af15;
            case BARREL -> 0x876439;
            case COBWEB -> 0xe4e9ea;
            case GRAY_CONCRETE -> 0x36393d;
            case LIGHT_GRAY_TERRACOTTA -> 0x876a61;
            case GRAY_TERRACOTTA -> 0x392a23;
            case STONE -> 0x7e7e7e;
            case CYAN_TERRACOTTA -> 0x575b5b;
            case LIME_TERRACOTTA -> 0x677534;
            case VERDANT_FROGLIGHT -> 0xd3ebc4;
            case PURPLE_CONCRETE -> 0x64209c;
            case LIME_CONCRETE -> 0x5ea818;
            case ORANGE_CONCRETE -> 0xe06101;
            case CYAN_CONCRETE -> 0x157788;
            case MAGENTA_CONCRETE -> 0xa9309f;
            case LIGHT_BLUE_CONCRETE -> 0x2389c6;
            case BLUE_CONCRETE -> 0x2c2e8f;
            case PINK_WOOL -> 0xee8dac;
            case POLISHED_DEEPSLATE -> 0x484849;
            case PODZOL -> 0x5a3f1c;
            case COARSE_DIRT -> 0x77553b;
            case MOSS_BLOCK -> 0x596d2d;
            case ROOTED_DIRT -> 0x90674c;
            case DIRT_PATH -> 0x947a41;
            case DARK_OAK_LOG -> 0x3c2e1a;
            case SPRUCE_LOG -> 0x3a2511;
            case SPRUCE_LEAVES -> 0x2f4a2f;
            case DARK_OAK_LEAVES -> 0x37551f;
            case COBBLESTONE -> 0x7f7f7f;
            case MOSSY_COBBLESTONE -> 0x6e765e;
            case ANDESITE -> 0x888888;
            case MAGENTA_STAINED_GLASS -> 0xb24cd8;
            case LANTERN -> 0xf0b060;
            case DEAD_BUSH -> 0x6b4e29;
            case FERN -> 0x4f7a34;
            case RED_MUSHROOM -> 0xd83b31;
            case BROWN_MUSHROOM -> 0x987359;
            case LIGHT_BLUE_STAINED_GLASS -> 0x6699d8;
            case GRAY_STAINED_GLASS -> 0x4c4c4c;
            case SMOOTH_STONE -> 0x9e9e9e;
            // Anything missing here shows up in a colour that cannot be overlooked.
            default -> 0x00ff00;
        });
    }
}
