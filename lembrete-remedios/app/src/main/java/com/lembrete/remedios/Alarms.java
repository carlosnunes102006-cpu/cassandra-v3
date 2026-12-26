package com.lembrete.remedios;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** AlarmManager scheduling and the three user actions on a medicine. */
final class Alarms {
    static final String ACTION_FIRE = "com.lembrete.remedios.FIRE";
    static final String EXTRA_ID = "id";
    static final int TEST_ID = 0;

    static boolean canScheduleExact(Context context) {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S
                || context.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    private static PendingIntent fireIntent(Context context, int id) {
        Intent intent = new Intent(context, AlarmReceiver.class)
                .setAction(ACTION_FIRE)
                .putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(context, id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void set(Context context, int id, long at) {
        AlarmManager manager = context.getSystemService(AlarmManager.class);
        long when = Math.max(at, System.currentTimeMillis() + 1000);
        if (canScheduleExact(context)) {
            PendingIntent show = PendingIntent.getActivity(context, 0,
                    new Intent(context, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
            // setAlarmClock is the only scheduling call that Doze never delays.
            manager.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), fireIntent(context, id));
        } else {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, fireIntent(context, id));
        }
    }

    static void sync(Context context, Medicine m) {
        if (m.paused) {
            context.getSystemService(AlarmManager.class).cancel(fireIntent(context, m.id));
        } else {
            set(context, m.id, m.ringAt);
        }
    }

    static void syncAll(Context context) {
        for (Medicine m : new Store(context).all()) {
            sync(context, m);
        }
    }

    private static void commit(Context context, Medicine m) {
        new Store(context).save(m);
        sync(context, m);
        AlarmService.silence(m.id);
    }

    static void take(Context context, int id) {
        Medicine m = new Store(context).get(id);
        if (m != null) {
            m.take(System.currentTimeMillis());
            commit(context, m);
        }
    }

    static void snooze(Context context, int id) {
        Medicine m = new Store(context).get(id);
        if (m != null) {
            m.snooze(System.currentTimeMillis());
            commit(context, m);
        }
    }

    static void pause(Context context, int id) {
        Medicine m = new Store(context).get(id);
        if (m != null) {
            m.paused = true;
            commit(context, m);
        }
    }

    static void delete(Context context, int id) {
        context.getSystemService(AlarmManager.class).cancel(fireIntent(context, id));
        new Store(context).delete(id);
        AlarmService.silence(id);
    }
}
