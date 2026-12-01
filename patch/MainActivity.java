package ru.schoolwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.Text;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.TextRecognizer;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import java.io.IOException;

public class MainActivity extends Activity {
    private static final String PREFS="schedule_prefs", KEY="schedule";
    private static final String SAMPLE="Пн|08:30|09:10|История|55\nПн|09:20|10:00|Математика|3\nВт|08:30|09:10|Русский язык|12";
    private EditText editor;
    private TextView ocrResult, ocrStatus;
    private TextRecognizer recognizer;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        buildScreen();
        handleIncoming(getIntent());
    }
    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent); setIntent(intent); handleIncoming(intent);
    }
    private void buildScreen() {
        getWindow().getDecorView().setBackgroundColor(Color.rgb(245,246,248));
        ScrollView scroll=new ScrollView(this);
        LinearLayout page=new LinearLayout(this); page.setOrientation(1);
        page.setPadding(dp(20),dp(24),dp(20),dp(20)); scroll.addView(page);
        TextView title=new TextView(this); title.setText("Расписание уроков");
        title.setTextSize(25); title.setTextColor(Color.rgb(30,30,30)); title.setTypeface(null,1); page.addView(title);
        TextView help=new TextView(this);
        help.setText("Новое расписание: открой фото в школьном чате → «Поделиться» → «Расписание». Приложение распознает текст с фото.");
        help.setTextSize(15); help.setTextColor(Color.DKGRAY); help.setPadding(0,dp(12),0,dp(12)); page.addView(help);
        ocrStatus=new TextView(this); ocrStatus.setText("Ожидаю фотографию расписания…");
        ocrStatus.setTextColor(Color.rgb(190,95,20)); page.addView(ocrStatus);
        ocrResult=new TextView(this); ocrResult.setText("Распознанный текст появится здесь.");
        ocrResult.setTextSize(14); ocrResult.setTextColor(Color.DKGRAY);
        ocrResult.setPadding(dp(12),dp(12),dp(12),dp(12)); ocrResult.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.topMargin=dp(8); page.addView(ocrResult,rp);
        TextView editTitle=new TextView(this); editTitle.setText("Текущее расписание");
        editTitle.setTextSize(18); editTitle.setTextColor(Color.BLACK); editTitle.setTypeface(null,1);
        editTitle.setPadding(0,dp(20),0,dp(6)); page.addView(editTitle);
        TextView format=new TextView(this); format.setText("Формат: День|Начало|Конец|Предмет|Кабинет");
        format.setTextSize(13); format.setTextColor(Color.DKGRAY); page.addView(format);
        editor=new EditText(this); editor.setGravity(Gravity.TOP|Gravity.START); editor.setMinLines(9);
        editor.setTextSize(14); editor.setPadding(dp(12),dp(12),dp(12),dp(12)); editor.setBackgroundColor(Color.WHITE);
        editor.setText(getSharedPreferences(PREFS,MODE_PRIVATE).getString(KEY,SAMPLE));
        LinearLayout.LayoutParams ep=new LinearLayout.LayoutParams(-1,-2); ep.topMargin=dp(8); page.addView(editor,ep);
        Button save=new Button(this); save.setText("Сохранить расписание"); page.addView(save);
        save.setOnClickListener(v -> saveSchedule());
        setContentView(scroll);
    }
    private void handleIncoming(Intent intent) {
        if(intent==null || !Intent.ACTION_SEND.equals(intent.getAction())) return;
        Uri uri=intent.getParcelableExtra(Intent.EXTRA_STREAM);
        if(uri==null) { ocrStatus.setText("Не удалось получить фото. Отправь его ещё раз."); return; }
        try {
            ocrStatus.setText("Распознаю текст на фотографии…");
            InputImage image=InputImage.fromFilePath(this,uri);
            recognizer.process(image).addOnSuccessListener(this,this::showText)
                .addOnFailureListener(this,e -> ocrStatus.setText("Ошибка распознавания. Попробуй отправить оригинал фото."));
        } catch(IOException e) { ocrStatus.setText("Не удалось открыть фото. Попробуй поделиться им ещё раз."); }
    }
    private void showText(Text result) {
        StringBuilder out=new StringBuilder();
        for(Text.TextBlock block:result.getTextBlocks()) for(Text.Line line:block.getLines()) {
            if(out.length()>0) out.append('\n'); out.append(line.getText());
        }
        if(out.length()==0) { ocrStatus.setText("На фото не найден текст. Попробуй более чёткое изображение."); }
        else { ocrStatus.setText("Текст с фотографии распознан. Он показан ниже для проверки."); ocrResult.setText(out.toString()); }
    }
    private void saveSchedule() {
        String value=editor.getText().toString().trim();
        if(value.isEmpty()) { Toast.makeText(this,"Добавь хотя бы один урок",Toast.LENGTH_SHORT).show(); return; }
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(KEY,value).apply();
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        manager.updateAppWidget(new ComponentName(this,ScheduleWidgetProvider.class),ScheduleWidgetProvider.buildViews(this,manager));
        Toast.makeText(this,"Расписание сохранено",Toast.LENGTH_SHORT).show();
    }
    @Override protected void onDestroy() { if(recognizer!=null) recognizer.close(); super.onDestroy(); }
    private int dp(int value) { return (int)(value*getResources().getDisplayMetrics().density+0.5f); }
}
