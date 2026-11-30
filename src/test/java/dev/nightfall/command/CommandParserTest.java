package dev.nightfall.command;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.nightfall.command.CommandRequest.Cleanup;
import dev.nightfall.command.CommandRequest.Invalid;
import dev.nightfall.command.CommandRequest.Reload;
import dev.nightfall.command.CommandRequest.Start;
import dev.nightfall.command.CommandRequest.StartScene;
import dev.nightfall.command.CommandRequest.Stop;
import dev.nightfall.scare.ScareRegistry;
import java.util.Locale;
import java.util.Optional;
import java.util.OptionalInt;
import org.junit.jupiter.api.Test;

class CommandParserTest {

    private static final String[] SCENES = {"granny", "factory", "forest", "hospital"};

    private final ScareRegistry registry = ScareRegistry.defaults();

    private CommandRequest sc(String... args) {
        return CommandParser.parseSc(args, registry);
    }

    private static Start start(String scare, String player) {
        return new Start(Optional.ofNullable(scare), Optional.ofNullable(player));
    }

    private static StartScene scene(String scene, String player) {
        return new StartScene(Optional.ofNullable(scene), Optional.ofNullable(player));
    }

    @Test
    void noArgumentsMeansRandomQuickScareOnTheSender() {
        assertEquals(start(null, null), sc());
        assertEquals(Optional.of("Morgan"),
                CommandParser.targetName(Optional.empty(), Optional.of("Morgan")));
        assertEquals(Optional.of("Steve"),
                CommandParser.targetName(Optional.of("Steve"), Optional.of("Morgan")));
    }

    @Test
    void atSelfIsExactlyAnOmittedPlayer() {
        for (String self : new String[] {"@s", "@S"}) {
            assertEquals(sc(), sc(self));
            assertEquals(sc("mascot"), sc("mascot", self));
            assertEquals(sc("scene"), sc("scene", self));
            assertEquals(sc("scene", "granny"), sc("scene", "granny", self));
            assertEquals(sc("stop"), sc("stop", self));
            assertEquals(sc("cleanup"), sc("cleanup", self));
            assertEquals(CommandParser.parseFnaf(new String[0]),
                    CommandParser.parseFnaf(new String[] {self}));
        }
        assertEquals(new Stop(Optional.empty()), sc("stop", "@s"));
    }

    @Test
    void aSenderWhoIsNotAPlayerGetsAClearError() {
        assertEquals(Optional.empty(),
                CommandParser.targetName(Optional.empty(), Optional.empty()));
        assertTrue(CommandParser.noSenderMessage().contains("no sender player"));
        assertTrue(CommandParser.noSenderMessage().contains("@s"));
        // A named player needs no sender.
        assertEquals(Optional.of("Steve"),
                CommandParser.targetName(Optional.of("Steve"), Optional.empty()));
    }

    @Test
    void aScareNameUsesTheSender() {
        assertEquals(start("mascot", null), sc("mascot"));
        assertEquals(start("crawler", null), sc("CRAWLER"));
    }

    @Test
    void scareThenPlayer() {
        assertEquals(start("mascot", "Steve"), sc("mascot", "Steve"));
        assertEquals(start("plush", "Bree"), sc("Plush", "Bree"));
        // The second argument is always a player, even if it looks like something else.
        assertEquals(start("faceless", "granny"), sc("faceless", "granny"));
        assertEquals(start("faceless", "reload"), sc("faceless", "reload"));
        assertEquals(start("faceless", "stop"), sc("faceless", "stop"));
    }

    @Test
    void scGrannyIsTheShortLungeAndSceneGrannyIsTheHouse() {
        assertEquals(start("granny", null), sc("granny"));
        assertEquals(start("granny", "Steve"), sc("Granny", "Steve"));
        assertEquals(scene("granny", null), sc("scene", "granny"));
        assertEquals(scene("granny", "Steve"), sc("SCENE", "Granny", "Steve"));
    }

    @Test
    void sceneWithANameAndOptionalPlayer() {
        for (String id : SCENES) {
            assertEquals(scene(id, null), sc("scene", id));
            assertEquals(scene(id, null), sc("scene", id.toUpperCase(Locale.ROOT)));
            assertEquals(scene(id, "Steve"), sc("scene", id, "Steve"));
        }
        // The third argument is always a player.
        assertEquals(scene("forest", "stop"), sc("scene", "forest", "stop"));
    }

