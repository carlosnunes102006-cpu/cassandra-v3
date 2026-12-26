package com.lembrete.remedios;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public final class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Alarms.ACTION_FIRE.equals(intent.getAction())) {
            // Reboot, app update or clock change: AlarmManager entries must be rebuilt.
            Alarms.syncAll(context);
            return;
        }
        int id = intent.getIntExtra(Alarms.EXTRA_ID, -1);
        if (id != Alarms.TEST_ID) {
            Store store = new Store(context);
            Medicine m = store.get(id);
            long now = System.currentTimeMillis();
            if (m == null || m.paused) {
                return;
            }
            if (!m.isDue(now)) {
                Alarms.sync(context, m);
                return;
            }
            // Arm the repeat before ringing, so it survives the app being killed.
            m.markRinging(now);
            store.save(m);
            Alarms.sync(context, m);
        }
        try {
            context.startForegroundService(new Intent(context, AlarmService.class)
                    .putExtra(Alarms.EXTRA_ID, id));
        } catch (RuntimeException e) {
            Log.e("Remedios", "Could not start the alarm service", e);
            AlarmService.postFallback(context);
        }
    }
}
