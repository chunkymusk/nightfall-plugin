package dev.nightfall.runtime;

import dev.nightfall.anim.Joint;
import dev.nightfall.anim.JointPose;
import dev.nightfall.anim.Model;
import dev.nightfall.anim.Pose;
import dev.nightfall.figure.ShadeModels;
import dev.nightfall.game.Director;
import dev.nightfall.game.Frame;
import dev.nightfall.game.Observer;
import dev.nightfall.game.SceneDef;
import dev.nightfall.geom.Vec3;
import dev.nightfall.logic.RunScope;
import dev.nightfall.logic.Sessions;
import dev.nightfall.map.BlockMap;
import dev.nightfall.map.Face;
import dev.nightfall.map.Pos;
import dev.nightfall.pack.FigureKind;
import dev.nightfall.pack.FinaleFrames;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.WeatherType;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * One player inside one scene: turns the director's frames into sounds, lamps, the creature and the
 * face. It writes no text of any kind to the player.
 */
final class SceneRun implements Sessions.Session {

    private static final long MIDNIGHT = 18_000L;
    private static final Display.Brightness SHADE = new Display.Brightness(3, 0);
    private static final Display.Brightness EYES = new Display.Brightness(9, 0);
    private static final Display.Brightness SPRITE = new Display.Brightness(6, 0);
    private static final Display.Brightness DECAL = new Display.Brightness(4, 0);
    /** How often a moving creature is sent on; the client glides between. */
    private static final int MOVE_EVERY = 2;

    private final Player player;
    private final SceneDef scene;
    private final BlockMap map;
    private final MapsWorld.Site site;
    private final Director director;
    private final Spawns spawns;
    private final RunScope<Entity> scope;
    private final AudioOut audio;
    private final boolean pack;
    private final boolean mayBeSlowed;
    private final FaceActor face;
    private final CameraPull camera;
    private final Map<String, ItemDisplay> props = new HashMap<>();
    private String used;
    private String overlay;

    private int tick;
    private boolean swung;
    private int figureShown = -1;
    private ModelFigure shade;
    private ItemDisplay sprite;
    private int armShown = -1;
    private boolean armOut;
    private int armAge;
    private ModelFigure arm;

    SceneRun(Player player, SceneDef scene, BlockMap map, MapsWorld.Site site, int durationTicks,
             Spawns spawns, AudioOut audio, Model faceModel, boolean pack, boolean mayBeSlowed) {
        this.player = player;
        this.scene = scene;
        this.map = map;
        this.site = site;
        this.director = new Director(scene, map, durationTicks, System.nanoTime());
        this.spawns = spawns;
        this.scope = spawns.newScope();
        this.audio = audio;
        this.pack = pack;
        this.mayBeSlowed = mayBeSlowed;
        this.face = new FaceActor(spawns, scope, player, scene.figure(), faceModel, pack,
                true);
        this.camera = new CameraPull(player);
    }

    @Override
    public boolean shieldsTarget() {
        return true;
    }

    Player player() {
        return player;
    }

    RunScope<Entity> scope() {
        return scope;
    }

    MapsWorld.Site site() {
        return site;
    }

    void swung() {
        swung = true;
    }

    /** A block was right-clicked; remembered if it is one of the map's switches. */
    void used(Block block) {
        site.cellOf(block).flatMap(map::switchAt).ifPresent(name -> used = name);
    }

    /**
     * Sets the night, lays out the props and hangs the sprites. Call once the player has arrived.
     * The map is dim, not black: its own lamps and fill light are what the player sees by.
     */
    void begin() {
        // Again after the teleport: some servers set the game mode when a world is entered.
        player.setGameMode(GameMode.ADVENTURE);
        player.setInvulnerable(true);
        player.setPlayerTime(MIDNIGHT, false);
        player.setPlayerWeather(WeatherType.DOWNFALL);
        player.removePotionEffect(PotionEffectType.DARKNESS);
        map.props().forEach(this::lay);
        if (pack) {
            map.decals().forEach(this::hang);
        }
    }

