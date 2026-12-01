package ru.schoolwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Rect;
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
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String PREFS="schedule_prefs", KEY="schedule";
    private static final String SAMPLE="Ср|08:50|09:30|Английский язык|25\nСр|09:45|10:25|География|23\nСр|10:40|11:20|Литература|26\nСр|11:35|12:15|Биология|12\nСр|12:25|13:05|Алгебра|10";
    private static final String[] START={"","08:00","08:50","09:45","10:40","11:35","12:25"};
    private static final String[] END={"","08:40","09:30","10:25","11:20","12:15","13:05"};
    private EditText editor;
    private TextView ocrResult, ocrStatus;
    private TextRecognizer recognizer;

    private static class OcrLine {
        String value;
        float x, y;
        OcrLine(String value, Rect r) {
            this.value=value;
            this.x=(r.left+r.right)/2f;
            this.y=(r.top+r.bottom)/2f;
        }
    }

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
        TextView title=new TextView(this); title.setText("Расписание уроков — 9А");
        title.setTextSize(25); title.setTextColor(Color.rgb(30,30,30)); title.setTypeface(null,1); page.addView(title);
        TextView help=new TextView(this);
        help.setText("Отправь фотографию расписания через «Поделиться» → «Расписание». Приложение попробует найти столбец 9А. Перед сохранением проверь результат.");
        help.setTextSize(15); help.setTextColor(Color.DKGRAY); help.setPadding(0,dp(12),0,dp(12)); page.addView(help);
        ocrStatus=new TextView(this); ocrStatus.setText("Ожидаю фотографию расписания…");
        ocrStatus.setTextColor(Color.rgb(190,95,20)); page.addView(ocrStatus);
        ocrResult=new TextView(this); ocrResult.setText("Распознанные уроки появятся здесь.");
        ocrResult.setTextSize(14); ocrResult.setTextColor(Color.DKGRAY);
        ocrResult.setPadding(dp(12),dp(12),dp(12),dp(12)); ocrResult.setBackgroundColor(Color.WHITE);
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2); rp.topMargin=dp(8); page.addView(ocrResult,rp);
        TextView editTitle=new TextView(this); editTitle.setText("Проверь расписание перед сохранением");
        editTitle.setTextSize(18); editTitle.setTextColor(Color.BLACK); editTitle.setTypeface(null,1);
        editTitle.setPadding(0,dp(20),0,dp(6)); page.addView(editTitle);
        TextView format=new TextView(this); format.setText("Формат: День|Начало|Конец|Предмет|Кабинет");
        format.setTextSize(13); format.setTextColor(Color.DKGRAY); page.addView(format);
        editor=new EditText(this); editor.setGravity(Gravity.TOP|Gravity.START); editor.setMinLines(8);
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
            ocrStatus.setText("Распознаю фотографию и ищу столбец 9А…");
            InputImage image=InputImage.fromFilePath(this,uri);
            recognizer.process(image).addOnSuccessListener(this,this::showText)
                .addOnFailureListener(this,e -> ocrStatus.setText("Ошибка распознавания. Попробуй отправить оригинал фото."));
        } catch(IOException e) { ocrStatus.setText("Не удалось открыть фото. Попробуй поделиться им ещё раз."); }
    }
    private void showText(Text result) {
        List<OcrLine> lines=new ArrayList<>();
        StringBuilder all=new StringBuilder();
        for(Text.TextBlock block:result.getTextBlocks()) for(Text.Line line:block.getLines()) {
            if(all.length()>0) all.append('\n');
            all.append(line.getText());
            Rect box=line.getBoundingBox();
            if(box!=null) lines.add(new OcrLine(line.getText(),box));
        }
        List<String> selected=extractClass9A(lines);
        if(selected.isEmpty()) {
            ocrStatus.setText("Не получилось уверенно найти столбец 9А. Ниже показан весь распознанный текст — автоматом ничего не сохранено.");
            ocrResult.setText(all.length()==0 ? "На фото не найден текст." : all.toString());
        } else {
            StringBuilder preview=new StringBuilder("Найден столбец 9А:\n");
            for(String s:selected) preview.append(s).append('\n');
            ocrStatus.setText("Нашёл столбец 9А. Проверь уроки и нажми «Сохранить расписание».");
            ocrResult.setText(preview.toString());
            editor.setText(String.join("\n",selected));
        }
    }
    private List<String> extractClass9A(List<OcrLine> lines) {
        OcrLine header=null;
        for(OcrLine line:lines) {
            String compact=line.value.toUpperCase().replaceAll("\\s+","");
            if(compact.matches(".*9[АA].*") && compact.length()<=8) {
                if(header==null || line.y>header.y) header=line;
            }
        }
        if(header==null) return Collections.emptyList();

        List<Float> neighboringHeaders=new ArrayList<>();
        for(OcrLine line:lines) {
            String compact=line.value.toUpperCase().replaceAll("\\s+","");
            if(Math.abs(line.y-header.y)<45 && compact.matches(".*(8[А-ГA-Г]|9[Б-ГB-Г]).*"))
                neighboringHeaders.add(Math.abs(line.x-header.x));
        }
        float tolerance=45f;
        if(!neighboringHeaders.isEmpty()) {
            Collections.sort(neighboringHeaders);
            tolerance=Math.max(22f,Math.min(55f,neighboringHeaders.get(0)*0.48f));
        }

        List<OcrLine> rowLabels=new ArrayList<>();
        for(OcrLine line:lines) {
            if(line.y<=header.y || line.y>header.y+500 || line.x>=header.x-65) continue;
            String s=line.value.trim().replaceAll("[.)]$","");
            if(s.matches("[1-8]")) rowLabels.add(line);
        }
        Collections.sort(rowLabels,Comparator.comparingDouble(a->a.y));
        if(rowLabels.size()<4) return Collections.emptyList();

        List<Float> gaps=new ArrayList<>();
        for(int i=1;i<rowLabels.size();i++) gaps.add(rowLabels.get(i).y-rowLabels.get(i-1).y);
        Collections.sort(gaps);
        float rowGap=gaps.get(gaps.size()/2);
        List<String> output=new ArrayList<>();
        for(OcrLine row:rowLabels) {
            int number=Integer.parseInt(row.value.trim().replaceAll("[.)]$",""));
            if(number<1 || number>=START.length) continue;
            OcrLine cell=null;
            float best=Float.MAX_VALUE;
            for(OcrLine line:lines) {
                float dx=Math.abs(line.x-header.x), dy=Math.abs(line.y-row.y);
                if(dx<=tolerance && dy<rowGap*0.58f && dy<best) {
                    cell=line; best=dy;
                }
            }
            if(cell==null) continue;
            String raw=cell.value.trim();
            if(raw.matches("[-—–.]+")) continue;
            Matcher roomMatcher=Pattern.compile("(\\d{1,2})(?:\\s*/\\s*\\d{1,2})?\\s*$").matcher(raw);
            String room="-";
            if(roomMatcher.find()) {
                room=roomMatcher.group();
                raw=raw.substring(0,roomMatcher.start()).trim();
            }
            String subject=raw.replaceAll("[. ]+$","").trim();
            subject=subject.replaceAll("(?i)англ\\.?\\s*яз\\.?","Английский язык")
                .replaceAll("(?i)географ\\.?","География")
                .replaceAll("(?i)литерат\\.?","Литература")
                .replaceAll("(?i)биолог\\.?","Биология")
                .replaceAll("(?i)физ\\.?культ\\.?","Физкультура")
                .replaceAll("(?i)русск\\.?\\s*яз\\.?","Русский язык")
                .replaceAll("(?i)математ\\.?","Математика");
            if(subject.isEmpty()) continue;
            output.add("Ср|"+START[number]+"|"+END[number]+"|"+subject+"|"+room);
        }
        return output;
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
