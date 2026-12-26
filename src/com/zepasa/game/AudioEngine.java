package com.zepasa.game;

import android.content.res.AssetManager;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Random;

/**
 * Low-latency real-time PCM Audio Engine (22050 Hz mono AudioTrack mixer)
 * Plays all 19 procedural WAV SFX with 3D distance attenuation, plus
 * real-time proximity voice (echo + wall muffling) and radio static!
 */
public final class AudioEngine {
    private static final String TAG = "ZepasaAudio";
    public static final int SAMPLE_RATE = 22050;

    public static final int SFX_STEP_CONCRETE = 0;
    public static final int SFX_STEP_GRASS = 1;
    public static final int SFX_STEP_SLUDGE = 2;
    public static final int SFX_CREAK = 3;
    public static final int SFX_COLLAPSE = 4;
    public static final int SFX_VACUUM_PSSH = 5;
    public static final int SFX_GEIGER = 6;
    public static final int SFX_DRIP = 7;
    public static final int SFX_SPARK = 8;
    public static final int SFX_WATCH_ALARM = 9;
    public static final int SFX_SNAKE_HISS = 10;
    public static final int SFX_POLICE_ALERT = 11;
    public static final int SFX_CREATURE_ROAR = 12;
    public static final int SFX_GAS_HISS = 13;
    public static final int SFX_COMPUTER_BOOT = 14;
    public static final int SFX_PICKUP = 15;
    public static final int SFX_FOSSIL_CRACK = 16;
    public static final int SFX_RADIO_CLICK = 17;
    public static final int SFX_CO2_BREATH = 18;
    public static final int SFX_HEARTBEAT = 19;
    public static final int SFX_AMBIENT_DRONE = 20;
    public static final int SFX_THUNDER = 21;
    public static final int SFX_JUMPSCARE = 22;
    public static final int SFX_METAL_BANG = 23;
    public static final int SFX_FLASH_FLICKER = 24;
    public static final int SFX_CREATURE_STEP = 25;
    public static final int SFX_WHISPER_STATIC = 26;
    public static final int SFX_COUNT = 27;

    private static final String[] SFX_FILES = {
            "step_concrete", "step_grass", "step_sludge", "creak", "collapse",
            "vacuum_pssh", "geiger_click", "drip", "spark", "watch_alarm",
            "snake_hiss", "police_alert", "creature_roar", "gas_hiss",
            "computer_boot", "pickup", "fossil_crack", "radio_click", "co2_breath",
            "heartbeat", "ambient_drone", "thunder", "jumpscare_sting",
            "metal_bang", "flashlight_flicker", "creature_step", "whisper_static"
    };

    private static final class VoiceChannel {
        short[] data;
        float pos;
        float rate;
        float gain;
        boolean active;
    }

    // Ring buffer for incoming remote voice (proximity + radio) mixed live with warehouse echo & muffling
    private static final int VOICE_RING_SIZE = 16384;
    private final float[] voiceRing = new float[VOICE_RING_SIZE];
    private volatile int voiceWriteIdx = 0;
    private volatile int voiceReadIdx = 0;

    // Warehouse reverb/echo delay line (~220ms)
    private static final int ECHO_LEN = 4850;
    private final float[] echoBuf = new float[ECHO_LEN];
    private int echoIdx = 0;
    private float muffleState = 0f;

    private final short[][] sfxSamples = new short[SFX_COUNT][];
    private final VoiceChannel[] channels = new VoiceChannel[16];
    private final Object lock = new Object();
    private final Random rng = new Random();

    private volatile boolean running = false;
    private Thread mixThread;
    private AudioTrack track;

    // Dynamic ambient state updated by GameWorld
    public volatile float radioStaticIntensity = 0f; // 0..1 when holding PTT or receiving radio
    public volatile boolean radioActive = false;

    public AudioEngine() {
        for (int i = 0; i < channels.length; i++) {
            channels[i] = new VoiceChannel();
        }
    }

    public void loadAll(AssetManager assets) {
        for (int i = 0; i < SFX_COUNT; i++) {
            sfxSamples[i] = loadWav(assets, "sfx/" + SFX_FILES[i] + ".wav");
        }
    }