    /** @return false once the scene is over */
    boolean tick() {
        tick++;
        Location at = player.getLocation();
        Vec3 local = site.local(at);
        if (local.x() < 0 || local.z() < 0 || local.y() < 0 || local.x() > map.sizeX()
                || local.z() > map.sizeZ() || local.y() > map.sizeY()) {
            // Should be impossible: the map is sealed. Put them back at the door.
            site.bringIn(player);
            return true;
        }
        Frame frame = director.tick(new Observer(local.x(), local.y(), local.z(),
                player.getEyeHeight(), at.getYaw(), at.getPitch(), swung, player.isSneaking(),
                used));
        swung = false;
        used = null;
        if (frame.finished()) {
            return false;
        }
        frame.cues().forEach(this::cue);
        figure(frame.figure());
        arm(frame.arm());
        face(frame.face());
        camera.tick();
        effect(PotionEffectType.BLINDNESS, frame.blindness());
        effect(PotionEffectType.SLOWNESS, frame.slowness() && mayBeSlowed);
        audio.tick();
        return true;
    }

    /** Takes away what the scene did to the player's senses. Entities go with the scope. */
    void clearSenses() {
        audio.stop();
        camera.cancel();
        if (overlay != null) {
            player.getInventory().setHelmet(null);
            overlay = null;
        }
        player.resetPlayerTime();
        player.resetPlayerWeather();
        player.removePotionEffect(PotionEffectType.DARKNESS);
        player.removePotionEffect(PotionEffectType.BLINDNESS);
        player.removePotionEffect(PotionEffectType.SLOWNESS);
    }

    private void effect(PotionEffectType type, boolean wanted) {
        boolean on = player.hasPotionEffect(type);
        if (wanted && !on) {
            player.addPotionEffect(new PotionEffect(type, PotionEffect.INFINITE_DURATION, 0, false,
                    false, false));
        } else if (!wanted && on) {
            player.removePotionEffect(type);
        }
    }

    private void cue(Frame.Cue cue) {
        switch (cue) {
            case Frame.Cue.Sound sound -> audio.play(sound.sound(),
                    sound.at() == null ? null : site.position(sound.at()), sound.volume(),
                    sound.pitch());
            case Frame.Cue.Lamp lamp -> site.lamp(lamp.lamp(), lamp.lit());
            case Frame.Cue.Piece piece -> site.piece(piece.piece());
            case Frame.Cue.Take take -> {
                ItemDisplay prop = props.remove(take.prop());
                if (prop != null) {
                    scope.release(prop);
                }
            }
            case Frame.Cue.Look look -> camera.toward(site.position(look.at()));
            case Frame.Cue.Hush ignored -> audio.hush();
            case Frame.Cue.Shake ignored ->
                    player.sendHurtAnimation(ThreadLocalRandom.current().nextFloat() * 360f);
        }
    }

    private void figure(Frame.Figure frame) {
        if (frame == null || frame.appearance() != figureShown) {
            if (shade != null) {
                shade.release(scope);
                shade = null;
            }
            if (sprite != null) {
                scope.release(sprite);
                sprite = null;
            }
            figureShown = -1;
            if (frame != null) {
                appear(frame);
            }
            return;
        }
        if (tick % MOVE_EVERY != 0) {
            return;
        }
        if (sprite != null) {
            sprite.teleport(spritePlace(frame));
        } else if (shade != null) {
            shade.moveTo(site.location(frame.feet(), frame.yaw(), 0f));
            if (frame.chasing() && tick % 4 == 0) {
                shade.animate(stride(tick % 8 == 0 ? 1f : -1f), 1f, 4);
            } else if (!frame.chasing() && tick % 24 == 0) {
                shade.animate(Pose.REST.with(Joint.HEAD,
                        JointPose.roll(tick % 48 == 0 ? 16f : -12f)), 1f, 5);
            }
        }
    }

    private void appear(Frame.Figure frame) {
        figureShown = frame.appearance();
        if (pack) {
            float height = height(scene.figure());
            sprite = spawns.spawn(scope, player, spritePlace(frame), ItemDisplay.class,
                    Sprites.sprite(scene.figure().figureModel(), Display.Billboard.CENTER,
                            new Vector3f(height, height, height * 0.4f), new Quaternionf(), SPRITE,
                            ModelFigure.GLIDE_TICKS));
            return;
        }
        shade = new ModelFigure(ShadeModels.of(scene.figure()));
        shade.spawn(spawns, scope, player, site.location(frame.feet(), frame.yaw(), 0f), Pose.REST,
                1f, SHADE, EYES, ModelFigure.GLIDE_TICKS);
    }

