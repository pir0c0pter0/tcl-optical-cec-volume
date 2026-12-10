package tv.cecfix;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.widget.TextView;

public class MainActivity extends Activity {
    private TextView text;
    private final Handler ui = new Handler();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        text = new TextView(this);
        text.setTextSize(28);
        text.setGravity(Gravity.CENTER);
        text.setPadding(80, 80, 80, 80);
        text.setBackgroundColor(0xFF000000);
        text.setTextColor(0xFF9A9A9A);
        text.setText("Religando o controle de volume por HDMI...");
        setContentView(text);
        new Thread(new Runnable() {
            public void run() {
                final String r = Fix.run(new Adb.Log() {
                    public void line(String s) { show(s); }
                });
                final boolean ok = !r.startsWith("Falhou") && !r.startsWith("Resposta");
                show(ok ? r : r + "\nPode fechar (tecla Voltar).");
                // deu certo: fecha sozinho depois de alguns segundos
                if (ok) ui.postDelayed(new Runnable() {
                    public void run() { finish(); }
                }, 4000);
            }
        }).start();
    }

    private void show(final String s) {
        ui.post(new Runnable() {
            public void run() { text.setText(s); }
        });
    }
}