    private short[] loadWav(AssetManager assets, String path) {
        try (InputStream is = assets.open(path)) {
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] tmp = new byte[4096];
            int r;
            while ((r = is.read(tmp)) != -1) bos.write(tmp, 0, r);
            byte[] raw = bos.toByteArray();
            if (raw.length <= 44) return new short[0];
            // Standard 44-byte RIFF PCM header
            int count = (raw.length - 44) / 2;
            short[] out = new short[count];
            for (int i = 0; i < count; i++) {
                int lo = raw[44 + i * 2] & 0xFF;
                int hi = raw[44 + i * 2 + 1];
                out[i] = (short) ((hi << 8) | lo);
            }
            return out;
        } catch (IOException e) {
            Log.e(TAG, "Failed loading WAV " + path, e);
            return new short[0];
        }
    }

    public void start() {
        if (running) return;
        running = true;
        int minBuf = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        int bufSize = Math.max(minBuf, 2048);
        try {
            track = new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build())
                    .setAudioFormat(new AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build())
                    .setBufferSizeInBytes(bufSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build();
            track.play();
        } catch (Exception e) {
            Log.e(TAG, "AudioTrack init failed", e);
            running = false;
            return;
        }

        mixThread = new Thread(this::mixLoop, "ZepasaAudioMix");
        mixThread.start();
    }

    public void stop() {
        running = false;
        if (mixThread != null) {
            try { mixThread.join(400); } catch (InterruptedException ignored) {}
            mixThread = null;
        }
        if (track != null) {
            try {
                track.stop();
                track.release();
            } catch (Exception ignored) {}
            track = null;
        }
    }

    public void play(int sfxId, float volume, float pitch) {
        if (sfxId < 0 || sfxId >= SFX_COUNT) return;
        short[] data = sfxSamples[sfxId];
        if (data == null || data.length == 0 || volume <= 0.01f) return;
        synchronized (lock) {
            VoiceChannel target = null;
            for (VoiceChannel c : channels) {
                if (!c.active) {
                    target = c;
                    break;
                }
            }
            if (target == null) target = channels[0];
            target.data = data;
            target.pos = 0f;
            target.rate = Math3D.clamp(pitch, 0.5f, 2.0f);
            target.gain = Math3D.clamp(volume, 0f, 1.25f);
            target.active = true;
        }
    }

    public void play3D(int sfxId, float sx, float sy, float sz,
                       float lx, float ly, float lz, float maxDist, float baseVol) {
        float d = Math3D.dist(sx, sy, sz, lx, ly, lz);
        if (d > maxDist) return;
        float att = 1.0f - (d / maxDist);
        att = att * att;
        play(sfxId, baseVol * att, 0.94f + rng.nextFloat() * 0.12f);
    }

    /**
     * Push decoded remote voice samples (8kHz upsampled to 22050Hz) with proximity attenuation,
     * warehouse echo, wall muffling low-pass filter, and radio static!
     */
    public void pushRemoteVoice(short[] pcm8k, float gain, boolean muffled, boolean isRadio, float staticAmt) {
        if (pcm8k == null || gain <= 0.005f) return;
        // Upsample factor 22050 / 8000 ~= 2.756
        float ratio = SAMPLE_RATE / 8000.0f;
        int outSamples = (int) (pcm8k.length * ratio);
        float lpAlpha = muffled ? 0.16f : (isRadio ? 0.42f : 0.85f);

        for (int i = 0; i < outSamples; i++) {
            int srcIdx = Math.min(pcm8k.length - 1, (int) (i / ratio));
            float s = (pcm8k[srcIdx] / 32768.0f) * gain;
            // Wall muffling / radio bandpass low-pass
            muffleState = muffleState + lpAlpha * (s - muffleState);
            float out = muffleState;

            if (isRadio) {
                // Radio distortion + static proportional to radiation/creature proximity
                out = (float) Math.tanh(out * 2.4) * 0.8f;
                out += (rng.nextFloat() * 2f - 1f) * (0.08f + staticAmt * 0.32f);
            } else {
                // Warehouse acoustic echo tap
                float delayed = echoBuf[echoIdx];
                echoBuf[echoIdx] = out + delayed * 0.34f;
                echoIdx = (echoIdx + 1) % ECHO_LEN;
                out = out + delayed * 0.28f;
            }

            int nextW = (voiceWriteIdx + 1) % VOICE_RING_SIZE;
            if (nextW != voiceReadIdx) {
                voiceRing[voiceWriteIdx] = out;
                voiceWriteIdx = nextW;
            }
        }
    }

    private void mixLoop() {
        short[] outBuf = new short[512];
        while (running) {
            for (int i = 0; i < outBuf.length; i++) {
                float mix = 0f;
                synchronized (lock) {
                    for (VoiceChannel c : channels) {
                        if (!c.active) continue;
                        int idx = (int) c.pos;
                        if (idx >= c.data.length) {
                            c.active = false;
                            continue;
                        }
                        mix += (c.data[idx] / 32768.0f) * c.gain;
                        c.pos += c.rate;
                    }
                }
                // Mix incoming proximity/radio voice
                if (voiceReadIdx != voiceWriteIdx) {
                    mix += voiceRing[voiceReadIdx];
                    voiceReadIdx = (voiceReadIdx + 1) % VOICE_RING_SIZE;
                }
                // Mix subtle walkie-talkie static when holding PTT
                if (radioActive) {
                    float st = 0.04f + radioStaticIntensity * 0.24f;
                    mix += (rng.nextFloat() * 2f - 1f) * st;
                }
                // Soft clip
                if (mix > 1.0f) mix = 1.0f;
                else if (mix < -1.0f) mix = -1.0f;
                outBuf[i] = (short) (mix * 32767.0f);
            }
            if (track != null && running) {
                track.write(outBuf, 0, outBuf.length);
            }
        }
    }
}
