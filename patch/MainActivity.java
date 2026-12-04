package ru.schoolwidget;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Matrix;
import android.graphics.Typeface;
import android.graphics.Rect;
import androidx.exifinterface.media.ExifInterface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Build;
import android.content.pm.PackageManager;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.Switch;
import org.json.JSONArray;
import org.json.JSONObject;
import com.googlecode.tesseract.android.TessBaseAPI;
import com.googlecode.tesseract.android.ResultIterator;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String PREFS="schedule_prefs", KEY="schedule", KEY_DATE="schedule_date", KEY_HISTORY="schedule_history", KEY_NOTIFICATIONS="notifications_enabled", KEY_ACCENT="accent_color";
    private String activeTab="home";
    private static final String[] START={"","08:00","08:50","09:45","10:40","11:35","12:25"};
    private static final String[] END={"","08:40","09:30","10:25","11:20","12:15","13:05"};
    private static final String[] MON_START={"08:00","08:35","09:25","10:15","11:05","11:55","12:40","13:30","14:25","15:20","16:05","16:50","17:35"};
    private static final String[] MON_END={"08:30","09:15","10:05","10:55","11:45","12:35","13:20","14:10","15:05","16:00","16:45","17:30","18:15"};
    private EditText editor;
    private TextView ocrResult, ocrStatus;
    private Button dateButton;
    private String scheduleDate;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private Future<?> ocrTask;
    private int ocrRequestId=0;
    private static final int REQUEST_POST_NOTIFICATIONS=7312;
    private static final int REQUEST_PICK_SCHEDULE_IMAGE=7313;

    private static class Word {
        String text; Rect box;
        Word(String t, Rect b){text=t;box=b;}
        float x(){return box.centerX();}
        float y(){return box.centerY();}
    }
    private static class OLine {
        List<Word> words=new ArrayList<>(); float y;
        String text(){StringBuilder s=new StringBuilder(); for(Word w:words){if(s.length()>0)s.append(' ');s.append(w.text);}return s.toString();}
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        scheduleDate=getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY_DATE,null);
        buildScreen(); handleIncoming(getIntent());
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent); handleIncoming(intent);
    }
    private void buildImportScreen() {
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        getWindow().getDecorView().setSystemUiVisibility(0);
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setClipToPadding(false);
        LinearLayout page=new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20),dp(26),dp(20),dp(28));
        scroll.addView(page);

        TextView brand=new TextView(this);
        brand.setText("SCHOOL WIDGET  /  9А");
        brand.setTextSize(12);
        brand.setLetterSpacing(0.12f);
        brand.setTextColor(accentColor());
        brand.setTypeface(null,Typeface.BOLD);
        page.addView(brand);

        TextView title=new TextView(this);
        title.setText("Расписание уроков");
        title.setTextSize(27);
        title.setTextColor(Color.WHITE);
        title.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams titleParams=new LinearLayout.LayoutParams(-1,-2);
        titleParams.topMargin=dp(7);
        page.addView(title,titleParams);

        TextView help=new TextView(this);
        help.setText("Выбери фото расписания прямо здесь или отправь его через меню «Поделиться». Затем проверь распознанные уроки и дату.");
        help.setTextSize(14);
        help.setLineSpacing(dp(2),1f);
        help.setTextColor(Color.rgb(155,160,170));
        LinearLayout.LayoutParams helpParams=new LinearLayout.LayoutParams(-1,-2);
        helpParams.topMargin=dp(8);
        helpParams.bottomMargin=dp(20);
        page.addView(help,helpParams);

        Button pickPhoto=new Button(this);
        pickPhoto.setText("▣   Выбрать фото расписания");
        pickPhoto.setAllCaps(false);
        pickPhoto.setTextSize(15);
        pickPhoto.setTypeface(null,Typeface.BOLD);
        pickPhoto.setTextColor(Color.WHITE);
        pickPhoto.setBackground(panel(accentColor(),accentColor()));
        LinearLayout.LayoutParams pickParams=new LinearLayout.LayoutParams(-1,dp(56));
        pickParams.bottomMargin=dp(12);
        page.addView(pickPhoto,pickParams);
        pickPhoto.setOnClickListener(v -> chooseScheduleImage());

        dateButton=new Button(this);
        dateButton.setText(scheduleDate==null ? "◷   Выбрать дату расписания" : "◷   Дата: "+formatDateForUi(scheduleDate));
        dateButton.setAllCaps(false);
        dateButton.setTextSize(14);
        dateButton.setTypeface(null,Typeface.BOLD);
        dateButton.setTextColor(accentColor());
        dateButton.setPadding(dp(16),dp(8),dp(16),dp(8));
        dateButton.setBackground(panel(Color.rgb(14,14,16),Color.rgb(43,48,54)));
        dateButton.setOnClickListener(v -> chooseScheduleDate());
        page.addView(dateButton,new LinearLayout.LayoutParams(-1,dp(54)));

        TextView section=new TextView(this);
        section.setText("РАСПОЗНАВАНИЕ");
        section.setTextSize(11);
        section.setLetterSpacing(0.1f);
        section.setTypeface(null,Typeface.BOLD);
        section.setTextColor(Color.rgb(120,130,142));
        LinearLayout.LayoutParams sectionParams=new LinearLayout.LayoutParams(-1,-2);
        sectionParams.topMargin=dp(22);
        sectionParams.bottomMargin=dp(8);
        page.addView(section,sectionParams);

        ocrStatus=new TextView(this);
        ocrStatus.setText("Ожидаю фотографию расписания…");
        ocrStatus.setTextSize(13);
        ocrStatus.setTextColor(accentColor());
        page.addView(ocrStatus);

        ocrResult=new TextView(this);
        ocrResult.setText("Распознанные уроки появятся здесь.");
        ocrResult.setTextSize(14);
        ocrResult.setTextColor(Color.rgb(235,238,242));
        ocrResult.setLineSpacing(dp(3),1f);
        ocrResult.setPadding(dp(16),dp(15),dp(16),dp(15));
        ocrResult.setBackground(panel(Color.rgb(13,13,15),Color.rgb(38,42,48)));
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);
        rp.topMargin=dp(9);
        page.addView(ocrResult,rp);

        TextView editTitle=new TextView(this);
        editTitle.setText("Проверь перед сохранением");
        editTitle.setTextSize(18);
        editTitle.setTextColor(Color.WHITE);
        editTitle.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams editTitleParams=new LinearLayout.LayoutParams(-1,-2);
        editTitleParams.topMargin=dp(24);
        editTitleParams.bottomMargin=dp(5);
        page.addView(editTitle,editTitleParams);

        TextView format=new TextView(this);
        format.setText("День  |  Начало  |  Конец  |  Предмет  |  Кабинет");
        format.setTextSize(11);
        format.setTextColor(Color.rgb(125,132,142));
        page.addView(format);

        editor=new EditText(this);
        editor.setGravity(Gravity.TOP|Gravity.START);
        editor.setMinLines(8);
        editor.setTextSize(14);
        editor.setTextColor(Color.rgb(240,242,245));
        editor.setHintTextColor(Color.rgb(105,112,122));
        editor.setPadding(dp(15),dp(14),dp(15),dp(14));
        editor.setBackground(panel(Color.rgb(13,13,15),Color.rgb(43,48,54)));
        editor.setText(getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY,""));
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,-2);
        ep.topMargin=dp(10);
        page.addView(editor,ep);

        Button save=new Button(this);
        save.setText("Сохранить расписание");
        save.setAllCaps(false);
        save.setTextSize(15);
        save.setTypeface(null,Typeface.BOLD);
        save.setTextColor(Color.BLACK);
        save.setBackground(panel(accentColor(),accentColor()));
        LinearLayout.LayoutParams saveParams=new LinearLayout.LayoutParams(-1,dp(54));
        saveParams.topMargin=dp(16);
        page.addView(save,saveParams);
        save.setOnClickListener(v -> saveSchedule());
        setContentView(createShell(scroll,"schedule"));
    }


    private void buildScreen() {
        if ("schedule".equals(activeTab)) { buildImportScreen(); return; }
        if ("history".equals(activeTab)) { buildHistoryScreen(); return; }
        if ("stats".equals(activeTab)) { buildStatsScreen(); return; }
        if ("settings".equals(activeTab)) { buildSettingsScreen(); return; }
        buildHomeScreen();
    }

    private View createShell(View content,String selected) {
        LinearLayout shell=new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(Color.BLACK);
        shell.addView(content,new LinearLayout.LayoutParams(-1,0,1f));
        LinearLayout nav=new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(dp(4),dp(7),dp(4),dp(7));
        nav.setBackgroundColor(Color.rgb(8,8,9));
        String[] ids={"home","schedule","history","stats","settings"};
        String[] labels={"⌂\nГлавная","▤\nРасписание","◷\nИстория","▥\nСтатистика","⚙\nНастройки"};
        for(int i=0;i<ids.length;i++) {
            final String id=ids[i];
            TextView item=new TextView(this);
            item.setText(labels[i]);
            item.setGravity(Gravity.CENTER);
            item.setTextSize(10);
            item.setLineSpacing(dp(2),1f);
            item.setTypeface(null,Typeface.BOLD);
            item.setTextColor(selected.equals(id)?accentColor():Color.rgb(125,130,140));
            item.setPadding(dp(2),dp(4),dp(2),dp(4));
            nav.addView(item,new LinearLayout.LayoutParams(0,dp(48),1f));
            item.setOnClickListener(v->{activeTab=id;buildScreen();});
        }
        shell.addView(nav,new LinearLayout.LayoutParams(-1,dp(60)));
        return shell;
    }

    private ScrollView page(String title,String subtitle) {
        ScrollView scroll=new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.BLACK);
        LinearLayout body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(20),dp(25),dp(20),dp(28));
        scroll.addView(body);
        TextView brand=new TextView(this);
        brand.setText("SCHOOL WIDGET  /  9А");
        brand.setTextSize(12); brand.setLetterSpacing(0.12f);
        brand.setTextColor(accentColor()); brand.setTypeface(null,Typeface.BOLD);
        body.addView(brand);
        TextView heading=new TextView(this);
        heading.setText(title); heading.setTextSize(27);
        heading.setTextColor(Color.WHITE); heading.setTypeface(null,Typeface.BOLD);
        LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(-1,-2); hp.topMargin=dp(8);
        body.addView(heading,hp);
        if(subtitle!=null && !subtitle.isEmpty()) {
            TextView sub=new TextView(this); sub.setText(subtitle); sub.setTextSize(14);
            sub.setTextColor(Color.rgb(150,155,165)); sub.setLineSpacing(dp(2),1f);
            LinearLayout.LayoutParams sp=new LinearLayout.LayoutParams(-1,-2); sp.topMargin=dp(7); sp.bottomMargin=dp(18);
            body.addView(sub,sp);
        }
        return scroll;
    }

    private LinearLayout pageBody(ScrollView scroll) { return (LinearLayout)scroll.getChildAt(0); }

    private TextView card(String text) {
        TextView view=new TextView(this); view.setText(text); view.setTextSize(15);
        view.setTextColor(Color.rgb(235,238,242)); view.setLineSpacing(dp(3),1f);
        view.setPadding(dp(16),dp(15),dp(16),dp(15));
        view.setBackground(panel(Color.rgb(14,14,16),Color.rgb(43,48,54)));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2); p.bottomMargin=dp(12);
        view.setLayoutParams(p); return view;
    }

    private void section(LinearLayout body,String value) {
        TextView t=new TextView(this); t.setText(value.toUpperCase(new Locale("ru")));
        t.setTextSize(11); t.setLetterSpacing(0.08f); t.setTypeface(null,Typeface.BOLD);
        t.setTextColor(Color.rgb(125,132,142));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);
        p.topMargin=dp(14); p.bottomMargin=dp(9); body.addView(t,p);
    }

    private Button actionButton(String label,Runnable action) {
        Button b=new Button(this); b.setText(label); b.setAllCaps(false); b.setTextSize(14);
        b.setTypeface(null,Typeface.BOLD); b.setTextColor(Color.WHITE);
        b.setBackground(panel(accentColor(),accentColor()));
        b.setOnClickListener(v->action.run()); return b;
    }

    private List<String[]> savedRows() {
        List<String[]> result=new ArrayList<>();
        String raw=getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY,"");
        for(String row:raw.split("\\r?\\n")) {
            String[] p=row.split("\\|",-1);
            if(p.length==5) result.add(p);
        }
        return result;
    }

    private String todayName() {
        return new String[]{"Вс","Пн","Вт","Ср","Чт","Пт","Сб"}[Calendar.getInstance().get(Calendar.DAY_OF_WEEK)-1];
    }

    private void buildHomeScreen() {
        ScrollView scroll=page("Твой учебный день","Текущее расписание и ближайшие уроки — всё на одном экране.");
        LinearLayout body=pageBody(scroll);
        android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        String raw=prefs.getString(KEY,""), date=prefs.getString(KEY_DATE,null);
        List<String[]> rows=savedRows();
        List<String[]> todays=new ArrayList<>();
        for(String[] p:rows) if(ScheduleValidator.canonicalDay(p[0]).equals(todayName())) todays.add(p);
        Collections.sort(todays,Comparator.comparingInt(a->ScheduleValidator.minutes(a[1])));
        int now=Calendar.getInstance().get(Calendar.HOUR_OF_DAY)*60+Calendar.getInstance().get(Calendar.MINUTE);
        String current="Пока нет сохранённого расписания.";
        String next="";
        for(String[] p:todays) {
            int start=ScheduleValidator.minutes(p[1]), end=ScheduleValidator.minutes(p[2]);
            if(now>=start && now<end) {
                current="СЕЙЧАС ИДЁТ\n"+p[3]+"\nКабинет "+p[4]+" · "+p[1]+"–"+p[2]+"\nДо конца: "+(end-now)+" мин";
            } else if(start>now && next.isEmpty()) {
                next="СЛЕДУЮЩИЙ УРОК\n"+p[3]+"\nКабинет "+p[4]+" · "+p[1]+"–"+p[2]+"\nДо начала: "+(start-now)+" мин";
            }
        }
        section(body,"СЕЙЧАС");
        body.addView(card(current));
        if(!next.isEmpty()) { section(body,"ДАЛЬШЕ"); body.addView(card(next)); }
        section(body,"СЕГОДНЯ");
        StringBuilder list=new StringBuilder();
        if(todays.isEmpty()) list.append("На сегодня уроки не найдены.\nЗагрузи актуальное фото расписания.");
        else for(int i=0;i<todays.size();i++) {
            String[] p=todays.get(i);
            list.append(i+1).append(".  ").append(p[1]).append("–").append(p[2]).append("  ·  ").append(p[3]).append("  ·  каб. ").append(p[4]);
            if(i<todays.size()-1) list.append("\n\n");
        }
        body.addView(card(list.toString()));
        section(body,"АКТУАЛЬНОЕ РАСПИСАНИЕ");
        body.addView(card(date==null?"Дата ещё не выбрана":"Дата: "+formatDateForUi(date)+"\nУроков: "+rows.size()));
        Button add=actionButton("＋  Добавить / распознать расписание",()->{activeTab="schedule";buildScreen();});
        body.addView(add,new LinearLayout.LayoutParams(-1,dp(54)));
        setContentView(createShell(scroll,"home"));
    }

    private JSONArray historyArray() {
        try { return new JSONArray(getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY_HISTORY,"[]")); }
        catch(Exception e) { return new JSONArray(); }
    }

    private void rememberCurrentSchedule(android.content.SharedPreferences prefs,String newValue,String newDate) {
        String old=prefs.getString(KEY,""), oldDate=prefs.getString(KEY_DATE,null);
        if(old.trim().isEmpty() || oldDate==null || (old.equals(newValue)&&oldDate.equals(newDate))) return;
        JSONArray history=historyArray();
        try {
            JSONObject item=new JSONObject(); item.put("date",oldDate); item.put("schedule",old);
            JSONArray updated=new JSONArray(); updated.put(item);
            for(int i=0;i<history.length() && i<29;i++) {
                JSONObject previous=history.getJSONObject(i);
                if(!oldDate.equals(previous.optString("date"))) updated.put(previous);
            }
            prefs.edit().putString(KEY_HISTORY,updated.toString()).apply();
        } catch(Exception ignored) { }
    }

    private void buildHistoryScreen() {
        ScrollView scroll=page("История расписаний","Предыдущие расписания сохраняются на этом телефоне автоматически при замене.");
        LinearLayout body=pageBody(scroll); JSONArray history=historyArray();
        section(body,"СОХРАНЁННЫЕ ДНИ");
        if(history.length()==0) body.addView(card("История пока пустая. Когда загрузишь новое расписание, предыдущее появится здесь."));
        for(int i=0;i<history.length();i++) {
            JSONObject item=history.optJSONObject(i); if(item==null) continue;
            String date=item.optString("date",""), raw=item.optString("schedule","");
            int count=0; for(String row:raw.split("\\r?\\n")) if(!row.trim().isEmpty()) count++;
            body.addView(card(formatDateForUi(date)+"\n"+count+" уроков\n\n"+raw));
        }
        setContentView(createShell(scroll,"history"));
    }

    private void buildStatsScreen() {
        ScrollView scroll=page("Статистика","Небольшая сводка по сохранённым расписаниям.");
        LinearLayout body=pageBody(scroll); int total=0, days=0;
        java.util.HashMap<String,Integer> subjects=new java.util.HashMap<>();
        List<String> datasets=new ArrayList<>();
        String current=getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY,"");
        if(!current.trim().isEmpty()) datasets.add(current);
        JSONArray history=historyArray();
        for(int i=0;i<history.length();i++) {
            JSONObject item=history.optJSONObject(i); if(item!=null) datasets.add(item.optString("schedule",""));
        }
        days=datasets.size();
        for(String data:datasets) for(String row:data.split("\\r?\\n")) {
            String[] p=row.split("\\|",-1);
            if(p.length==5) { total++; String name=p[3].trim(); subjects.put(name,subjects.containsKey(name)?subjects.get(name)+1:1); }
        }
        section(body,"ОБЩАЯ СТАТИСТИКА");
        body.addView(card("Сохранённых расписаний\n"+days+"\n\nВсего уроков\n"+total+"\n\nРазных предметов\n"+subjects.size()));
        section(body,"ПРЕДМЕТЫ");
        if(subjects.isEmpty()) body.addView(card("Статистика появится после сохранения расписания."));
        List<String> names=new ArrayList<>(subjects.keySet()); Collections.sort(names);
        for(String name:names) body.addView(card(name+"\n"+subjects.get(name)+" уроков"));
        setContentView(createShell(scroll,"stats"));
    }

    private void buildSettingsScreen() {
        ScrollView scroll=page("Настройки","Управляй напоминаниями и поведением приложения.");
        LinearLayout body=pageBody(scroll);
        section(body,"УВЕДОМЛЕНИЯ");
        Switch notifications=new Switch(this);
        notifications.setText("Напоминать за 5 минут до урока");
        notifications.setTextColor(Color.WHITE); notifications.setTextSize(15);
        notifications.setPadding(dp(14),dp(12),dp(14),dp(12));
        notifications.setBackground(panel(Color.rgb(14,14,16),Color.rgb(43,48,54)));
        android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        notifications.setChecked(prefs.getBoolean(KEY_NOTIFICATIONS,true));
        notifications.setOnCheckedChangeListener((button,enabled)->{
            prefs.edit().putBoolean(KEY_NOTIFICATIONS,enabled).apply();
            String schedule=prefs.getString(KEY,""), date=prefs.getString(KEY_DATE,null);
            if(enabled) {
                if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                    requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQUEST_POST_NOTIFICATIONS);
                else ScheduleWidgetProvider.scheduleNotifications(this,schedule,date);
            } else ScheduleWidgetProvider.scheduleNotifications(this,"",null);
            Toast.makeText(this,enabled?"Напоминания включены":"Напоминания выключены",Toast.LENGTH_SHORT).show();
        });
        body.addView(notifications,new LinearLayout.LayoutParams(-1,dp(58)));
        section(body,"ОФОРМЛЕНИЕ");
        body.addView(card("Стиль: AMOLED\\nФон всегда чёрный. Можно выбрать оттенок красного акцента."));
        LinearLayout colors=new LinearLayout(this);
        colors.setOrientation(LinearLayout.HORIZONTAL);
        int[] shades={Color.rgb(255,45,65),Color.rgb(255,82,82),Color.rgb(190,24,55)};
        String[] shadeNames={"Красный","Алый","Бордовый"};
        for(int i=0;i<shades.length;i++) {
            final int shade=shades[i];
            Button choice=new Button(this); choice.setText(shadeNames[i]); choice.setAllCaps(false);
            choice.setTextSize(11); choice.setTextColor(Color.WHITE);
            choice.setBackground(panel(shade,shade));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,dp(48),1f);
            cp.setMargins(dp(3),0,dp(3),0); colors.addView(choice,cp);
            choice.setOnClickListener(v->{prefs.edit().putInt(KEY_ACCENT,shade).apply();buildScreen();});
        }
        body.addView(colors);
        section(body,"ДАННЫЕ");
        body.addView(card("Расписания и история хранятся локально на устройстве."));
        setContentView(createShell(scroll,"settings"));
    }

    private int accentColor() {
        return getSharedPreferences(PREFS,MODE_PRIVATE).getInt(KEY_ACCENT,Color.rgb(255,45,65));
    }

    private android.graphics.drawable.GradientDrawable panel(int fill,int stroke) {
        android.graphics.drawable.GradientDrawable shape=new android.graphics.drawable.GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(18));
        shape.setStroke(dp(1),stroke);
        return shape;
    }
    private void handleIncoming(Intent intent) {
        if(intent==null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        // Incoming shares must open the timetable editor before OCR touches its controls.
        if(!"schedule".equals(activeTab)) { activeTab="schedule"; buildScreen(); }
        Uri uri=intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if(uri==null && intent.getClipData()!=null && intent.getClipData().getItemCount()>0) {
            uri=intent.getClipData().getItemAt(0).getUri();
        }
        processImage(uri);
    }

    private void chooseScheduleImage() {
        Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("image/*");
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(picker,REQUEST_PICK_SCHEDULE_IMAGE);
        } catch(Exception e) {
            Toast.makeText(this,"Не удалось открыть галерею",Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data) {
        super.onActivityResult(requestCode,resultCode,data);
        if(requestCode==REQUEST_PICK_SCHEDULE_IMAGE && resultCode==RESULT_OK && data!=null) {
            Uri uri=data.getData();
            if(uri!=null) processImage(uri);
            else ocrStatus.setText("Не удалось получить выбранное фото.");
        }
    }

    private void processImage(Uri uri) {
        if(uri==null) { ocrStatus.setText("Не удалось получить фото. Выбери изображение ещё раз."); return; }
        final Uri imageUri=uri;
        scheduleDate=null;
        if(dateButton!=null) {
            dateButton.setText("Определяю дату…");
            dateButton.setEnabled(false);
        }
        final int requestId=++ocrRequestId;
        if(ocrTask!=null) ocrTask.cancel(true);
        editor.setText("");
        ocrResult.setText("Распознаю новое фото…");
        ocrStatus.setText("Подготавливаю фото и запускаю распознавание…");
        ocrTask=worker.submit(() -> {
            Bitmap bitmap=null;
            try {
                bitmap=loadBitmap(imageUri);
                TessBaseAPI tess=new TessBaseAPI();
                File dataDir=new File(getFilesDir(),"tesseract");
                File tessdata=new File(dataDir,"tessdata");
                if(!tessdata.exists() && !tessdata.mkdirs()) throw new Exception("Не удалось подготовить OCR");
                copyAsset("tessdata/rus.traineddata",new File(tessdata,"rus.traineddata"));

                String all;
                String day;
                String dateIso;
                List<String> selected;
                boolean ready=false;
                try {
                    if(!tess.init(dataDir.getAbsolutePath(),"rus")) throw new Exception("Не удалось запустить русскую OCR-модель");
                    ready=true;
                    tess.setImage(bitmap);
                    all=tess.getUTF8Text();
                    day=detectDay(all);
                    dateIso=detectScheduleDate(all,day);
                    String dateDay=dayForDate(dateIso);
                    if(dateDay!=null) day=dateDay;
                    selected=extract9A(bitmap,readWords(tess),dataDir,day);
                } finally {
                    if(ready) tess.end();
                }

                // A sparse-text pass can recover short class headers hidden by table borders.
                if(selected.isEmpty()) {
                    TessBaseAPI sparse=new TessBaseAPI();
                    boolean sparseReady=false;
                    try {
                        if(sparse.init(dataDir.getAbsolutePath(),"rus")) {
                            sparseReady=true;
                            sparse.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT);
                            sparse.setImage(bitmap);
                            String sparseText=sparse.getUTF8Text();
                            String sparseDay=day==null?detectDay(sparseText):day;
                            if(dateIso==null) {
                                dateIso=detectScheduleDate(sparseText,sparseDay);
                                String dateDay=dayForDate(dateIso);
                                if(dateDay!=null) sparseDay=dateDay;
                            }
                            List<String> alternate=extract9A(bitmap,readWords(sparse),dataDir,sparseDay);
                            if(!alternate.isEmpty()) selected=alternate;
                            if((all==null || all.trim().isEmpty()) && sparseText!=null) all=sparseText;
                        }
                    } finally {
                        if(sparseReady) sparse.end();
                    }
                }

                final String finalText=all;
                final List<String> finalSelection=selected;
                final String finalDate=dateIso;
                runOnUiThread(() -> {
                    if(requestId==ocrRequestId && !isFinishing()) showResult(finalText,finalSelection,finalDate);
                });
            } catch(Exception e) {
                runOnUiThread(() -> {
                    if(requestId==ocrRequestId && !isFinishing()) {
                        ocrStatus.setText(getString(R.string.ocr_error,e.getMessage()));
                        updateDateButton();
                        if(dateButton!=null) dateButton.setEnabled(true);
                    }
                });
            } finally {
                if(bitmap!=null && !bitmap.isRecycled()) bitmap.recycle();
            }
        });
    }

    private Bitmap loadBitmap(Uri uri) throws Exception {
        BitmapFactory.Options bounds=new BitmapFactory.Options();
        bounds.inJustDecodeBounds=true;
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            if(in==null) throw new Exception("Не удалось открыть фото");
            BitmapFactory.decodeStream(in,null,bounds);
        }
        if(bounds.outWidth<=0 || bounds.outHeight<=0) throw new Exception("Файл не является изображением");
        int sample=1;
        while(Math.max(bounds.outWidth,bounds.outHeight)/sample>2600) sample*=2;
        BitmapFactory.Options options=new BitmapFactory.Options();
        options.inSampleSize=sample;
        Bitmap bitmap;
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            if(in==null) throw new Exception("Не удалось открыть фото");
            bitmap=BitmapFactory.decodeStream(in,null,options);
        }
        if(bitmap==null) throw new Exception("Не удалось декодировать фото");

        int orientation=ExifInterface.ORIENTATION_NORMAL;
        try(InputStream in=getContentResolver().openInputStream(uri)) {
            if(in!=null) orientation=new ExifInterface(in).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,ExifInterface.ORIENTATION_NORMAL);
        }
        Matrix matrix=new Matrix();
        if(orientation==ExifInterface.ORIENTATION_ROTATE_90) matrix.postRotate(90f);
        else if(orientation==ExifInterface.ORIENTATION_ROTATE_180) matrix.postRotate(180f);
        else if(orientation==ExifInterface.ORIENTATION_ROTATE_270) matrix.postRotate(270f);
        if(matrix.isIdentity()) return bitmap;
        Bitmap rotated=Bitmap.createBitmap(bitmap,0,0,bitmap.getWidth(),bitmap.getHeight(),matrix,true);
        if(rotated!=bitmap) bitmap.recycle();
        return rotated;
    }

    private List<Word> readWords(TessBaseAPI tess) {
        List<Word> words=new ArrayList<>();
        ResultIterator it=tess.getResultIterator();
        if(it==null) return words;
        try {
            it.begin();
            do {
                String word=it.getUTF8Text(TessBaseAPI.PageIteratorLevel.RIL_WORD);
                Rect box=it.getBoundingRect(TessBaseAPI.PageIteratorLevel.RIL_WORD);
                if(word!=null && box!=null) words.add(new Word(word.trim(),new Rect(box)));
            } while(it.next(TessBaseAPI.PageIteratorLevel.RIL_WORD));
        } finally {
            it.delete();
        }
        return words;
    }

    private void copyAsset(String name,File target) throws Exception {
        try(InputStream in=getAssets().open(name)) {
            int assetSize=in.available();
            if(target.exists() && target.length()==assetSize) return;
            File parent=target.getParentFile();
            if(parent!=null && !parent.exists() && !parent.mkdirs()) throw new Exception("Не удалось создать папку OCR");
            try(FileOutputStream out=new FileOutputStream(target)) {
                byte[] buf=new byte[8192]; int n;
                while((n=in.read(buf))>0) out.write(buf,0,n);
                out.flush();
            }
            if(target.length()!=assetSize) throw new Exception("Русская OCR-модель скопировалась не полностью");
        }
    }
    private void showResult(String all,List<String> selected,String dateIso) {
        scheduleDate=dateIso;
        updateDateButton();
        if(dateButton!=null) dateButton.setEnabled(true);
        if(selected.isEmpty()) {
            ocrStatus.setText("Не удалось надёжно найти столбец 9А. Ничего не сохранено.");
            ocrResult.setText(all==null || all.trim().isEmpty() ? "На фото не найден текст." : all);
        } else {
            boolean needsCorrection=false;
            for(String row:selected) {
                String[] p=row.split("\\|",-1);
                if(p.length!=5 || "?".equals(p[0]) || p[1].trim().isEmpty() || p[2].trim().isEmpty()) {
                    needsCorrection=true; break;
                }
            }
            String dateLabel=formatDateForUi(dateIso);
            ocrStatus.setText(needsCorrection
                    ? "Найден столбец 9А · "+dateLabel+". Исправь день и пустое время, затем сохрани."
                    : "Найден столбец 9А · "+dateLabel+". Сверь время со своей сменой и проверь предметы.");
            ocrResult.setText(getString(R.string.ocr_result_format,getString(R.string.ocr_recognized_title),String.join("\n",selected)));
            editor.setText(String.join("\n",selected));
        }
    }

    private void updateDateButton() {
        if(dateButton!=null) dateButton.setText(scheduleDate==null
                ? "Выбрать дату расписания" : "Дата: "+formatDateForUi(scheduleDate));
    }

    private void chooseScheduleDate() {
        Calendar initial=Calendar.getInstance();
        if(scheduleDate!=null) {
            try {
                String[] parts=scheduleDate.split("-");
                initial.set(Integer.parseInt(parts[0]),Integer.parseInt(parts[1])-1,Integer.parseInt(parts[2]));
            } catch(Exception ignored) { }
        }
        DatePickerDialog dialog=new DatePickerDialog(this,(view,year,month,dayOfMonth) -> {
            Calendar chosen=Calendar.getInstance();
            chosen.clear();
            chosen.set(year,month,dayOfMonth);
            scheduleDate=isoDate(chosen);
            updateDateButton();
        },initial.get(Calendar.YEAR),initial.get(Calendar.MONTH),initial.get(Calendar.DAY_OF_MONTH));
        Calendar today=Calendar.getInstance();
        today.set(Calendar.HOUR_OF_DAY,0);
        today.set(Calendar.MINUTE,0);
        today.set(Calendar.SECOND,0);
        today.set(Calendar.MILLISECOND,0);
        dialog.getDatePicker().setMinDate(today.getTimeInMillis());
        dialog.show();
    }

    private String detectScheduleDate(String text,String day) {
        return ScheduleDateUtils.detectScheduleDate(text,day,Calendar.getInstance());
    }

    private String isoDate(Calendar date) {
        return ScheduleDateUtils.isoDate(date);
    }

    private String dayName(Calendar date) {
        return ScheduleDateUtils.dayName(date);
    }

    private String dayForDate(String iso) {
        if(iso==null || !iso.matches("\\d{4}-\\d{2}-\\d{2}")) return null;
        try {
            String[] p=iso.split("-");
            Calendar date=Calendar.getInstance();
            date.clear();
            date.set(Integer.parseInt(p[0]),Integer.parseInt(p[1])-1,Integer.parseInt(p[2]));
            if(date.get(Calendar.MONTH)!=Integer.parseInt(p[1])-1 || date.get(Calendar.DAY_OF_MONTH)!=Integer.parseInt(p[2])) return null;
            return dayName(date);
        } catch(Exception ignored) { return null; }
    }

    private String formatDateForUi(String iso) {
        if(iso==null) return "дата не определена";
        try {
            String[] p=iso.split("-");
            return String.format(Locale.US,"%02d.%02d.%04d",
                    Integer.parseInt(p[2]),Integer.parseInt(p[1]),Integer.parseInt(p[0]));
        } catch(Exception ignored) { return iso; }
    }

    private List<OLine> makeLines(List<Word> words) {
        Collections.sort(words,Comparator.comparingDouble(Word::y).thenComparingDouble(Word::x));
        List<OLine> lines=new ArrayList<>();
        for(Word w:words){
            OLine found=null;
            for(int i=lines.size()-1;i>=0;i--){
                OLine l=lines.get(i);
                if(Math.abs(l.y-w.y())<Math.max(12,w.box.height()*0.55f)){found=l;break;}
                if(w.y()-l.y>35) break;
            }
            if(found==null){found=new OLine();found.y=w.y();lines.add(found);}
            found.words.add(w); found.y=(float)found.words.stream().mapToDouble(Word::y).average().orElse(found.y);
        }
        for(OLine l:lines) Collections.sort(l.words,Comparator.comparingDouble(Word::x));
        Collections.sort(lines,Comparator.comparingDouble(l->l.y));
        return lines;
    }
    private String norm(String s){return s.toUpperCase(new Locale("ru")).replace('А','A').replace('Б','B').replace('В','B').replace('Г','G').replaceAll("[^0-9A-ZА-Я]","");}
    private boolean isNineToken(String value){return "9".equals(value) || "З".equals(value);}
    private String detectDay(String text) {
        if(text==null) return null;
        String s=text.toLowerCase(new Locale("ru"));
        if(s.contains("понедельник")) return "Пн";
        if(s.contains("вторник")) return "Вт";
        if(s.contains("среда") || s.contains("среду")) return "Ср";
        if(s.contains("четверг")) return "Чт";
        if(s.contains("пятница") || s.contains("пятницу")) return "Пт";
        if(s.contains("суббота") || s.contains("субботу")) return "Сб";
        if(s.contains("воскресенье")) return "Вс";
        String[] shortDays={"пн","вт","ср","чт","пт","сб","вс"};
        String[] canonical={"Пн","Вт","Ср","Чт","Пт","Сб","Вс"};
        for(int i=0;i<shortDays.length;i++) {
            if(Pattern.compile("(?iu)(?<![\\p{L}])"+shortDays[i]+"(?![\\p{L}])").matcher(s).find()) return canonical[i];
        }
        return null;
    }

    private boolean darkPixel(Bitmap bitmap,int x,int y) {
        int color=bitmap.getPixel(x,y);
        int gray=(Color.red(color)*299+Color.green(color)*587+Color.blue(color)*114)/1000;
        return gray<200;
    }

    private int findVerticalGridLine(Bitmap bitmap,int center,int direction,int top,int height) {
        // A real table edge forms a long continuous vertical stroke. Text glyphs
        // may add many scattered dark pixels, but their vertical runs stay short.
        final int minimumRun=18;
        int limit=Math.min(170, direction<0 ? center-2 : bitmap.getWidth()-center-3);
        int bottom=Math.min(bitmap.getHeight(),top+height);
        for(int distance=1;distance<=limit;distance++) {
            int x=center+direction*distance;
            int run=0, longest=0, whiteGap=0;
            for(int y=top;y<bottom;y++) {
                if(darkPixel(bitmap,x,y)) {
                    run++;
                    whiteGap=0;
                    if(run>longest) longest=run;
                } else {
                    whiteGap++;
                    if(whiteGap>1) {
                        run=0;
                        whiteGap=0;
                    }
                }
            }
            if(longest>=minimumRun) return x;
        }
        return -1;
    }

    private List<Integer> findHorizontalGridLines(Bitmap bitmap,int left,int right,int top,int maxHeight) {
        List<Integer> lines=new ArrayList<>();
        int threshold=(int)((right-left-4)*0.52f);
        boolean inRun=false;
        int runStart=0,runEnd=0;
        int bottom=Math.min(bitmap.getHeight()-1,top+maxHeight);
        for(int y=top;y<=bottom;y++) {
            int count=0;
            for(int x=left+2;x<right-2;x++) if(darkPixel(bitmap,x,y)) count++;
            if(count>=threshold) {
                if(!inRun) runStart=y;
                runEnd=y;
                inRun=true;
            } else if(inRun) {
                lines.add((runStart+runEnd)/2);
                inRun=false;
            }
        }
        if(inRun) lines.add((runStart+runEnd)/2);
        return lines;
    }

    private List<String> extract9A(Bitmap bitmap,List<Word> words,File dataDir,String day) throws Exception {
        if(day==null) day="?"; // День можно указать вручную после распознавания
        List<OLine> lines=makeLines(words);
        OLine header=null;
        Word target=null;
        for(OLine line:lines) {
            for(int i=0;i<line.words.size();i++) {
                Word w=line.words.get(i);
                String n=norm(w.text);
                if(n.equals("9A")) {
                    header=line; target=w; break;
                }
                if(isNineToken(n) && i+1<line.words.size() && norm(line.words.get(i+1).text).equals("A")) {
                    Word next=line.words.get(i+1);
                    Rect combined=new Rect(w.box);
                    combined.union(next.box);
                    header=line; target=new Word("9A",combined); break;
                }
            }
            if(target!=null) break;
        }
        // OCR sometimes places the digit and Cyrillic/Latin letter on separate lines.
        if(target==null) {
            List<Word> allWords=new ArrayList<>();
            for(OLine line:lines) allWords.addAll(line.words);
            for(Word digit:allWords) {
                if(!isNineToken(norm(digit.text))) continue;
                Word nearest=null;
                float best=Float.MAX_VALUE;
                for(Word letter:allWords) {
                    if(letter==digit || !norm(letter.text).equals("A")) continue;
                    float dx=Math.abs(letter.x()-digit.x());
                    float dy=Math.abs(letter.y()-digit.y());
                    if(dy<=Math.max(45, digit.box.height()*2.5f) && dx<=Math.max(65, digit.box.width()*4f)) {
                        float score=dy*1.5f+dx;
                        if(score<best) { best=score; nearest=letter; }
                    }
                }
                if(nearest!=null) {
                    Rect combined=new Rect(digit.box);
                    combined.union(nearest.box);
                    target=new Word("9A",combined);
                    for(OLine line:lines) if(line.words.contains(digit) || line.words.contains(nearest)) { header=line; break; }
                    break;
                }
            }
        }
        // If OCR misses the 9A label, locate the neighboring 9B header and
        // take the immediately preceding table column. This avoids mistaking 11A for 9A.
        if(target==null) {
            for(OLine line:lines) {
                for(int i=0;i<line.words.size();i++) {
                    Word label=line.words.get(i);
                    String n=norm(label.text);
                    Rect labelBox=new Rect(label.box);
                    boolean is9B="9B".equals(n);
                    if(!is9B && "9".equals(n) && i+1<line.words.size()
                            && "B".equals(norm(line.words.get(i+1).text))) {
                        labelBox.union(line.words.get(i+1).box);
                        is9B=true;
                    }
                    if(!is9B) continue;

                    int labelCenter=Math.round(labelBox.exactCenterX());
                    int headerTop=Math.min(bitmap.getHeight()-2,labelBox.bottom+4);
                    int headerScan=Math.min(260,bitmap.getHeight()-headerTop-1);
                    if(headerScan<20) continue;

                    int nineBLeft=findVerticalGridLine(bitmap,labelCenter,-1,headerTop,headerScan);
                    int nineBRight=findVerticalGridLine(bitmap,labelCenter,1,headerTop,headerScan);
                    if(nineBLeft<0 || nineBRight<0 || nineBRight-nineBLeft<45) continue;
                    int nineALeft=findVerticalGridLine(bitmap,nineBLeft-2,-1,headerTop,headerScan);
                    if(nineALeft<0 || nineBLeft-nineALeft<45) continue;

                    Rect adjacent=new Rect(nineALeft,labelBox.top,nineBLeft,labelBox.bottom);
                    target=new Word("9A",adjacent);
                    header=line;
                    break;
                }
                if(target!=null) break;
            }
        }
        if(header==null || target==null) return Collections.emptyList();

        int center=Math.round(target.x());
        // Find vertical edges below the header text, where letters cannot look
        // like table borders. Faint anti-aliased lines are accepted by darkPixel().
        int verticalTop=Math.min(bitmap.getHeight()-2,target.box.bottom+2);
        int verticalHeight=Math.min(360,bitmap.getHeight()-verticalTop-1);
        int left=findVerticalGridLine(bitmap,center,-1,verticalTop,verticalHeight);
        int right=findVerticalGridLine(bitmap,center,1,verticalTop,verticalHeight);
        // Never guess a narrow column when its actual borders were not found.
        if(left<0 || right<0 || right-left<70 || right>bitmap.getWidth())
            return Collections.emptyList();

        // Start above the 9A label so the header's lower rule is included.
        int horizontalTop=Math.max(0,target.box.top-20);
        List<Integer> allBorders=findHorizontalGridLines(bitmap,left,right,horizontalTop,
                Math.min(900,bitmap.getHeight()-horizontalTop-1));
        int firstBoundary=-1;
        int closestGap=Integer.MAX_VALUE;
        for(int i=0;i<allBorders.size();i++) {
            int gap=allBorders.get(i)-target.box.bottom;
            // The header's bottom rule is close to the OCR label's lower edge.
            // A later row line is deliberately rejected to prevent lesson shifts.
            if(gap>=-10 && gap<=18 && Math.abs(gap)<closestGap) {
                closestGap=Math.abs(gap);
                firstBoundary=i;
            }
        }
        if(firstBoundary<0) return Collections.emptyList();
        List<Integer> borders=new ArrayList<>(allBorders.subList(firstBoundary,allBorders.size()));
        if(borders.size()<2) return Collections.emptyList();

        TessBaseAPI cellOcr=new TessBaseAPI();
        if(!cellOcr.init(dataDir.getAbsolutePath(),"rus")) return Collections.emptyList();
        cellOcr.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_LINE);
        List<String> output=new ArrayList<>();
        try {
            int rows=Math.min(13,borders.size()-1);
            for(int i=0;i<rows;i++) {
                int rowNumber="Пн".equals(day) ? i : i+1;
                String lessonStart=null, lessonEnd=null;
                if("Пн".equals(day) && rowNumber<MON_START.length) {
                    lessonStart=MON_START[rowNumber]; lessonEnd=MON_END[rowNumber];
                } else if(("Вт".equals(day) || "Ср".equals(day) || "Чт".equals(day) || "Пт".equals(day))
                        && rowNumber<START.length) {
                    lessonStart=START[rowNumber]; lessonEnd=END[rowNumber];
                }
                int y1=borders.get(i), y2=borders.get(i+1);
                int cropLeft=left+2, cropTop=y1+2;
                int cropWidth=right-left-4, cropHeight=y2-y1-4;
                if(cropWidth<20 || cropHeight<8) continue;
                Bitmap crop=Bitmap.createBitmap(bitmap,cropLeft,cropTop,cropWidth,cropHeight);
                Bitmap scaled=Bitmap.createScaledBitmap(crop,cropWidth*5,cropHeight*5,true);
                crop.recycle();

                String lineText;
                String sparseText;
                int lineConfidence;
                int sparseConfidence;
                try {
                    cellOcr.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_LINE);
                    cellOcr.setImage(scaled);
                    lineText=cellOcr.getUTF8Text();
                    lineConfidence=cellOcr.meanConfidence();

                    // A second segmentation mode helps with wrapped room numbers
                    // and cells whose text is not perfectly centered.
                    cellOcr.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SPARSE_TEXT);
                    cellOcr.setImage(scaled);
                    sparseText=cellOcr.getUTF8Text();
                    sparseConfidence=cellOcr.meanConfidence();
                } finally {
                    scaled.recycle();
                }

                ScheduleOcrParser.Cell parsed=ScheduleOcrParser.chooseBetter(
                        lineText,lineConfidence,sparseText,sparseConfidence);
                if(parsed==null) continue;
                output.add(day+"|"+(lessonStart==null?"":lessonStart)+"|"+(lessonEnd==null?"":lessonEnd)
                        +"|"+parsed.subject+"|"+parsed.room);
            }
        } finally {
            cellOcr.end();
        }
        return output;
    }
    private void saveSchedule() {
        String value=editor.getText().toString().trim();
        String error=ScheduleValidator.validate(value);
        if(error!=null) { Toast.makeText(this,error,Toast.LENGTH_LONG).show(); return; }

        String[] rows=value.split("\\r?\\n");
        String scheduleDay=null;
        for(String row:rows) {
            if(row.trim().isEmpty()) continue;
            String rowDay=ScheduleValidator.canonicalDay(row.split("\\|",-1)[0]);
            if(scheduleDay==null) scheduleDay=rowDay;
            else if(!scheduleDay.equals(rowDay)) {
                Toast.makeText(this,"В одной фотографии должно быть расписание только на один день.",Toast.LENGTH_LONG).show();
                return;
            }
        }

        if(scheduleDate==null) scheduleDate=detectScheduleDate("",scheduleDay);
        String expectedDay=dayForDate(scheduleDate);
        if(scheduleDate==null || expectedDay==null) {
            Toast.makeText(this,"Не удалось определить дату. Отправь фото с датой или днём недели ещё раз.",Toast.LENGTH_LONG).show();
            return;
        }
        if(scheduleDate.compareTo(isoDate(Calendar.getInstance()))<0) {
            Toast.makeText(this,"Дата расписания уже прошла. Отправь актуальное фото.",Toast.LENGTH_LONG).show();
            return;
        }
        if(!expectedDay.equals(scheduleDay)) {
            Toast.makeText(this,"День в строках не совпадает с датой "+formatDateForUi(scheduleDate)+". Исправь день.",Toast.LENGTH_LONG).show();
            return;
        }

        android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        rememberCurrentSchedule(prefs,value,scheduleDate);
        if(!prefs.edit().putString(KEY,value).putString(KEY_DATE,scheduleDate).commit()) {
            Toast.makeText(this,"Не удалось сохранить расписание",Toast.LENGTH_LONG).show(); return;
        }
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        int[] ids=manager.getAppWidgetIds(new ComponentName(this,ScheduleWidgetProvider.class));
        for(int id:ids) manager.updateAppWidget(id,ScheduleWidgetProvider.buildViews(this,manager,id));
        if(!prefs.getBoolean(KEY_NOTIFICATIONS,true)) { ScheduleWidgetProvider.scheduleNotifications(this,"",null); }
        else if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},REQUEST_POST_NOTIFICATIONS);
        } else {
            ScheduleWidgetProvider.scheduleNotifications(this,value,scheduleDate);
        }
        Toast.makeText(this,"Расписание на "+formatDateForUi(scheduleDate)+" сохранено",Toast.LENGTH_SHORT).show();
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults);
        if(requestCode==REQUEST_POST_NOTIFICATIONS) {
            if(grantResults.length>0 && grantResults[0]==PackageManager.PERMISSION_GRANTED) {
                android.content.SharedPreferences prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
                if(prefs.getBoolean(KEY_NOTIFICATIONS,true)) ScheduleWidgetProvider.scheduleNotifications(this,prefs.getString(KEY,""),prefs.getString(KEY_DATE,null));
                Toast.makeText(this,"Напоминания за 5 минут включены",Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this,"Без разрешения Android уведомления показываться не будут",Toast.LENGTH_LONG).show();
            }
        }
    }
    @Override protected void onDestroy() { ocrRequestId++; worker.shutdownNow(); super.onDestroy(); }
    private int dp(int value) { return (int)(value*getResources().getDisplayMetrics().density+0.5f); }
}
