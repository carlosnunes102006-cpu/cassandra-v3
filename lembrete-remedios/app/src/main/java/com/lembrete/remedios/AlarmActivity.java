package com.lembrete.remedios;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.LinearLayout;

/** Full-screen "take your medicine" page, shown over the lock screen. */
public final class AlarmActivity extends Activity {
    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        render();
    }

    private void render() {
        LinearLayout page = Ui.page(this);
        Ui.text(this, page, "Hora do remédio", 30, Ui.GREEN);
        long now = System.currentTimeMillis();
        int shown = 0;
        if (AlarmService.isTestRinging()) {
            LinearLayout card = Ui.card(this, page);
            Ui.text(this, card, "Teste do alarme", 24, Ui.GRAY);
            Ui.primary(Ui.button(this, card, "Parar", v -> {
                AlarmService.silence(Alarms.TEST_ID);
                render();
            }), Ui.GREEN);
            shown++;
        }
        for (Medicine m : new Store(this).all()) {
            if (!m.isDue(now)) {
                continue;
            }
            shown++;
            LinearLayout card = Ui.card(this, page);
            Ui.text(this, card, m.name, 28, 0xFF111111);
            Ui.text(this, card, "Marcado para " + Ui.when(this, m.nextAt), 16, Ui.GRAY);
            Ui.primary(Ui.button(this, card, "TOMEI", v -> {
                Alarms.take(this, m.id);
                render();
            }), Ui.GREEN);
            Ui.button(this, card, "Adiar 10 minutos", v -> {
                Alarms.snooze(this, m.id);
                // A snoozed dose is still pending: stay only while something else is ringing.
                if (AlarmService.isRinging()) {
                    render();
                } else {
                    finish();
                }
            });
        }
        if (shown == 0) {
            finish();
        }
    }
}
