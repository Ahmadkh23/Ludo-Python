package com.eduludo.View;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import java.awt.GraphicsEnvironment;
import java.util.EnumMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.prefs.Preferences;

/**
 * The sound effects of the game and the mute switch. The effects are calculated from simple tones, so no audio
 * files (and no licences) are needed. Mute also silences the voices of the pieces and is remembered.
 */
public final class Sounds {

    /** Every effect as notes: start (ms), length (ms), first and last frequency (Hz), volume (0-1), share of noise (0-1). */
    enum Effect {
        DICE(new double[][] {{0, 45, 300, 200, 0.5, 0.8}, {80, 45, 340, 220, 0.5, 0.8}, {150, 45, 280, 190, 0.5, 0.8},
                {230, 45, 320, 200, 0.4, 0.8}, {330, 70, 220, 140, 0.6, 0.6}}),
        ENTER(new double[][] {{0, 90, 392, 392, 0.4, 0}, {80, 160, 587, 587, 0.4, 0}}),
        CAPTURE(new double[][] {{0, 120, 220, 70, 0.9, 0.5}, {110, 260, 420, 110, 0.5, 0}}),
        SURPRISE(new double[][] {{0, 80, 523, 523, 0.35, 0}, {70, 80, 659, 659, 0.35, 0}, {140, 80, 784, 784, 0.35, 0},
                {210, 200, 1047, 1047, 0.35, 0}}),
        QUESTION(new double[][] {{0, 120, 440, 440, 0.35, 0}, {120, 200, 660, 660, 0.35, 0}}),
        CORRECT(new double[][] {{0, 110, 659, 659, 0.45, 0}, {100, 110, 784, 784, 0.45, 0}, {200, 280, 1047, 1047, 0.45, 0}}),
        WRONG(new double[][] {{0, 180, 247, 233, 0.5, 0}, {180, 340, 185, 165, 0.5, 0}}),
        TICK(new double[][] {{0, 35, 1200, 1100, 0.3, 0.1}}),
        HOME(new double[][] {{0, 100, 523, 523, 0.4, 0}, {90, 100, 784, 784, 0.4, 0}, {180, 220, 1047, 1047, 0.4, 0}}),
        WIN(new double[][] {{0, 150, 523, 523, 0.45, 0}, {150, 150, 523, 523, 0.45, 0}, {300, 150, 523, 523, 0.45, 0},
                {450, 340, 698, 698, 0.45, 0}, {450, 340, 880, 880, 0.3, 0}, {800, 160, 784, 784, 0.45, 0},
                {960, 700, 1047, 1047, 0.45, 0}, {960, 700, 659, 659, 0.3, 0}, {960, 700, 784, 784, 0.3, 0}});

        private final double[][] notes;

        Effect(double[][] notes) {
            this.notes = notes;
        }
    }

    static final AudioFormat FORMAT = new AudioFormat(22_050, 16, 1, true, false);
    private static final Preferences PREFERENCES = Preferences.userNodeForPackage(Sounds.class);
    private static final Map<Effect, byte[]> CACHE = new EnumMap<>(Effect.class); // used by the audio thread only
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "eduludo-effects");
        thread.setDaemon(true);
        return thread;
    });
    private static volatile boolean muted = PREFERENCES.getBoolean("muted", false);

    private Sounds() {
    }

    public static boolean isMuted() {
        return muted;
    }

    /** Turns every sound of the game off or on, and remembers it for the next start. */
    public static void setMuted(boolean off) {
        muted = off;
        PREFERENCES.putBoolean("muted", off);
    }

    /** Mutes this run only and leaves the player's own choice alone (for the checks of the build). */
    static void muteThisRun() {
        muted = true;
    }

    /** Starts an effect and returns at once; without an audio device nothing happens. */
    static void play(Effect effect) {
        if (muted || GraphicsEnvironment.isHeadless()) {
            return;
        }
        PLAYER.execute(() -> {
            Clip clip = null;
            try {
                byte[] pcm = CACHE.computeIfAbsent(effect, Sounds::render);
                clip = (Clip) AudioSystem.getLine(new DataLine.Info(Clip.class, FORMAT));
                Clip opened = clip;
                clip.addLineListener(event -> {
                    if (event.getType() == LineEvent.Type.STOP) {
                        PLAYER.execute(opened::close);
                    }
                });
                clip.open(FORMAT, pcm, 0, pcm.length);
                clip.start();
            } catch (LineUnavailableException | IllegalArgumentException | IllegalStateException
                     | SecurityException unavailable) {
                if (clip != null) {
                    clip.close();
                }
            }
        });
    }

    /** Calculates the 16-bit samples of an effect; each note fades in and out so nothing clicks. */
    static byte[] render(Effect effect) {
        double rate = FORMAT.getSampleRate();
        double lengthMs = 0;
        for (double[] n : effect.notes) {
            lengthMs = Math.max(lengthMs, n[0] + n[1]);
        }
        double[] mix = new double[(int) (rate * (lengthMs + 30) / 1000)];
        Random noise = new Random(7);
        for (double[] n : effect.notes) {
            int first = (int) (rate * n[0] / 1000);
            int count = (int) (rate * n[1] / 1000);
            double phase = 0;
            for (int i = 0; i < count; i++) {
                double t = i / (double) count;
                phase += 2 * Math.PI * (n[2] + (n[3] - n[2]) * t) / rate;
                double tone = Math.sin(phase) + 0.25 * Math.sin(2 * phase);
                double fade = Math.min(1, i / (rate * 0.004)) * Math.pow(1 - t, 1.5);
                mix[first + i] += (tone * (1 - n[5]) + (noise.nextDouble() * 2 - 1) * n[5]) * fade * n[4];
            }
        }
        byte[] pcm = new byte[mix.length * 2];
        for (int i = 0; i < mix.length; i++) {
            int sample = (int) (Math.max(-1, Math.min(1, mix[i] * 0.7)) * Short.MAX_VALUE);
            pcm[2 * i] = (byte) sample;
            pcm[2 * i + 1] = (byte) (sample >> 8);
        }
        return pcm;
    }
}
