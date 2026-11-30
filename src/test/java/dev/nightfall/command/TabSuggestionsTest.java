package dev.nightfall.command;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.nightfall.scare.ScareRegistry;
import java.util.List;
import org.junit.jupiter.api.Test;

class TabSuggestionsTest {

    private static final List<String> ALL_PLAYERS =
            List.of("@s", "Alex", "Bree", "Gran_Fan", "steve");

    private final ScareRegistry registry = ScareRegistry.defaults();
    private final List<String> players = List.of("steve", "Bree", "Alex", "Gran_Fan");

    private List<String> sc(String... args) {
        return TabSuggestions.sc(args, registry, players);
    }

    @Test
    void theFirstArgumentOffersScaresSubcommandsAndSelf() {
        assertEquals(List.of("mascot", "granny", "faceless", "teacher", "plush", "crawler",
                "scene", "stop", "cleanup", "reload", "@s"), sc(""));
        assertEquals(List.of("@s"), sc("@"));
    }

    @Test
    void prefixFiltersScaresSubcommandsAndPlayersIgnoringCase() {
        assertEquals(List.of("granny", "Gran_Fan"), sc("GR"));
        assertEquals(List.of("scene", "stop", "steve"), sc("s"));
        assertEquals(List.of("faceless"), sc("fa"));
        assertEquals(List.of("scene"), sc("sc"));
        assertEquals(List.of("Bree"), sc("b"));
        assertEquals(List.of("teacher"), sc("te"));
        assertEquals(List.of("reload"), sc("rel"));
        assertEquals(List.of("cleanup"), sc("cl"));
        assertEquals(List.of(), sc("zz"));
        // Scene names are not first arguments.
        assertEquals(List.of(), sc("hos"));
    }

    @Test
    void afterSceneComeTheFourScenesThenPlayers() {
        assertEquals(List.of("granny", "factory", "forest", "hospital",
                "@s", "Alex", "Bree", "Gran_Fan", "steve"), sc("scene", ""));
        assertEquals(List.of("granny", "Gran_Fan"), sc("Scene", "gran"));
        assertEquals(List.of("factory", "forest"), sc("scene", "f"));
        assertEquals(ALL_PLAYERS, sc("scene", "granny", ""));
        assertEquals(List.of("Bree"), sc("scene", "Hospital", "br"));
        assertEquals(List.of(), sc("scene", "Alex", ""));
        assertEquals(List.of(), sc("scene", "granny", "Alex", ""));
    }

    @Test
    void afterStopComePlayers() {
        assertEquals(ALL_PLAYERS, sc("stop", ""));
        assertEquals(List.of("steve"), sc("STOP", "st"));
        assertEquals(List.of(), sc("stop", "Alex", ""));
    }

    @Test
    void afterCleanupComeAllAndRadii() {
        assertEquals(List.of("all", "16", "64", "256"), sc("cleanup", ""));
        assertEquals(List.of("all"), sc("Cleanup", "a"));
        assertEquals(List.of(), sc("cleanup", "all", ""));
    }

    @Test
    void secondArgumentCompletesPlayersAfterAScare() {
        assertEquals(ALL_PLAYERS, sc("mascot", ""));
        assertEquals(List.of("steve"), sc("Teacher", "St"));
        assertEquals(List.of(), sc("Alex", ""));
        assertEquals(List.of(), sc("reload", ""));
        assertEquals(List.of(), sc("mascot", "Alex", ""));
    }

    @Test
    void fnafOnlyCompletesPlayers() {
        assertEquals(ALL_PLAYERS, TabSuggestions.fnaf(new String[] {""}, players));
        assertEquals(List.of("Bree"), TabSuggestions.fnaf(new String[] {"br"}, players));
        assertEquals(List.of(), TabSuggestions.fnaf(new String[] {"Alex", ""}, players));
    }
}
