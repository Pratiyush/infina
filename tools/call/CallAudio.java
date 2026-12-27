import android.content.AttributionSource;
import android.content.Context;
import android.content.ContextWrapper;
import android.media.*;
import android.os.Looper;
import java.io.*;

/**
 * Carries the sound of the current SIM call over standard input and output, for `caller.py` on the computer.
 * Runs with debugging access (adb shell), because Android gives call audio to nobody else. It dials nothing
 * and stores nothing. Sound is 16 kHz, one channel, 16 bit. Log lines go to standard error.
 * Usage: CallAudio probe | run | sent. With `sent`, standard output carries what this phone sends into the call, to check speaking.
 */
public class CallAudio {
    static final int RATE = 16000, FRAME = RATE / 50 * 2;

    static class Shell extends ContextWrapper {
        Shell(Context base) { super(base); }
        @Override public String getPackageName() { return "com.android.shell"; }
        @Override public String getOpPackageName() { return "com.android.shell"; }
        @Override public AttributionSource getAttributionSource() { return new AttributionSource.Builder(2000).setPackageName("com.android.shell").build(); }
        @Override public Context getApplicationContext() { return this; }
    }
    static void log(String s) { System.err.println(s); System.err.flush(); }
    static Object call(Object on, String name, int value) throws Exception { return on.getClass().getMethod(name, int.class).invoke(on, value); }

    static AudioRecord hear(Context c) throws Exception {
        AudioAttributes.Builder a = new AudioAttributes.Builder();
        call(a, "setInternalCapturePreset", MediaRecorder.AudioSource.VOICE_DOWNLINK);
        AudioRecord.Builder b = new AudioRecord.Builder().setContext(c)
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).setBufferSizeInBytes(FRAME * 20);
        b.getClass().getMethod("setAudioAttributes", AudioAttributes.class).invoke(b, a.build());
        call(b, "setCallRedirectionMode", 1); // CALL_REDIRECT_PSTN
        return b.build();
    }
    static AudioRecord sent(Context c) throws Exception {
        return new AudioRecord.Builder().setContext(c).setAudioSource(MediaRecorder.AudioSource.VOICE_UPLINK)
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_IN_MONO).build()).setBufferSizeInBytes(FRAME * 20).build();
    }
    static AudioTrack speak(Context c) throws Exception {
        AudioAttributes.Builder a = new AudioAttributes.Builder().setContentType(AudioAttributes.CONTENT_TYPE_SPEECH);
        call(a, "setSystemUsage", 17); // USAGE_CALL_ASSISTANT
        AudioTrack.Builder b = new AudioTrack.Builder().setAudioAttributes(a.build())
            .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build()).setBufferSizeInBytes(FRAME * 20);
        if (android.os.Build.VERSION.SDK_INT >= 34) b.setContext(c);
        call(b, "setCallRedirectionMode", 1);
        return b.build();
    }

    public static void main(String[] args) throws Exception {
        Looper.prepareMainLooper();
        Class<?> t = Class.forName("android.app.ActivityThread");
        Context c = new Shell((Context) t.getMethod("getSystemContext").invoke(t.getMethod("systemMain").invoke(null)));
        AudioManager m = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        boolean probe = args.length > 0 && args[0].equals("probe");
        log("mode " + m.getMode() + ", usable " + AudioManager.class.getMethod("isPstnCallAudioInterceptable").invoke(m));
        if (!probe) {
            // Started while the phone is still dialing. The mode can change in the first second, so wait until it holds.
            int mode = 0, held = 0;
            for (int i = 0; i < 60 && held < 8; i++) { Thread.sleep(100); int now = m.getMode(); held = now == mode && now >= 2 ? held + 1 : 0; mode = now; }
            // A Wi-Fi call goes through another sound path, where speaking has not been shown to work.
            if (mode == AudioManager.MODE_IN_COMMUNICATION) { log("FAIL WIFI-CALL"); System.exit(5); }
            if (mode != AudioManager.MODE_IN_CALL) { log("FAIL no call, mode " + mode); System.exit(3); }
        }
        AudioRecord in = null; AudioTrack out = null;
        boolean sent = args.length > 0 && args[0].equals("sent");
        try { in = sent ? sent(c) : hear(c); log("hear: state " + in.getState()); } catch (Throwable e) { log("hear FAIL " + root(e)); }
        try { out = speak(c); log("speak: state " + out.getState()); } catch (Throwable e) { log("speak FAIL " + root(e)); }
        if (probe) { if (in != null) in.release(); if (out != null) out.release(); System.exit(in != null && out != null ? 0 : 4); }
        if (in == null || out == null) System.exit(4);
        in.startRecording(); out.play();
        log("READY hear=" + device(in.getRoutedDevice()) + " speak=" + device(out.getRoutedDevice()));
        final AudioTrack o = out;
        Thread w = new Thread(() -> {
            try { DataInputStream s = new DataInputStream(new BufferedInputStream(System.in, 65536)); byte[] b = new byte[FRAME];
                while (true) { s.readFully(b); o.write(b, 0, b.length); } } catch (IOException end) { log("input closed"); System.exit(0); }
        }); w.setDaemon(true); w.start();
        OutputStream s = new FileOutputStream(FileDescriptor.out); byte[] b = new byte[FRAME]; long n = 0;
        while (m.getMode() == AudioManager.MODE_IN_CALL || n < 50) {
            int got = in.read(b, 0, b.length); if (got <= 0) { log("read " + got); break; }
            s.write(b, 0, got); s.flush(); n++;
            if (n == 50) log("routes hear=" + device(in.getRoutedDevice()) + " speak=" + device(out.getRoutedDevice()));
        }
        log("call ended"); System.exit(0);
    }
    static String device(AudioDeviceInfo d) { return d == null ? "none" : "" + d.getType(); } // 18 is telephony
    static String root(Throwable e) { while (e.getCause() != null) e = e.getCause(); return e.toString(); }
}
