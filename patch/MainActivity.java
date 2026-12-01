package ru.schoolwidget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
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
import com.googlecode.tesseract.android.TessBaseAPI;
import com.googlecode.tesseract.android.ResultIterator;
import com.googlecode.tesseract.android.PageIteratorLevel;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    private static final String PREFS="schedule_prefs", KEY="schedule";
    private static final String SAMPLE="Ср|08:50|09:30|Английский язык|25\nСр|09:45|10:25|География|23\nСр|10:40|11:20|Литература|26\nСр|11:35|12:15|Биология|12\nСр|12:25|13:05|Алгебра|10";
    private static final String[] START={"","08:00","08:50","09:45","10:40","11:35","12:25"};
    private static final String[] END={"","08:40","09:30","10:25","11:20","12:15","13:05"};
    private EditText editor;
    private TextView ocrResult, ocrStatus;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();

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
        super.onCreate(state); buildScreen(); handleIncoming(getIntent());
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
        help.setText("Отправь фотографию расписания через «Поделиться» → «Расписание». Приложение распознаёт русский текст и попробует найти столбец 9А. Перед сохранением проверь результат.");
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
        ocrStatus.setText("Загружаю русскую OCR-модель…");
        worker.execute(() -> {
            try {
                Bitmap bitmap;
                try(InputStream in=getContentResolver().openInputStream(uri)){bitmap=BitmapFactory.decodeStream(in);}
                if(bitmap==null) throw new Exception("Не удалось открыть изображение");
                TessBaseAPI tess=new TessBaseAPI();
                File dataDir=new File(getFilesDir(),"tesseract");
                File tessdata=new File(dataDir,"tessdata");
                if(!tessdata.exists() && !tessdata.mkdirs()) throw new Exception("Не удалось подготовить OCR");
                copyAsset("tessdata/rus.traineddata",new File(tessdata,"rus.traineddata"));
                if(!tess.init(dataDir.getAbsolutePath(),"rus")) throw new Exception("Не удалось запустить русскую OCR-модель");
                tess.setImage(bitmap);
                String all=tess.getUTF8Text();
                List<Word> words=new ArrayList<>();
                ResultIterator it=tess.getResultIterator();
                if(it!=null){
                    it.begin();
                    do {
                        String word=it.getUTF8Text(PageIteratorLevel.RIL_WORD);
                        Rect box=it.getBoundingRect(PageIteratorLevel.RIL_WORD);
                        if(word!=null && box!=null) words.add(new Word(word.trim(),new Rect(box)));
                    } while(it.next(PageIteratorLevel.RIL_WORD));
                    it.delete();
                }
                tess.recycle(); bitmap.recycle();
                List<String> selected=extract9A(words);
                runOnUiThread(() -> showResult(all,selected));
            } catch(Exception e) {
                runOnUiThread(() -> ocrStatus.setText("Ошибка OCR: "+e.getMessage()));
            }
        });
    }
    private void copyAsset(String name,File target) throws Exception {
        if(target.exists() && target.length()>1000000) return;
        try(InputStream in=getAssets().open(name); FileOutputStream out=new FileOutputStream(target)){
            byte[] buf=new byte[8192]; int n; while((n=in.read(buf))>0) out.write(buf,0,n);
        }
    }
    private void showResult(String all,List<String> selected) {
        if(selected.isEmpty()) {
            ocrStatus.setText("Русский текст распознан, но столбец 9А не удалось определить надёжно. Ничего автоматически не сохранено.");
            ocrResult.setText(all==null || all.trim().isEmpty() ? "На фото не найден текст." : all);
        } else {
            ocrStatus.setText("Найден столбец 9А. Проверь уроки и нажми «Сохранить расписание».");
            ocrResult.setText("Найден столбец 9А:\n"+String.join("\n",selected));
            editor.setText(String.join("\n",selected));
        }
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
            found.words.add(w); found.y=found.words.stream().mapToDouble(Word::y).average().orElse(found.y);
        }
        for(OLine l:lines) Collections.sort(l.words,Comparator.comparingDouble(Word::x));
        Collections.sort(lines,Comparator.comparingDouble(l->l.y));
        return lines;
    }
    private String norm(String s){return s.toUpperCase(new Locale("ru")).replace('А','A').replace('Б','B').replace('В','B').replace('Г','G').replaceAll("[^0-9A-Z]","");}
    private List<String> extract9A(List<Word> words) {
        List<OLine> lines=makeLines(words);
        OLine header=null; Word target=null;
        for(OLine l:lines) for(Word w:l.words){
            String n=norm(w.text);
            if(n.equals("9A") || n.equals("9") && w.text.contains("А")) {header=l;target=w;break;}
        }
        if(header==null || target==null) return Collections.emptyList();
        float center=target.x(), left=Float.NEGATIVE_INFINITY,right=Float.POSITIVE_INFINITY;
        for(OLine l:lines) if(Math.abs(l.y-header.y)<Math.max(30,target.box.height()*1.8f)){
            for(Word w:l.words){
                String n=norm(w.text);
                if(w==target || !n.matches("[5-9][ABGD]")) continue;
                if(w.x()<center) left=Math.max(left,(w.x()+center)/2f);
                if(w.x()>center) right=Math.min(right,(w.x()+center)/2f);
            }
        }
        if(!Float.isFinite(left)) left=center-65;
        if(!Float.isFinite(right)) right=center+65;
        List<OLine> rowLines=new ArrayList<>();
        for(OLine l:lines){
            if(l.y<=header.y+10 || l.y>header.y+500) continue;
            boolean row=false;
            for(Word w:l.words) if(w.x()<left-5 && w.text.replaceAll("[.)]","").matches("[1-8]")) row=true;
            if(row) rowLines.add(l);
        }
        if(rowLines.size()<4) return Collections.emptyList();
        List<Float> gaps=new ArrayList<>();
        for(int i=1;i<rowLines.size();i++) gaps.add(rowLines.get(i).y-rowLines.get(i-1).y);
        Collections.sort(gaps); float gap=gaps.get(gaps.size()/2);
        List<String> result=new ArrayList<>();
        for(OLine row:rowLines){
            int number=0;
            for(Word w:row.words) if(w.x()<left-5 && w.text.replaceAll("[.)]","").matches("[1-8]")){number=Integer.parseInt(w.text.replaceAll("[.)]",""));break;}
            if(number<1 || number>=START.length) continue;
            StringBuilder cell=new StringBuilder();
            for(Word w:row.words) if(w.x()>=left && w.x()<=right){if(cell.length()>0)cell.append(' ');cell.append(w.text);}
            String raw=cell.toString().trim();
            if(raw.isEmpty() || raw.matches("[-—–.]+")) continue;
            Matcher room=Pattern.compile("(\\d{1,2})(?:/\\d{1,2})?$").matcher(raw.replaceAll("\\s+",""));
            String cabinet="-";
            String compact=raw.replaceAll("\\s+","");
            if(room.find()){cabinet=room.group(); raw=compact.substring(0,room.start());}
            raw=raw.replaceAll("[^\\p{L}.-]"," ").trim();
            if(raw.isEmpty()) continue;
            result.add("Ср|"+START[number]+"|"+END[number]+"|"+raw+"|"+cabinet);
        }
        return result;
    }
    private void saveSchedule() {
        String value=editor.getText().toString().trim();
        if(value.isEmpty()) { Toast.makeText(this,"Добавь хотя бы один урок",Toast.LENGTH_SHORT).show(); return; }
        getSharedPreferences(PREFS,MODE_PRIVATE).edit().putString(KEY,value).apply();
        AppWidgetManager manager=AppWidgetManager.getInstance(this);
        manager.updateAppWidget(new ComponentName(this,ScheduleWidgetProvider.class),ScheduleWidgetProvider.buildViews(this,manager));
        Toast.makeText(this,"Расписание сохранено",Toast.LENGTH_SHORT).show();
    }
    @Override protected void onDestroy() { worker.shutdown(); super.onDestroy(); }
    private int dp(int value) { return (int)(value*getResources().getDisplayMetrics().density+0.5f); }
}
