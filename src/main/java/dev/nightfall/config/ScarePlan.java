package dev.nightfall.config;

import dev.nightfall.scare.Scare;
import dev.nightfall.scare.SoundCue;
import java.util.List;

/**
 * One quick scare with the config overrides applied: what will actually be run.
 *
 * @param customSounds      whether the config replaced the scare's sound list
 * @param slownessAmplifier -1 for no slowness
 * @param darkness          whether the darkness effect may be used
 */
public record ScarePlan(Scare scare, int durationTicks, List<SoundCue> sounds,
                        boolean customSounds, int slownessAmplifier, boolean darkness) {
}
