package app.tempo.tracker;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.Calendar;

public class Reminders extends BroadcastReceiver {
    static final String CHANNEL = "daily_reminders";
    static SharedPreferences store(Context c) {
        return c.getSharedPreferences("reminders", Context.MODE_PRIVATE);
    }
    static void channel(Context c) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager manager = c.getSystemService(NotificationManager.class);
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "Activity reminders", NotificationManager.IMPORTANCE_DEFAULT));
        }
    }
    static boolean enabled(Context c) {
        channel(c);
        NotificationManager manager = c.getSystemService(NotificationManager.class);
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 26 ||
            manager.getNotificationChannel(CHANNEL).getImportance() != NotificationManager.IMPORTANCE_NONE);
    }
    private static PendingIntent alarm(Context c, String id) {
        Intent intent = new Intent(c, Reminders.class).setAction("app.tempo.REMIND")
            .setData(Uri.fromParts("tempo", id, null));
        return PendingIntent.getBroadcast(c, 0, intent, PendingIntent.FLAG_IMMUTABLE);
    }
    static void schedule(Context c, String id, JSONObject r) throws JSONException {
        Calendar now = Calendar.getInstance();
        Calendar next = (Calendar)now.clone();
        next.set(Calendar.HOUR_OF_DAY, r.getInt("hour"));
        next.set(Calendar.MINUTE, r.getInt("minute"));
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (!next.after(now)) next.add(Calendar.DATE, 1);
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), alarm(c,id));
    }
    static void remove(Context c, String id) {
        store(c).edit().remove(id).commit();
        c.getSystemService(AlarmManager.class).cancel(alarm(c,id));
        c.getSystemService(NotificationManager.class).cancel(id, 1);
    }
    @Override public void onReceive(Context c, Intent intent) {
        if (!"app.tempo.REMIND".equals(intent.getAction())) {
            for (String id : store(c).getAll().keySet()) {
                try {schedule(c,id,new JSONObject(store(c).getString(id,"")));} catch(JSONException ignored) {}
            }
            return;
        }
        String id = intent.getData().getSchemeSpecificPart();
        String raw = store(c).getString(id,null);
        if (raw == null) return;
        try {
            JSONObject r = new JSONObject(raw);
            schedule(c,id,r);
            if (!enabled(c) || (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED)) return;
            Intent open = new Intent(c, MainActivity.class).setAction("app.tempo.OPEN")
                .setData(Uri.fromParts("tempo",r.getString("target"),null))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            PendingIntent tap = PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_IMMUTABLE);
            Notification.Builder n = Build.VERSION.SDK_INT >= 26 ? new Notification.Builder(c,CHANNEL) : new Notification.Builder(c);
            c.getSystemService(NotificationManager.class).notify(id,1,n.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(r.getString("name")).setContentText("Your Tempo reminder").setContentIntent(tap).setAutoCancel(true).build());
        } catch(JSONException ignored) {}
    }
}