    @Test
    void sceneWithoutANameIsARandomScene() {
        assertEquals(scene(null, null), sc("scene"));
        assertEquals(scene(null, "Steve"), sc("scene", "Steve"));
    }

    @Test
    void badSceneRequestsAreRejected() {
        Invalid unknown = assertInstanceOf(Invalid.class, sc("scene", "castle", "Steve"));
        assertTrue(unknown.message().contains("Unknown scene 'castle'"), unknown.message());
        assertTrue(unknown.message().contains("hospital"), unknown.message());
        Invalid quick = assertInstanceOf(Invalid.class, sc("scene", "mascot"));
        assertTrue(quick.message().contains("quick scare"), quick.message());
        assertInstanceOf(Invalid.class, sc("scene", "granny", "Steve", "now"));
    }

    @Test
    void aSceneNameAloneIsPointedAtTheSceneCommand() {
        for (String id : new String[] {"factory", "forest", "hospital"}) {
            for (CommandRequest request : new CommandRequest[] {sc(id), sc(id, "Steve")}) {
                Invalid invalid = assertInstanceOf(Invalid.class, request);
                assertTrue(invalid.message().contains("/sc scene " + id), invalid.message());
            }
        }
    }

    @Test
    void stopTakesAnOptionalPlayer() {
        assertEquals(new Stop(Optional.empty()), sc("stop"));
        assertEquals(new Stop(Optional.of("Steve")), sc("Stop", "Steve"));
        assertEquals(new Stop(Optional.of("granny")), sc("stop", "granny"));
        assertInstanceOf(Invalid.class, sc("stop", "Steve", "now"));
    }

    @Test
    void cleanupTakesARadiusOrAll() {
        assertEquals(new Cleanup(false, OptionalInt.empty()), sc("cleanup"));
        assertEquals(new Cleanup(false, OptionalInt.of(30)), sc("CleanUp", "30"));
        assertEquals(new Cleanup(true, OptionalInt.empty()), sc("cleanup", "ALL"));
        for (String bad : new String[] {"0", "-5", "1001", "ten", "99999999999"}) {
            assertInstanceOf(Invalid.class, sc("cleanup", bad), bad);
        }
        assertInstanceOf(Invalid.class, sc("cleanup", "5", "now"));
    }

    @Test
    void aSingleUnknownWordIsAPlayerWithARandomScare() {
        assertEquals(start(null, "Steve"), sc("Steve"));
        // Close to a scare name but not one.
        assertEquals(start(null, "mascot_"), sc("mascot_"));
    }

    @Test
    void anUnknownScareBeforeAPlayerIsRejected() {
        Invalid invalid = assertInstanceOf(Invalid.class, sc("Steve", "mascot"));
        assertTrue(invalid.message().contains("Unknown scare 'Steve'"), invalid.message());
        assertTrue(invalid.message().contains("crawler"), invalid.message());
    }

    @Test
    void reloadIsItsOwnRequest() {
        assertEquals(new Reload(), sc("reload"));
        assertEquals(new Reload(), sc("ReLoad"));
        assertInstanceOf(Invalid.class, sc("reload", "Steve"));
    }

    @Test
    void tooManyArgumentsAreRejected() {
        assertInstanceOf(Invalid.class, sc("mascot", "Steve", "now"));
        assertInstanceOf(Invalid.class, CommandParser.parseFnaf(new String[] {"Steve", "now"}));
    }

    @Test
    void fnafAlwaysMeansTheBear() {
        assertEquals(start("mascot", null), CommandParser.parseFnaf(new String[0]));
        assertEquals(start("mascot", "Steve"), CommandParser.parseFnaf(new String[] {"Steve"}));
        // Even a scare name or "reload" is only a player name here.
        assertEquals(start("mascot", "granny"), CommandParser.parseFnaf(new String[] {"granny"}));
        assertEquals(start("mascot", "reload"), CommandParser.parseFnaf(new String[] {"reload"}));
        assertTrue(registry.find(CommandParser.BEAR).isPresent());
    }
}
