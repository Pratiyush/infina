import android.content.Context;
import android.media.AudioManager;
import android.os.Looper;

/** Asks whether this phone can hand call audio to debugging access. Reads one flag. Places no call and records nothing. */
public class CallCheck {
    public static void main(String[] a) throws Exception {
        Looper.prepareMainLooper();
        Class<?> t = Class.forName("android.app.ActivityThread");
        Object thread = t.getMethod("systemMain").invoke(null);
        Context c = (Context) t.getMethod("getSystemContext").invoke(thread);
        AudioManager m = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        for (String p : new String[]{"CALL_AUDIO_INTERCEPTION", "CAPTURE_AUDIO_OUTPUT", "CALL_PHONE", "MODIFY_PHONE_STATE"})
            System.out.println(p + ": " + (c.checkPermission("android.permission." + p, android.os.Process.myPid(), android.os.Process.myUid()) == 0 ? "yes" : "no"));
        System.out.println("call audio can be used: " + AudioManager.class.getMethod("isPstnCallAudioInterceptable").invoke(m));
        System.exit(0);
    }
}
