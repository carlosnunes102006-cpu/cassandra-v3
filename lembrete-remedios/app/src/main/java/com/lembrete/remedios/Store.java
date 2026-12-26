package com.lembrete.remedios;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * Device-protected storage, so alarms can be restored after a reboot before the phone is unlocked.
 * All callers run on the main thread.
 */
final class Store {
    private static final String KEY = "medicines";
    private static final String KEY_ID = "lastId";

    private final SharedPreferences prefs;

    Store(Context context) {
        prefs = context.createDeviceProtectedStorageContext()
                .getSharedPreferences("remedios", Context.MODE_PRIVATE);
    }

    List<Medicine> all() {
        List<Medicine> list = new ArrayList<>();
        try {
            JSONArray array = new JSONArray(prefs.getString(KEY, "[]"));
            for (int i = 0; i < array.length(); i++) {
                JSONObject o = array.getJSONObject(i);
                Medicine m = new Medicine();
                m.id = o.getInt("id");
                m.name = o.getString("name");
                m.intervalMin = o.getInt("intervalMin");
                m.nextAt = o.getLong("nextAt");
                m.ringAt = o.getLong("ringAt");
                m.lastTakenAt = o.getLong("lastTakenAt");
                m.paused = o.getBoolean("paused");
                list.add(m);
            }
        } catch (JSONException e) {
            Log.e("Remedios", "Stored data is unreadable", e);
        }
        return list;
    }

    Medicine get(int id) {
        for (Medicine m : all()) {
            if (m.id == id) {
                return m;
            }
        }
        return null;
    }

    /** Inserts when id is 0, otherwise replaces. */
    void save(Medicine medicine) {
        List<Medicine> list = all();
        if (medicine.id == 0) {
            medicine.id = prefs.getInt(KEY_ID, 0) + 1;
            prefs.edit().putInt(KEY_ID, medicine.id).commit();
            list.add(medicine);
        } else {
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id == medicine.id) {
                    list.set(i, medicine);
                }
            }
        }
        write(list);
    }

    void delete(int id) {
        List<Medicine> list = all();
        list.removeIf(m -> m.id == id);
        write(list);
    }

    private void write(List<Medicine> list) {
        JSONArray array = new JSONArray();
        try {
            for (Medicine m : list) {
                array.put(new JSONObject()
                        .put("id", m.id)
                        .put("name", m.name)
                        .put("intervalMin", m.intervalMin)
                        .put("nextAt", m.nextAt)
                        .put("ringAt", m.ringAt)
                        .put("lastTakenAt", m.lastTakenAt)
                        .put("paused", m.paused));
            }
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
        // commit, not apply: a receiver's process may die right after it returns.
        prefs.edit().putString(KEY, array.toString()).commit();
    }
}
