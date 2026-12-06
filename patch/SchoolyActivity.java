package ru.schoolwidget;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class SchoolyActivity extends Activity {
    private final int bg = Color.rgb(248,247,252);
    private final int ink = Color.rgb(39,36,52);
    private final int muted = Color.rgb(132,126,148);
    private final int purple = Color.rgb(145,119,205);
    private final int pale = Color.rgb(239,233,250);
    private LinearLayout root, content, nav;
    private String page = "Главная";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(bg);
        getWindow().setNavigationBarColor(Color.WHITE);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        buildShell();
        showPage("Главная");
    }

    private void buildShell() {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(bg);
        setContentView(root);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(18), dp(20), dp(26));
        scroll.addView(content);
        root.addView(scroll, new LinearLayout.LayoutParams(-1,0,1));

        nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setGravity(Gravity.CENTER);
        nav.setBackgroundColor(Color.WHITE);
        nav.setPadding(dp(5),dp(9),dp(5),dp(10));
        root.addView(nav,new LinearLayout.LayoutParams(-1,dp(66)));
        addNavItem("⌂","Главная");
        addNavItem("▦","Расписание");
        addNavItem("★","Оценки");
        addNavItem("✓","Задания");
        addNavItem("◷","Ещё");
    }

    private void addNavItem(String glyph,String label) {
        LinearLayout item=new LinearLayout(this);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setGravity(Gravity.CENTER);
        TextView icon=text(glyph,22,page.equals(label)?purple:muted,true);
        TextView name=text(label,10,page.equals(label)?purple:muted,page.equals(label));
        item.addView(icon);
        item.addView(name);
        item.setOnClickListener(v->showPage(label.equals("Ещё")?"Статистика":label));
        nav.addView(item,new LinearLayout.LayoutParams(0,-1,1));
    }

    private void showPage(String selected) {
        page=selected;
        content.removeAllViews();
        nav.removeAllViews();
        addNavItem("⌂","Главная"); addNavItem("▦","Расписание");
        addNavItem("★","Оценки"); addNavItem("✓","Задания"); addNavItem("◷","Ещё");
        if ("Главная".equals(selected)) home();
        else if ("Расписание".equals(selected)) timetable();
        else if ("Оценки".equals(selected)) grades();
        else if ("Задания".equals(selected)) tasks();
        else statistics();
    }

    private void home() {
        String date=new SimpleDateFormat("EEEE, d MMMM",new Locale("ru")).format(new Date());
        addText("SCHOOLY",12,purple,true,0,0);
        addText("Привет! 👋",29,ink,true,0,2);
        addText(cap(date),13,muted,false,0,2);
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView chip=text("9А  ·  Ульяновская область",12,purple,true);
        chip.setPadding(dp(12),dp(8),dp(12),dp(8)); chip.setBackground(round(pale,30));
        row.addView(chip); content.addView(row,params(0,dp(42),dp(0),dp(18),0,0));

        section("Следующий урок","ВТОРНИК · ДЕМО-ДАННЫЕ");
        LinearLayout next=card(purple);
        addTextTo(next,"08:50 – 09:30",13,Color.WHITE,true);
        addTextTo(next,"Алгебра",25,Color.WHITE,true);
        addTextTo(next,"Кабинет 214  ·  Учитель не указан",12,Color.rgb(242,237,250),false);
        TextView more=text("Открыть расписание  →",12,Color.WHITE,true);
        more.setPadding(0,dp(15),0,0); next.addView(more);
        content.addView(next,params(-1,-2,0,dp(18),0,0));

        section("На сегодня","2 задания");
        addTaskCard("Русский язык","Упражнение 126","Сегодня");
        addTaskCard("История","Подготовить краткий конспект","Завтра");

        section("Последние оценки","ДЕМО-ДАННЫЕ");
        LinearLayout gradesRow=new LinearLayout(this);
        gradesRow.setOrientation(LinearLayout.HORIZONTAL);
        gradeTile(gradesRow,"5","Алгебра"); gradeTile(gradesRow,"4","Русский"); gradeTile(gradesRow,"5","История");
        content.addView(gradesRow,params(-1,dp(94),0,dp(18),0,0));
        note("Это демонстрационный экран. Настоящие оценки и расписание появятся только после официального подключения источника данных.");
    }

    private void timetable() {
        header("Расписание","План уроков на неделю");
        String[] days={"Понедельник","Вторник","Среда","Четверг","Пятница"};
        String[][] subjects={{"Алгебра","Русский язык","История"},{"Алгебра","Геометрия","Английский язык","Биология"},{"Физика","Литература","География"},{"Русский язык","Алгебра","Химия"},{"История","Физкультура","Английский язык"}};
        String[] times={"08:00 – 08:40","08:50 – 09:30","09:45 – 10:25","10:40 – 11:20","11:35 – 12:15"};
        for(int d=0;d<days.length;d++) {
            section(days[d],d==1?"СЕГОДНЯ · ПРИМЕР":"ПРИМЕР");
            LinearLayout box=card(Color.WHITE);
            for(int i=0;i<subjects[d].length;i++) {
                if(i>0) line(box);
                LinearLayout r=new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
                TextView n=text(String.valueOf(i+1),13,purple,true); n.setGravity(Gravity.CENTER);
                n.setBackground(round(pale,12)); r.addView(n,new LinearLayout.LayoutParams(dp(34),dp(34)));
                LinearLayout labels=new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL); labels.setPadding(dp(12),0,0,0);
                labels.addView(text(subjects[d][i],15,ink,true));
                labels.addView(text(times[i%times.length]+"  ·  каб. —",11,muted,false));
                r.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
                box.addView(r,params(-1,dp(52),0,0,0,0));
            }
            content.addView(box,params(-1,-2,0,dp(14),0,0));
        }
        note("Расписание приведено для демонстрации и не соответствует реальному расписанию школы.");
    }

    private void grades() {
        header("Оценки","Успеваемость по предметам");
        LinearLayout summary=card(purple);
        addTextTo(summary,"СРЕДНИЙ БАЛЛ · ДЕМО",11,Color.rgb(241,235,250),true);
        addTextTo(summary,"4,6",34,Color.WHITE,true);
        addTextTo(summary,"Пример расчёта на вымышленных оценках",12,Color.WHITE,false);
        content.addView(summary,params(-1,-2,0,dp(18),0,0));
        String[][] data={{"Алгебра","5, 5, 4","4,7"},{"Русский язык","4, 5, 4","4,3"},{"История","5, 5","5,0"},{"Биология","4, 5","4,5"},{"Английский язык","5, 4, 5","4,7"},{"Физика","4, 4, 5","4,3"}};
        for(String[] item:data) {
            LinearLayout box=card(Color.WHITE); box.setOrientation(LinearLayout.HORIZONTAL); box.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout left=new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL);
            left.addView(text(item[0],15,ink,true)); left.addView(text("Оценки: "+item[1],11,muted,false));
            box.addView(left,new LinearLayout.LayoutParams(0,-2,1));
            TextView avg=text(item[2],17,purple,true); box.addView(avg);
            content.addView(box,params(-1,dp(67),0,dp(9),0,0));
        }
        note("Все оценки на этом экране вымышлены. Не используй их как реальные школьные результаты.");
    }

    private void tasks() {
        header("Задания","Домашняя работа и дедлайны");
        section("Сегодня","1 задание");
        addTaskCard("Русский язык","Упражнение 126","Сегодня · до 20:00");
        section("Завтра","1 задание");
        addTaskCard("История","Подготовить краткий конспект","Завтра");
        section("На неделе","1 задание");
        addTaskCard("Биология","Повторить параграф 18","Пятница");
        note("Пока это примеры. В следующих версиях добавим отметку выполнения, фильтры и напоминания.");
    }

    private void statistics() {
        header("Статистика","Обзор учебной недели");
        LinearLayout box=card(Color.WHITE);
        statRow(box,"Средний балл","4,6","пример");
        line(box); statRow(box,"Оценок за неделю","12","пример");
        line(box); statRow(box,"Заданий на сегодня","2","пример");
        line(box); statRow(box,"Выполнено заданий","8 из 10","пример");
        content.addView(box,params(-1,-2,0,dp(18),0,0));
        section("Быстрый доступ","РАЗДЕЛЫ");
        addAction("Расписание уроков","Смотреть учебную неделю","▦","Расписание");
        addAction("Мои оценки","Посмотреть оценки по предметам","★","Оценки");
        addAction("Домашние задания","Проверить сроки выполнения","✓","Задания");
        note("Цифры демонстрационные. Синхронизация с электронным журналом ещё не подключена.");
    }

    private void header(String title,String subtitle) {
        addText("SCHOOLY",12,purple,true,0,0);
        addText(title,29,ink,true,0,2);
        addText(subtitle,13,muted,false,0,4);
    }
    private void section(String title,String right) {
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        TextView a=text(title,18,ink,true); row.addView(a,new LinearLayout.LayoutParams(0,-2,1));
        row.addView(text(right,10,muted,true));
        content.addView(row,params(-1,dp(30),0,dp(9),0,dp(7)));
    }
    private void addTaskCard(String subject,String task,String due) {
        LinearLayout b=card(Color.WHITE); b.setOrientation(LinearLayout.HORIZONTAL); b.setGravity(Gravity.CENTER_VERTICAL);
        TextView check=text("○",22,purple,true); b.addView(check,new LinearLayout.LayoutParams(dp(34),-2));
        LinearLayout labels=new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(text(subject,14,ink,true)); labels.addView(text(task,12,muted,false));
        b.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        TextView date=text(due,10,purple,true); b.addView(date);
        content.addView(b,params(-1,dp(68),0,dp(8),0,0));
    }
    private void gradeTile(LinearLayout row,String grade,String subject) {
        LinearLayout b=card(Color.WHITE); b.setGravity(Gravity.CENTER); b.setOrientation(LinearLayout.VERTICAL);
        b.addView(text(grade,23,purple,true)); b.addView(text(subject,10,muted,false));
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-1,1); p.setMargins(0,0,dp(8),0); row.addView(b,p);
    }
    private void addAction(String title,String sub,String icon,String target) {
        LinearLayout b=card(Color.WHITE); b.setGravity(Gravity.CENTER_VERTICAL); b.setOrientation(LinearLayout.HORIZONTAL);
        TextView ic=text(icon,20,purple,true); ic.setGravity(Gravity.CENTER); ic.setBackground(round(pale,14));
        b.addView(ic,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout labels=new LinearLayout(this); labels.setOrientation(LinearLayout.VERTICAL); labels.setPadding(dp(12),0,0,0);
        labels.addView(text(title,14,ink,true)); labels.addView(text(sub,11,muted,false));
        b.addView(labels,new LinearLayout.LayoutParams(0,-2,1));
        b.addView(text("›",24,muted,false));
        b.setOnClickListener(v->showPage(target));
        content.addView(b,params(-1,dp(68),0,dp(8),0,0));
    }
    private void statRow(LinearLayout box,String label,String value,String tag) {
        LinearLayout r=new LinearLayout(this); r.setGravity(Gravity.CENTER_VERTICAL);
        r.addView(text(label,14,ink,false),new LinearLayout.LayoutParams(0,-2,1));
        r.addView(text(value,16,purple,true)); box.addView(r,params(-1,dp(53),0,0,0,0));
    }
    private void note(String message) {
        TextView t=text(message,11,muted,false); t.setPadding(dp(12),dp(12),dp(12),dp(12));
        t.setBackground(round(pale,14)); content.addView(t,params(-1,-2,0,dp(16),0,0));
    }
    private LinearLayout card(int color) {
        LinearLayout b=new LinearLayout(this); b.setOrientation(LinearLayout.VERTICAL);
        b.setPadding(dp(16),dp(15),dp(16),dp(15)); b.setBackground(round(color,20)); return b;
    }
    private void addTextTo(LinearLayout box,String s,int size,int color,boolean bold) {
        box.addView(text(s,size,color,bold),params(-1,-2,0,dp(3),0,0));
    }
    private void addText(String s,int size,int color,boolean bold,int top,int bottom) {
        content.addView(text(s,size,color,bold),params(-1,-2,0,dp(top),0,dp(bottom)));
    }
    private TextView text(String s,int size,int color,boolean bold) {
        TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD); return t;
    }
    private GradientDrawable round(int color,int radius) {
        GradientDrawable d=new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius)); return d;
    }
    private void line(LinearLayout box) {
        View v=new View(this); v.setBackgroundColor(Color.rgb(241,239,245));
        box.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));
    }
    private LinearLayout.LayoutParams params(int w,int h,int l,int t,int r,int b) {
        LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w,h); p.setMargins(l,t,r,b); return p;
    }
    private int dp(int v) { return (int)(v*getResources().getDisplayMetrics().density+0.5f); }
    private String cap(String s) { return s.isEmpty()?s:s.substring(0,1).toUpperCase(new Locale("ru"))+s.substring(1); }
}
