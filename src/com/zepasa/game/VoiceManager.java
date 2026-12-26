package com.zepasa.game;

import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.util.Log;

/**
 * Captures live Android microphone audio (RECORD_AUDIO) when permitted:
 * 1. Computes real-time acoustic loudness [0..1] feeding Police & Radiation Creature AI.
 * 2. Encodes 8kHz voice frames into compact 8-bit u-law packets for proximity chat & Walkie-Talkie PTT.
 * 3. Supports graceful fallback when user denies mic permission or toggles mic off.
 */
public final class VoiceManager {
    private static final String TAG = "ZepasaVoice";
    public static final int VOICE_SR = 8000;
    public static final int FRAME_SAMPLES = 200; // 25ms frame = 200 bytes u-law

    public interface VoicePacketListener {
        void onVoiceFrame(byte[] ulawFrame, float loudness, boolean isRadio);
    }

    private volatile boolean running = false;
    private volatile boolean micPermitted = false;
    private volatile boolean micEnabled = true;
    private volatile boolean radioPttHeld = false;
    private volatile float currentLoudness = 0f;

    private AudioRecord recorder;
    private Thread captureThread;
    private VoicePacketListener listener;

    public void setListener(VoicePacketListener listener) {
        this.listener = listener;
    }

    public void setMicPermitted(boolean permitted) {
        this.micPermitted = permitted;
    }

    public void setMicEnabled(boolean enabled) {
        this.micEnabled = enabled;
        if (!enabled) currentLoudness = 0f;
    }

    public void setRadioPttHeld(boolean held) {
        this.radioPttHeld = held;
    }

    public float getCurrentLoudness() {
        return (micPermitted && micEnabled) ? currentLoudness : 0f;
    }

    public boolean isMicActive() {
        return micPermitted && micEnabled && running;
    }

    public void start() {
        if (running || !micPermitted || !micEnabled) return;
        int minBuf = AudioRecord.getMinBufferSize(
                VOICE_SR,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT);
        if (minBuf <= 0) return;

        try {
            recorder = new AudioRecord(
                    MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                    VOICE_SR,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    Math.max(minBuf, FRAME_SAMPLES * 4));
            if (recorder.getState() != AudioRecord.STATE_INITIALIZED) {
                recorder.release();
                recorder = null;
                return;
            }
            recorder.startRecording();
            running = true;
            captureThread = new Thread(this::captureLoop, "ZepasaMicCapture");
            captureThread.start();
        } catch (SecurityException | IllegalArgumentException e) {
            Log.w(TAG, "Mic capture unavailable (playing without mic): " + e.getMessage());
            running = false;
            currentLoudness = 0f;
        }
    }

    public void stop() {
        running = false;
        currentLoudness = 0f;
        if (captureThread != null) {
            try { captureThread.join(300); } catch (InterruptedException ignored) {}
            captureThread = null;
        }
        if (recorder != null) {
            try {
                recorder.stop();
                recorder.release();
            } catch (Exception ignored) {}
            recorder = null;
        }
    }

    private void captureLoop() {
        short[] pcm = new short[FRAME_SAMPLES];
        byte[] ulaw = new byte[FRAME_SAMPLES];
        while (running) {
            if (!micEnabled || recorder == null) {
                currentLoudness = 0f;
                try { Thread.sleep(40); } catch (InterruptedException ignored) {}
                continue;
            }
            int read = recorder.read(pcm, 0, FRAME_SAMPLES);
            if (read <= 0) continue;

            double sumSq = 0.0;
            for (int i = 0; i < read; i++) {
                double n = pcm[i] / 32768.0;
                sumSq += n * n;
            }
            float rms = (float) Math.sqrt(sumSq / read);
            // Smooth noise gate so faint background hiss doesn't trigger enemies constantly
            float norm = Math3D.clamp((rms - 0.018f) * 4.8f, 0f, 1f);
            currentLoudness = Math3D.lerp(currentLoudness, norm, 0.45f);

            if ((norm > 0.04f || radioPttHeld) && listener != null) {
                for (int i = 0; i < read; i++) {
                    ulaw[i] = linearToUlaw(pcm[i]);
                }
                listener.onVoiceFrame(ulaw, currentLoudness, radioPttHeld);
            }
        }
    }

    // Standard ITU-T G.711 u-law compression (2:1 bandwidth reduction, crisp voice clarity)
    public static byte linearToUlaw(short sample) {
        int sign = (sample < 0) ? 0x80 : 0;
        int mag = (sample < 0) ? -sample : sample;
        if (mag > 32635) mag = 32635;
        mag += 132;
        int exp = 7;
        for (int expMask = 0x4000; (mag & expMask) == 0 && exp > 0; exp--, expMask >>= 1) {}
        int mant = (mag >> (exp + 3)) & 0x0F;
        return (byte) ~(sign | (exp << 4) | mant);
    }

    public static short ulawToLinear(byte u) {
        int inv = ~u & 0xFF;
        int sign = inv & 0x80;
        int exp = (inv >> 4) & 0x07;
        int mant = inv & 0x0F;
        int t = ((mant << 3) + 132) << exp;
        t -= 132;
        return (short) (sign != 0 ? -t : t);
    }

    public static short[] decodeUlaw(byte[] ulaw, int len) {
        short[] out = new short[len];
        for (int i = 0; i < len; i++) {
            out[i] = ulawToLinear(ulaw[i]);
        }
        return out;
    }
}
