package dev.nightfall.scare;

import dev.nightfall.game.SceneDef;
import dev.nightfall.game.Scenes;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.random.RandomGenerator;
import java.util.regex.Pattern;

/**
 * All known quick scares and scenes by id. The source of truth for lookup, tab completion and random
 * picks. The two kinds are named separately, so one id (such as {@code granny}) may mean both a
 * quick scare ({@code /sc granny}) and a scene ({@code /sc scene granny}).
 */
public final class ScareRegistry {

    /** Words the command uses for itself. */
    public static final String RELOAD = "reload";
    public static final String STOP = "stop";
    public static final String SCENE = "scene";
    public static final String CLEANUP = "cleanup";

    private static final Pattern ID = Pattern.compile("[a-z0-9_]+");

    private final Map<String, Scare> quick = new LinkedHashMap<>();
    private final Map<String, SceneDef> scenes = new LinkedHashMap<>();

    /** The scares and scenes shipped with the plugin. */
    public static ScareRegistry defaults() {
        ScareRegistry registry = new ScareRegistry();
        registry.register(new MascotScare());
        registry.register(new GrannyScare());
        registry.register(new FacelessScare());
        registry.register(new TeacherScare());
        registry.register(new PlushScare());
        registry.register(new CrawlerScare());
        Scenes.all().forEach(registry::register);
        return registry;
    }

    public void register(Scare scare) {
        if (quick.putIfAbsent(checked(scare.id()), scare) != null) {
            throw new IllegalArgumentException("Duplicate scare id: " + scare.id());
        }
    }

    public void register(SceneDef scene) {
        if (scenes.putIfAbsent(checked(scene.id()), scene) != null) {
            throw new IllegalArgumentException("Duplicate scene id: " + scene.id());
        }
    }

    private static String checked(String id) {
        if (!ID.matcher(id).matches() || List.of(RELOAD, STOP, SCENE, CLEANUP).contains(id)) {
            throw new IllegalArgumentException("Invalid scare id: " + id);
        }
        return id;
    }

    /** Case-insensitive lookup of a quick scare. */
    public Optional<Scare> find(String id) {
        return Optional.ofNullable(quick.get(id.toLowerCase(Locale.ROOT)));
    }

    /** Case-insensitive lookup of a scene. */
    public Optional<SceneDef> findScene(String id) {
        return Optional.ofNullable(scenes.get(id.toLowerCase(Locale.ROOT)));
    }

    /** Quick scare ids in registration order. */
    public List<String> ids() {
        return List.copyOf(quick.keySet());
    }

    /** Scene ids in registration order. */
    public List<String> sceneIds() {
        return List.copyOf(scenes.keySet());
    }

    /** Every quick scare. */
    public List<Scare> all() {
        return List.copyOf(quick.values());
    }

    /**
     * A random quick scare; scenes are only ever picked by {@link #randomScene}.
     *
     * @throws IllegalStateException if no quick scare is registered
     */
    public Scare random(RandomGenerator random) {
        return pick(quick, random);
    }

    /** @throws IllegalStateException if no scene is registered */
    public SceneDef randomScene(RandomGenerator random) {
        return pick(scenes, random);
    }

    private static <T> T pick(Map<String, T> from, RandomGenerator random) {
        if (from.isEmpty()) {
            throw new IllegalStateException("Nothing is registered");
        }
        return List.copyOf(from.values()).get(random.nextInt(from.size()));
    }
}
