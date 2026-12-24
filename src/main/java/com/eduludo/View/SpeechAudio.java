package com.eduludo.View;

import com.eduludo.Model.PlayerColor;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.Clip;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.LineEvent;
import javax.sound.sampled.LineUnavailableException;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Plays bundled piece dialogue without opening audio lines on the Swing event thread. */
final class SpeechAudio {
    private static final String FOLDER = "/com/eduludo/assets/speech/";
    private static final ExecutorService PLAYER = Executors.newSingleThreadExecutor(task -> {
        Thread thread = new Thread(task, "eduludo-speech");
        thread.setDaemon(true);
        return thread;
    });

    // Only the audio worker opens and closes the current clip.
    private Clip playing;
    private volatile int generation;

    /** Says a line with the voice of the given team; null = the big python. */
    CompletableFuture<Void> play(String text, PlayerColor team) {
        int currentGeneration = generation;
        CompletableFuture<Void> finished = new CompletableFuture<>();
        if (Sounds.isMuted()) {
            finished.complete(null); // the text bubble still appears
            return finished;
        }
        PLAYER.execute(() -> {
            if (currentGeneration == generation) {
                playClip(text, team, currentGeneration, finished);
            } else {
                finished.complete(null);
            }
        });
        return finished;
    }

    void stop() {
        generation++;
        PLAYER.execute(this::closeCurrent);
    }

    private void closeCurrent() {
        if (playing != null) {
            Clip clip = playing;
            playing = null;
            clip.close();
        }
    }

    private void playClip(String text, PlayerColor team, int currentGeneration, CompletableFuture<Void> finished) {
        closeCurrent();
        URL resource = recording(text, team);
        if (resource == null) {
            finished.complete(null);
            return;
        }
        Clip clip = null;
        try (AudioInputStream audio = open(resource)) {
            clip = (Clip) AudioSystem.getLine(new DataLine.Info(Clip.class, audio.getFormat()));
            clip.open(audio);
            if (currentGeneration != generation) {
                clip.close();
                finished.complete(null);
                return;
            }
            Clip opened = clip;
            clip.addLineListener(event -> {
                if (event.getType() == LineEvent.Type.STOP) {
                    PLAYER.execute(() -> {
                        if (playing == opened) {
                            closeCurrent();
                        }
                        finished.complete(null);
                    });
                }
            });
            playing = clip;
            clip.start();
        } catch (IOException | UnsupportedAudioFileException | LineUnavailableException
                 | IllegalArgumentException | IllegalStateException | SecurityException unavailable) {
            // The text bubble can still appear if the system cannot play the clip.
            if (clip != null) {
                playing = null;
                clip.close();
            }
            finished.complete(null);
        }
    }

    /** The clips are stored as mu-law to keep the game small; sound cards want PCM. */
    static AudioInputStream open(URL resource) throws IOException, UnsupportedAudioFileException {
        AudioInputStream stored = AudioSystem.getAudioInputStream(resource);
        AudioFormat f = stored.getFormat();
        return AudioSystem.getAudioInputStream(new AudioFormat(AudioFormat.Encoding.PCM_SIGNED, f.getSampleRate(), 16,
                f.getChannels(), 2 * f.getChannels(), f.getSampleRate(), false), stored);
    }

    /** The team's own recording of a line, or the one all teams share (real recordings); null if there is none. */
    static URL recording(String text, PlayerColor team) {
        URL own = SpeechAudio.class.getResource(FOLDER
                + (team == null ? "python" : team.name().toLowerCase(Locale.ROOT)) + "/" + fileName(text));
        return own != null ? own : SpeechAudio.class.getResource(FOLDER + fileName(text));
    }

    /** Resource names use the first ten bytes of the SHA-256 digest of the exact bubble text. */
    static String fileName(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest, 0, 10) + ".wav";
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by Java", impossible);
        }
    }
}
