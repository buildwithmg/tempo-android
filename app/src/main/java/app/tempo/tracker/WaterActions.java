package app.tempo.tracker;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

final class WaterActions {
    static final String DRANK = "app.tempo.DRANK";
    static final String SNOOZE = "app.tempo.SNOOZE";
    static final String RETURN = "app.tempo.SNOOZED_REMINDER";
    static final String LOG = "log/";
    static SharedPreferences store(Context c) {
        return c.getSharedPreferences("water_actions", Context.MODE_PRIVATE);
    }
    private static Intent intent(Context c, String action, String id) {
        return new Intent(c, Reminders.class).setAction(action)
            .setData(new Uri.Builder().scheme("tempo").authority("water").appendPath(id).build());
    }
    static void attach(Context c, String id, Notification.Builder builder) {
        String token = UUID.randomUUID().toString();
        store(c).edit().putString("active/"+id,token).commit();
        builder.addAction(android.R.drawable.checkbox_on_background,"Drank 1 glass",action(c,DRANK,id,token));
        builder.addAction(android.R.drawable.ic_popup_reminder,"Snooze 10 min",action(c,SNOOZE,id,token));
        builder.setColor(0xff739a47);
    }
    private static PendingIntent action(Context c, String action, String id, String token) {
        Intent intent=intent(c,action,id);
        intent.setData(intent.getData().buildUpon().appendQueryParameter("occurrence",token).build());
        return PendingIntent.getBroadcast(c,0,intent,PendingIntent.FLAG_IMMUTABLE);
    }
    private static PendingIntent snoozeAlarm(Context c,String id) {
        return PendingIntent.getBroadcast(c,0,intent(c,RETURN,id),PendingIntent.FLAG_IMMUTABLE);
    }
    static void handle(Context c, Intent intent) throws JSONException {
        String id=intent.getData().getLastPathSegment();
        String token=intent.getData().getQueryParameter("occurrence");
        SharedPreferences prefs=store(c);
        if (token==null || !token.equals(prefs.getString("active/"+id,null))) return;
        String reminder=Reminders.store(c).getString(id,null);
        if (reminder==null || !"water".equals(new JSONObject(reminder).getString("target"))) return;
        long now=System.currentTimeMillis();
        SharedPreferences.Editor edit=prefs.edit().remove("active/"+id);
        if (DRANK.equals(intent.getAction())) {
            String day=new SimpleDateFormat("yyyy-MM-dd",Locale.US).format(new Date(now));
            JSONObject entry=new JSONObject().put("notificationId",token).put("id","water")
                .put("day",day).put("v",1).put("at",now);
            if (!edit.putString(LOG+token,entry.toString()).commit()) return;
        } else {
            long due=now+10*60_000L;
            if (!edit.putLong("due/"+id,due).commit()) return;
            schedule(c,id,due);
        }
        c.getSystemService(NotificationManager.class).cancel(id,1);
    }
    private static void schedule(Context c,String id,long due) {
        c.getSystemService(AlarmManager.class).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,due,snoozeAlarm(c,id));
    }
    static boolean takeSnooze(Context c,String id) {
        SharedPreferences prefs=store(c);
        long due=prefs.getLong("due/"+id,0);
        if (due==0 || due>System.currentTimeMillis()) return false;
        return prefs.edit().remove("due/"+id).commit();
    }
    static void restore(Context c,String id) {
        long due=store(c).getLong("due/"+id,0);
        if (due!=0) schedule(c,id,due);
    }
    static void cancel(Context c,String id) {
        store(c).edit().remove("active/"+id).remove("due/"+id).commit();
        c.getSystemService(AlarmManager.class).cancel(snoozeAlarm(c,id));
    }
    static String logs(Context c) throws JSONException {
        JSONArray entries=new JSONArray();
        for (Map.Entry<String,?> pair:store(c).getAll().entrySet()) {
            if (pair.getKey().startsWith(LOG)) entries.put(new JSONObject((String)pair.getValue()));
        }
        return entries.toString();
    }
}
