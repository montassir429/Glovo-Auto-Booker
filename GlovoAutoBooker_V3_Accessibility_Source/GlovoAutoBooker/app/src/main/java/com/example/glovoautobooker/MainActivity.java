
package com.example.glovoautobooker;

import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.accessibility.AccessibilityManager;
import android.content.Context;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class MainActivity extends Activity {
    private SharedPreferences prefs;
    private TextView dateValue, startValue, endValue, status;
    private EditText city, minDuration, maxDuration, minPrime, maxBookings;
    private Calendar selectedDate = Calendar.getInstance();

    private int dp(int v) {
        return (int)(v * getResources().getDisplayMetrics().density);
    }

    private TextView label(String value) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(15);
        t.setTextColor(0xFF263238);
        t.setPadding(0, dp(12), 0, dp(5));
        return t;
    }

    private EditText input(String hint, String value) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setHint(hint);
        e.setText(value);
        e.setTextSize(16);
        e.setPadding(dp(12), dp(8), dp(12), dp(8));
        e.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(0xFF00AFC1)
        );
        return e;
    }

    private Button button(String value) {
        Button b = new Button(this);
        b.setText(value);
        b.setAllCaps(false);
        return b;
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        buildScreen();
        loadSettings();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(18), dp(22), dp(28));
        root.setBackgroundColor(0xFFF5F7F8);
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Glovo Auto Booker");
        title.setTextSize(25);
        title.setTypeface(null, 1);
        title.setTextColor(0xFF102027);
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("إعدادات البحث عن حصص العمل");
        subtitle.setTextSize(16);
        subtitle.setTextColor(0xFF607D8B);
        root.addView(subtitle);

        root.addView(label("تاريخ العمل"));
        dateValue = new TextView(this);
        dateValue.setTextSize(17);
        dateValue.setPadding(dp(12), dp(13), dp(12), dp(13));
        dateValue.setBackgroundColor(0xFFFFFFFF);
        root.addView(dateValue);

        dateValue.setOnClickListener(v ->
            new DatePickerDialog(this, (view, y, m, d) -> {
                selectedDate.set(y, m, d);
                updateDate();
            }, selectedDate.get(Calendar.YEAR),
               selectedDate.get(Calendar.MONTH),
               selectedDate.get(Calendar.DAY_OF_MONTH)).show()
        );

        root.addView(label("بداية فترة البحث"));
        startValue = timePicker(root, "09:00");

        root.addView(label("نهاية فترة البحث"));
        endValue = timePicker(root, "21:00");

        root.addView(label("المدينة / القطاع"));
        city = input("مثال: Fes", "Fes");
        root.addView(city);

        root.addView(label("أقل مدة للحصة (بالساعات)"));
        minDuration = input("1", "1");
        root.addView(minDuration);

        root.addView(label("أقصى مدة للحصة (بالساعات)"));
        maxDuration = input("4", "4");
        root.addView(maxDuration);

        root.addView(label("أقل معامل Prime (اختياري)"));
        minPrime = input("1.00", "1.00");
        root.addView(minPrime);

        root.addView(label("الحد الأقصى للحصص المطابقة"));
        maxBookings = input("1", "1");
        root.addView(maxBookings);

        Button save = button("حفظ الإعدادات");
        root.addView(save);
        save.setOnClickListener(v -> saveSettings());

        status = new TextView(this);
        status.setTextSize(15);
        status.setTextColor(0xFF455A64);
        status.setPadding(0, dp(16), 0, dp(8));
        root.addView(status);

        Button accessibility = button("تفعيل صلاحية مراقبة الشاشة");
        root.addView(accessibility);
        accessibility.setOnClickListener(v -> {
            Intent i = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            startActivity(i);
        });

        LinearLayout actions = new LinearLayout(this);
        actions.setGravity(Gravity.CENTER);
        root.addView(actions);

        Button start = button("START");
        Button stop = button("STOP");

        actions.addView(start,
            new LinearLayout.LayoutParams(0, dp(54), 1));
        actions.addView(stop,
            new LinearLayout.LayoutParams(0, dp(54), 1));

        start.setOnClickListener(v -> {
            if (!saveSettings()) return;

            prefs.edit().putBoolean("monitoring_enabled", true).apply();

            Intent service = new Intent(this, BackgroundMonitorService.class);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(service);
            } else {
                startService(service);
            }

            status.setText("الحالة: المراقبة مفعّلة. افتح Glovo Rider.");
            Toast.makeText(this,
                "تم تشغيل المراقبة", Toast.LENGTH_SHORT).show();
        });

        stop.setOnClickListener(v -> {
            prefs.edit().putBoolean("monitoring_enabled", false).apply();
            stopService(new Intent(this, BackgroundMonitorService.class));
            status.setText("الحالة: متوقف");
            Toast.makeText(this,
                "تم إيقاف المراقبة", Toast.LENGTH_SHORT).show();
        });

        TextView note = new TextView(this);
        note.setText(
            "تنبيه: يجب تفعيل خدمة Accessibility يدوياً من إعدادات الهاتف. " +
            "يعمل اكتشاف الحصص عندما تكون معلومات Glovo ظاهرة على الشاشة. " +
            "هذه النسخة لا تنفذ الحجز."
        );
        note.setTextSize(13);
        note.setTextColor(0xFF8A4B08);
        note.setPadding(0, dp(18), 0, 0);
        root.addView(note);

        setContentView(scroll);
        updateDate();
    }

    private TextView timePicker(LinearLayout root, String initial) {
        TextView t = new TextView(this);
        t.setText(initial);
        t.setTextSize(17);
        t.setPadding(dp(12), dp(13), dp(12), dp(13));
        t.setBackgroundColor(0xFFFFFFFF);
        root.addView(t);

        t.setOnClickListener(v ->
            new TimePickerDialog(this, (view, h, m) ->
                t.setText(String.format(Locale.US, "%02d:%02d", h, m)),
                9, 0, true).show()
        );
        return t;
    }

    private void updateDate() {
        dateValue.setText(new SimpleDateFormat(
            "EEE, dd MMM yyyy", Locale.getDefault()
        ).format(selectedDate.getTime()));
    }

    private boolean saveSettings() {
        try {
            double min = Double.parseDouble(minDuration.getText().toString());
            double max = Double.parseDouble(maxDuration.getText().toString());
            int bookings = Integer.parseInt(maxBookings.getText().toString());

            if (min < 0 || max < min || bookings < 1) {
                Toast.makeText(this,
                    "تحقق من المدة والحد الأقصى للحصص",
                    Toast.LENGTH_LONG).show();
                return false;
            }

            String primeText = minPrime.getText().toString().trim();
            if (!primeText.isEmpty()) Double.parseDouble(primeText);

            prefs.edit()
                .putLong("date", selectedDate.getTimeInMillis())
                .putString("start", startValue.getText().toString())
                .putString("end", endValue.getText().toString())
                .putString("city", city.getText().toString().trim())
                .putString("minDuration", minDuration.getText().toString())
                .putString("maxDuration", maxDuration.getText().toString())
                .putString("minPrime", primeText)
                .putString("maxBookings", maxBookings.getText().toString())
                .apply();

            Toast.makeText(this,
                "تم حفظ الإعدادات", Toast.LENGTH_SHORT).show();
            return true;

        } catch (Exception e) {
            Toast.makeText(this,
                "تأكد من إدخال أرقام صحيحة",
                Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void loadSettings() {
        selectedDate.setTimeInMillis(
            prefs.getLong("date", System.currentTimeMillis())
        );
        updateDate();

        startValue.setText(prefs.getString("start", "09:00"));
        endValue.setText(prefs.getString("end", "21:00"));
        city.setText(prefs.getString("city", "Fes"));
        minDuration.setText(prefs.getString("minDuration", "1"));
        maxDuration.setText(prefs.getString("maxDuration", "4"));
        minPrime.setText(prefs.getString("minPrime", "1.00"));
        maxBookings.setText(prefs.getString("maxBookings", "1"));

        status.setText(
            prefs.getBoolean("monitoring_enabled", false)
                ? "الحالة: المراقبة مفعّلة"
                : "الحالة: متوقف"
        );
    }
}