    /** Sprite height in blocks; the crawler is low. */
    private static float height(FigureKind kind) {
        return kind == FigureKind.CRAWLER ? 2.0f : kind == FigureKind.GRANNY ? 2.2f : 2.8f;
    }

    private Location spritePlace(Frame.Figure frame) {
        Location at = site.location(frame.feet(), frame.yaw(), 0f);
        return at.add(0.0, height(scene.figure()) / 2.0, 0.0);
    }

    private static Pose stride(float side) {
        return Pose.REST.with(Joint.LEFT_ARM, JointPose.pitch(-45f * side))
                .with(Joint.RIGHT_ARM, JointPose.pitch(45f * side))
                .with(Joint.LEFT_LEG, JointPose.pitch(30f * side))
                .with(Joint.RIGHT_LEG, JointPose.pitch(-30f * side))
                .with(Joint.HEAD, JointPose.roll(-14f * side));
    }

    /** The arm slides out of the corner and later back, by interpolation. */
    private void arm(Frame.Arm frame) {
        if (frame == null || frame.appearance() != armShown) {
            if (arm != null) {
                arm.release(scope);
                arm = null;
            }
            armShown = -1;
            if (frame != null) {
                armShown = frame.appearance();
                armOut = false;
                armAge = 0;
                BlockMap.Spot corner = map.arms().get(frame.arm());
                arm = new ModelFigure(ShadeModels.arm());
                arm.spawn(spawns, scope, player,
                        site.location(corner.position(), corner.yaw(), 0f), Pose.scaled(0.05f), 1f,
                        SPRITE, EYES, ModelFigure.GLIDE_TICKS);
            }
            return;
        }
        // A new display cannot interpolate until the client has seen it once.
        if (++armAge >= 2 && arm != null && frame.extended() != armOut) {
            armOut = frame.extended();
            arm.animate(armOut ? Pose.REST : Pose.scaled(0.05f), 1f, armOut ? 14 : 8);
        }
    }

    /**
     * Flashes are a sprite (or block head) held at the eyes. The finale, with the pack, is drawn
     * over the whole screen instead: a camera overlay that changes every tick.
     */
    private void face(Frame.Face frame) {
        if (frame != null && frame.payoff() && pack) {
            face.hide();
            fullScreen(FinaleFrames.overlay(scene.figure(), frame.since()).asString());
            return;
        }
        if (frame == null) {
            face.hide();
        } else {
            face.show(frame.appearance(), frame.distance(), frame.right(), frame.up(),
                    frame.payoff());
        }
    }

    /** Puts a head item on the player whose camera overlay covers the screen. */
    private void fullScreen(String id) {
        if (id.equals(overlay)) {
            return;
        }
        overlay = id;
        ItemStack item = new ItemStack(Material.PAPER);
        item.setData(DataComponentTypes.EQUIPPABLE, Equippable.equippable(EquipmentSlot.HEAD)
                .cameraOverlay(net.kyori.adventure.key.Key.key(id)).build());
        player.getInventory().setHelmet(item);
    }

    /** A prop such as the key, floating and turning slowly where it lies. Vanilla, so no pack. */
    private void lay(String name, Vec3 at) {
        ItemDisplay prop = spawns.spawn(scope, player, site.location(at, 0f, 0f),
                ItemDisplay.class, display -> {
                    display.setItemStack(new ItemStack(Material.TRIAL_KEY));
                    display.setBillboard(Display.Billboard.VERTICAL);
                    display.setBrightness(new Display.Brightness(12, 12));
                    display.setGlowing(true);
                    display.setTransformation(new org.bukkit.util.Transformation(new Vector3f(),
                            new Quaternionf(), new Vector3f(0.45f, 0.45f, 0.45f),
                            new Quaternionf()));
                });
        if (prop != null) {
            props.put(name, prop);
        }
    }

    /** One of the pack's sprites, flat against its wall or floor. */
    private void hang(BlockMap.Decal decal) {
        Quaternionf turn = new Quaternionf();
        Face way = decal.face();
        if (way == Face.UP) {
            turn.rotateX((float) Math.toRadians(-90));
        } else {
            turn.rotateY((float) Math.atan2(way.x, way.z));
        }
        spawns.spawn(scope, player, site.location(decal.centre(), 0f, 0f), ItemDisplay.class,
                Sprites.sprite(decal.overlay().model(), Display.Billboard.FIXED,
                        new Vector3f(decal.width(), decal.height(), 0.05f), turn, DECAL, 0));
    }
}
