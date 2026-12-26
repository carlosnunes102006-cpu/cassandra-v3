package com.lembrete.remedios;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Plays the alarm in the foreground until every ringing dose is answered or RING_MS passes. */
public final class AlarmService extends Service {
    static final String CHANNEL = "alarme";
    private static final int NOTIFICATION_ID = 1;

    private static AlarmService instance;

    private final Set<Integer> ringing = new LinkedHashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable timeout = this::stopRinging;
    private final Runnable beep = new Runnable() {
        @Override
        public void run() {
            if (tone != null) {
                tone.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 800);
                handler.postDelayed(this, 1500);
            }
        }
    };

    private MediaPlayer player;
    private ToneGenerator tone;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;

    static void createChannel(Context context) {
        NotificationChannel channel = new NotificationChannel(CHANNEL, "Alarme de remédio",
                NotificationManager.IMPORTANCE_HIGH);
        // The service plays the sound itself on the alarm volume.
        channel.setSound(null, null);
        channel.enableVibration(false);
        channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        context.getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    private static Notification notification(Context context, String text) {
        createChannel(context);
        PendingIntent open = PendingIntent.getActivity(context, 1,
                new Intent(context, AlarmActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_pill)
                .setContentTitle("Hora do remédio")
                .setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(open)
                .setFullScreenIntent(open, true)
                .build();
    }

    static void postFallback(Context context) {
        context.getSystemService(NotificationManager.class)
                .notify(2, notification(context, "Toque para abrir"));
    }

    static void silence(int id) {
        if (instance != null && instance.ringing.remove(id)) {
            if (instance.ringing.isEmpty()) {
                instance.stopRinging();
            } else {
                instance.getSystemService(NotificationManager.class)
                        .notify(NOTIFICATION_ID, notification(instance, instance.describe()));
            }
        }
    }

    static boolean isRinging() {
        return instance != null && !instance.ringing.isEmpty();
    }

    static boolean isTestRinging() {
        return instance != null && instance.ringing.contains(Alarms.TEST_ID);
    }

    @Override
    public void onCreate() {
        super.onCreate();
        instance = this;
        wakeLock = getSystemService(PowerManager.class)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "remedios:alarme");
        wakeLock.setReferenceCounted(false);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        // START_NOT_STICKY below, so the intent is never null.
        ringing.add(intent.getIntExtra(Alarms.EXTRA_ID, Alarms.TEST_ID));
        Notification n = notification(this, describe());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED);
        } else {
            startForeground(NOTIFICATION_ID, n);
        }
        wakeLock.acquire(Medicine.RING_MS + Medicine.MINUTE);
        startSound();
        handler.removeCallbacks(timeout);
        handler.postDelayed(timeout, Medicine.RING_MS);
        return START_NOT_STICKY;
    }

    private String describe() {
        List<String> names = new ArrayList<>();
        Store store = new Store(this);
        for (int id : ringing) {
            Medicine m = store.get(id);
            names.add(id == Alarms.TEST_ID ? "Teste do alarme" : m == null ? "Remédio" : m.name);
        }
        return String.join(", ", names);
    }

    private void startSound() {
        if (player != null || tone != null) {
            return;
        }
        AudioAttributes attributes = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        Uri uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM);
        if (uri == null) {
            uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        }
        try {
            player = new MediaPlayer();
            player.setAudioAttributes(attributes);
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            // The chosen ringtone can be unreadable (deleted file, phone not unlocked yet).
            Log.w("Remedios", "Ringtone failed, using tone generator", e);
            player.release();
            player = null;
            try {
                tone = new ToneGenerator(AudioManager.STREAM_ALARM, 100);
                beep.run();
            } catch (RuntimeException toneError) {
                Log.e("Remedios", "Tone generator failed", toneError);
            }
        }
        vibrator = getSystemService(Vibrator.class);
        vibrator.vibrate(VibrationEffect.createWaveform(new long[] {0, 800, 600}, 0), attributes);
    }

    private void stopRinging() {
        ringing.clear();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        releaseResources();
    }

    private void releaseResources() {
        handler.removeCallbacks(timeout);
        handler.removeCallbacks(beep);
        if (player != null) {
            player.release();
            player = null;
        }
        if (tone != null) {
            tone.release();
            tone = null;
        }
        if (vibrator != null) {
            vibrator.cancel();
            vibrator = null;
        }
        if (wakeLock.isHeld()) {
            wakeLock.release();
        }
    }

    @Override
    public void onDestroy() {
        releaseResources();
        instance = null;
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
