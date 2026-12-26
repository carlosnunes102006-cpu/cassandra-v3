package com.lembrete.remedios;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.InputType;
import android.text.format.DateFormat;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.Toast;

import java.util.Calendar;
import java.util.List;
import java.util.TimeZone;
import java.util.function.LongConsumer;

public final class MainActivity extends Activity {
    private static final long REFRESH_MS = 10_000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() {
        @Override
        public void run() {
            render();
            handler.postDelayed(this, REFRESH_MS);
        }
    };
    private LinearLayout page;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        AlarmService.createChannel(this);
        page = Ui.page(this);
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        // Restores alarms lost to a force stop.
        Alarms.syncAll(this);
        handler.post(refresh);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacks(refresh);
        super.onPause();
    }

    private void render() {
        page.removeAllViews();
        Ui.text(this, page, "Meus Remédios", 30, Ui.GREEN);
        renderWarnings();

        List<Medicine> medicines = new Store(this).all();
        long now = System.currentTimeMillis();
        if (medicines.isEmpty()) {
            Ui.text(this, page, "Nenhum remédio ainda. Toque em \"Adicionar remédio\".", 16, Ui.GRAY);
        }
        for (Medicine m : medicines) {
            renderMedicine(m, now);
        }
        Ui.primary(Ui.button(this, page, "+ Adicionar remédio", v -> edit(new Medicine())), Ui.GREEN);
        Ui.button(this, page, "Testar alarme (toca em 10 segundos)", v -> {
            Alarms.set(this, Alarms.TEST_ID, System.currentTimeMillis() + 10_000);
            toast("Bloqueie a tela e espere 10 segundos");
        });
    }

    private void renderMedicine(Medicine m, long now) {
        LinearLayout card = Ui.card(this, page);
        Ui.text(this, card, m.name, 22, 0xFF111111);
        Ui.text(this, card, "A cada " + Ui.interval(m.intervalMin), 15, Ui.GRAY);
        if (m.paused) {
            Ui.text(this, card, "PAUSADO", 18, Ui.GRAY);
        } else if (m.isDue(now)) {
            Ui.text(this, card, "ATRASADO desde " + Ui.when(this, m.nextAt), 18, Ui.RED);
        } else {
            Ui.text(this, card, "Próxima: " + Ui.when(this, m.nextAt)
                    + " (em " + Ui.remaining(m.nextAt - now) + ")", 18, Ui.GREEN);
        }
        if (m.lastTakenAt > 0) {
            Ui.text(this, card, "Última tomada: " + Ui.when(this, m.lastTakenAt), 15, Ui.GRAY);
        }
        if (!m.paused) {
            Ui.button(this, card, "Tomei agora", v -> confirm(
                    "Tomou " + m.name + " agora? A próxima será daqui a "
                            + Ui.interval(m.intervalMin) + ".",
                    () -> Alarms.take(this, m.id)));
        }
        LinearLayout row = new LinearLayout(this);
        card.addView(row);
        addToRow(row, m.paused ? "Retomar" : "Pausar", () -> {
            if (m.paused) {
                resume(m);
            } else {
                Alarms.pause(this, m.id);
                render();
            }
        });
        addToRow(row, "Editar", () -> edit(m));
        addToRow(row, "Excluir", () -> confirm("Excluir " + m.name + "?",
                () -> Alarms.delete(this, m.id)));
    }

    private void addToRow(LinearLayout row, String label, Runnable action) {
        Ui.button(this, row, label, v -> action.run())
                .setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
    }

    private void resume(Medicine m) {
        long now = System.currentTimeMillis();
        if (m.nextAt > now) {
            apply(m, m.nextAt);
        } else {
            pickTime("Que horas é a próxima dose?", at -> apply(m, at));
        }
    }

    private void apply(Medicine m, long nextAt) {
        m.scheduleDose(nextAt);
        new Store(this).save(m);
        Alarms.sync(this, m);
        AlarmService.silence(m.id);
        render();
        toast(m.name + ": próxima " + Ui.when(this, m.nextAt));
    }

    private void edit(Medicine m) {
        boolean isNew = m.id == 0;
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int pad = Ui.dp(this, 20);
        form.setPadding(pad, pad / 2, pad, 0);

        EditText name = field(form, "Nome do remédio", m.name,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        Ui.text(this, form, "Tomar a cada:", 16, Ui.GRAY);
        EditText hours = field(form, "Horas (ex.: 6)",
                isNew ? "" : String.valueOf(m.intervalMin / 60), InputType.TYPE_CLASS_NUMBER);
        EditText minutes = field(form, "Minutos (opcional)",
                isNew || m.intervalMin % 60 == 0 ? "" : String.valueOf(m.intervalMin % 60),
                InputType.TYPE_CLASS_NUMBER);

        Ui.text(this, form, "Próxima dose:", 16, Ui.GRAY);
        RadioGroup group = new RadioGroup(this);
        RadioButton keep = radio(group, "Manter como está");
        RadioButton tookNow = radio(group, "Acabei de tomar agora");
        RadioButton choose = radio(group, "Escolher o horário");
        keep.setVisibility(isNew ? android.view.View.GONE : android.view.View.VISIBLE);
        (isNew ? tookNow : keep).setChecked(true);
        form.addView(group);

        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.addView(form);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(isNew ? "Novo remédio" : "Editar remédio")
                .setView(scroll)
                .setPositiveButton("Salvar", null)
                .setNegativeButton("Cancelar", null)
                .create();
        dialog.show();
        // Set after show() so invalid input keeps the dialog open.
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String typedName = name.getText().toString().trim();
            int total = Medicine.parseInterval(hours.getText().toString(),
                    minutes.getText().toString());
            if (typedName.isEmpty()) {
                name.setError("Digite o nome");
                return;
            }
            if (total < 0) {
                hours.setError("Intervalo inválido (até 720 h e 59 min)");
                return;
            }
            m.name = typedName;
            m.intervalMin = total;
            dialog.dismiss();
            if (tookNow.isChecked()) {
                m.lastTakenAt = System.currentTimeMillis();
                apply(m, m.lastTakenAt + total * Medicine.MINUTE);
            } else if (choose.isChecked()) {
                pickTime("Horário da próxima dose", at -> apply(m, at));
            } else {
                // Re-read: the alarm may have fired while the dialog was open.
                Store store = new Store(this);
                Medicine current = store.get(m.id);
                current.name = typedName;
                current.intervalMin = total;
                store.save(current);
                Alarms.sync(this, current);
                render();
            }
        });
    }

    private EditText field(LinearLayout form, String hint, String value, int type) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(type);
        form.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    private RadioButton radio(RadioGroup group, String label) {
        RadioButton b = new RadioButton(this);
        b.setId(android.view.View.generateViewId());
        b.setText(label);
        group.addView(b);
        return b;
    }

    private void pickTime(String title, LongConsumer result) {
        Calendar c = Calendar.getInstance();
        TimePickerDialog picker = new TimePickerDialog(this,
                (view, hour, minute) -> result.accept(Medicine.nextClockTime(
                        System.currentTimeMillis(), hour, minute, TimeZone.getDefault())),
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), DateFormat.is24HourFormat(this));
        picker.setMessage(title);
        picker.setOnCancelListener(d -> toast("Nada foi salvo"));
        picker.show();
    }

    private void confirm(String message, Runnable action) {
        new AlertDialog.Builder(this)
                .setMessage(message)
                .setPositiveButton("Sim", (d, w) -> {
                    action.run();
                    render();
                })
                .setNegativeButton("Não", null)
                .show();
    }

    /** One red button per system setting that could stop the alarm from ringing. */
    private void renderWarnings() {
        NotificationManager notifications = getSystemService(NotificationManager.class);
        Uri self = Uri.parse("package:" + getPackageName());
        if (!notifications.areNotificationsEnabled()
                || notifications.getNotificationChannel(AlarmService.CHANNEL).getImportance()
                < NotificationManager.IMPORTANCE_HIGH) {
            warning("Notificações bloqueadas. Toque para liberar.",
                    new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                            .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
        if (Build.VERSION.SDK_INT >= 31 && !Alarms.canScheduleExact(this)) {
            warning("Alarme exato desligado. Toque para liberar.",
                    new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, self));
        }
        if (Build.VERSION.SDK_INT >= 34 && !notifications.canUseFullScreenIntent()) {
            warning("Tela cheia desligada. Toque para liberar.",
                    new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, self));
        }
        if (!getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName())) {
            warning("Economia de bateria pode atrapalhar o alarme. Toque e permita.",
                    new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, self));
        }
        if (getSystemService(AudioManager.class).getStreamVolume(AudioManager.STREAM_ALARM) == 0) {
            warning("Volume de ALARME está no zero. Toque para aumentar.",
                    new Intent(Settings.ACTION_SOUND_SETTINGS));
        }
    }

    private void warning(String message, Intent settings) {
        Ui.primary(Ui.button(this, page, message, v -> {
            try {
                startActivity(settings);
            } catch (android.content.ActivityNotFoundException e) {
                toast("Abra as configurações do celular e procure o app Meus Remédios");
            }
        }), Ui.RED);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }
}
