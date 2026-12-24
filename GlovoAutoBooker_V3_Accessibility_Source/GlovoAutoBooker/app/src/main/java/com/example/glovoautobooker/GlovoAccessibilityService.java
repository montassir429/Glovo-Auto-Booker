
package com.example.glovoautobooker;

import android.accessibilityservice.AccessibilityService;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.SharedPreferences;
import android.os.Build;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class GlovoAccessibilityService extends AccessibilityService {
    private static final String CHANNEL = "glovo_session_detection";
    private static final int NOTIFICATION_ID = 2042;

    private String lastMatch = "";
    private long lastNotificationTime = 0;

    @Override
    public void onServiceConnected() {
        super.onServiceConnected();
        createChannel();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;

        SharedPreferences prefs =
            getSharedPreferences("settings", MODE_PRIVATE);

        if (!prefs.getBoolean("monitoring_enabled", false)) return;

        String packageName = event.getPackageName()
            .toString().toLowerCase(Locale.ROOT);

        if (!packageName.contains("glovo")) return;

        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;

        StringBuilder content = new StringBuilder();
        collectText(root, content, 0);

        String visibleText = content.toString().trim();
        if (visibleText.isEmpty()) return;

        if (matchesSettings(visibleText, prefs)) {
            String key = visibleText;

            long now = System.currentTimeMillis();
            if (!key.equals(lastMatch) || now - lastNotificationTime > 60000) {
                lastMatch = key;
                lastNotificationTime = now;

                showNotification(
                    "تم العثور على حصة محتملة",
                    "توجد معلومات قد تطابق إعداداتك. افتح Glovo للتحقق."
                );
            }
        }
    }

    private void collectText(
        AccessibilityNodeInfo node,
        StringBuilder out,
        int depth
    ) {
        if (node == null || depth > 30) return;

        CharSequence text = node.getText();
        if (text != null && text.length() > 0) {
            out.append(text).append(' ');
        }

        CharSequence description = node.getContentDescription();
        if (description != null && description.length() > 0) {
            out.append(description).append(' ');
        }

        for (int i = 0; i < node.getChildCount(); i++) {
            collectText(node.getChild(i), out, depth + 1);
        }
    }

    private boolean matchesSettings(
        String text,
        SharedPreferences prefs
    ) {
        String normalized = text.toLowerCase(Locale.ROOT);

        String city = prefs.getString("city", "Fes")
            .toLowerCase(Locale.ROOT).trim();

        if (!city.isEmpty() && !normalized.contains(city)) {
            return false;
        }

        String start = prefs.getString("start", "09:00");
        String end = prefs.getString("end", "21:00");

        Matcher timeMatcher = Pattern.compile(
            "(\\d{1,2}:\\d{2})\\s*[-–]\\s*(\\d{1,2}:\\d{2})"
        ).matcher(text);

        if (!timeMatcher.find()) return false;

        int[] sessionStart = parseTime(timeMatcher.group(1));
        int[] sessionEnd = parseTime(timeMatcher.group(2));
        int[] searchStart = parseTime(start);
        int[] searchEnd = parseTime(end);

        if (sessionStart == null || sessionEnd == null ||
            searchStart == null || searchEnd == null) return false;

        int startMinutes = sessionStart[0] * 60 + sessionStart[1];
        int endMinutes = sessionEnd[0] * 60 + sessionEnd[1];
        int windowStart = searchStart[0] * 60 + searchStart[1];
        int windowEnd = searchEnd[0] * 60 + searchEnd[1];

        if (startMinutes < windowStart || endMinutes > windowEnd) {
            return false;
        }

        double duration = (endMinutes - startMinutes) / 60.0;

        try {
            double min = Double.parseDouble(
                prefs.getString("minDuration", "1")
            );
            double max = Double.parseDouble(
                prefs.getString("maxDuration", "4")
            );

            if (duration < min || duration > max) return false;
        } catch (Exception e) {
            return false;
        }

        String primeText = prefs.getString("minPrime", "").trim();
        if (!primeText.isEmpty()) {
            try {
                double requiredPrime = Double.parseDouble(primeText);
                Matcher primeMatcher = Pattern.compile(
                    "(?i)prime\\s*[: ]?\\s*(\\d+(?:[.,]\\d+)?)"
                ).matcher(text);

                if (!primeMatcher.find()) return false;

                double foundPrime = Double.parseDouble(
                    primeMatcher.group(1).replace(',', '.')
                );

                if (foundPrime < requiredPrime) return false;

            } catch (Exception e) {
                return false;
            }
        }

        // لا يمكن تأكيد تاريخ الحصة إذا لم يظهر التاريخ في النص المقروء.
        // لذلك لا ندّعي أن التاريخ تم التحقق منه في هذه النسخة.
        return true;
    }

    private int[] parseTime(String value) {
        try {
            String[] parts = value.split(":");
            int h = Integer.parseInt(parts[0]);
            int m = Integer.parseInt(parts[1]);

            if (h < 0 || h > 23 || m < 0 || m > 59) return null;
            return new int[]{h, m};
        } catch (Exception e) {
            return null;
        }
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                CHANNEL,
                "اكتشاف حصص Glovo",
                NotificationManager.IMPORTANCE_DEFAULT
            );
            getSystemService(NotificationManager.class)
                .createNotificationChannel(channel);
        }
    }

    private void showNotification(String title, String body) {
        Notification.Builder builder =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL)
                : new Notification.Builder(this);

        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true);

        getSystemService(NotificationManager.class)
            .notify(NOTIFICATION_ID, builder.build());
    }

    @Override
    public void onInterrupt() {
    }
}
