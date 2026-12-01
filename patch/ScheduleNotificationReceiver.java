package ru.schoolwidget;
import android.Manifest;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
public class ScheduleNotificationReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID="lesson_reminders";
    @Override public void onReceive(Context context,Intent intent){
        if(intent==null||!"ru.schoolwidget.action.NOTIFY_LESSON".equals(intent.getAction()))return;
        String date=intent.getStringExtra("schedule_date"),start=intent.getStringExtra("lesson_start"),subject=intent.getStringExtra("lesson_subject");
        if(date==null||start==null||subject==null)return;
        if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)return;
        android.content.SharedPreferences prefs=context.getSharedPreferences("schedule_prefs",Context.MODE_PRIVATE);
        if(!date.equals(prefs.getString("schedule_date",null)))return;
        String today=new String[]{"Вс","Пн","Вт","Ср","Чт","Пт","Сб"}[java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK)-1];
        boolean exists=false;
        for(String line:prefs.getString("schedule","").split("\\r?\\n")){
            String[] p=line.split("\\|",-1);
            if(p.length==5&&today.equals(ScheduleValidator.canonicalDay(p[0]))&&start.equals(p[1].trim())&&subject.equals(p[3].trim())){exists=true;break;}
        }
        if(!exists)return;
        NotificationManager manager=(NotificationManager)context.getSystemService(Context.NOTIFICATION_SERVICE);
        if(manager==null)return;
        if(Build.VERSION.SDK_INT>=26)manager.createNotificationChannel(new NotificationChannel(CHANNEL_ID,"Напоминания об уроках",NotificationManager.IMPORTANCE_DEFAULT));
        Intent open=new Intent(context,MainActivity.class);open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent content=PendingIntent.getActivity(context,731,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(context,CHANNEL_ID):new Notification.Builder(context);
        Notification n=b.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("Через 5 минут урок")
                .setContentText(subject+" · "+start).setStyle(new Notification.BigTextStyle().bigText(subject+" начнётся в "+start))
                .setContentIntent(content).setAutoCancel(true).build();
        manager.notify(Math.abs((date+start+subject).hashCode()),n);
    }
}