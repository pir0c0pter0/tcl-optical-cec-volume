package tv.cecfix;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Roda o fix sozinho quando a TV termina de iniciar ou volta do standby. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        final PendingResult pr = goAsync();
        new Thread(new Runnable() {
            public void run() {
                try {
                    Adb.Log quiet = new Adb.Log() {
                        public void line(String s) { }
                    };
                    Fix.run(quiet);
                    // confere de novo: o vigia antigo pode morrer logo depois de a TV acordar
                    try { Thread.sleep(20000); } catch (InterruptedException ignored) { }
                    Fix.run(quiet);
                } finally {
                    pr.finish();
                }
            }
        }).start();
    }
}
