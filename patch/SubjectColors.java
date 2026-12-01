package ru.schoolwidget;
import android.graphics.Color;
import java.util.Locale;
final class SubjectColors {
    private static final int[] PALETTE={0xFF00DCEB,0xFF9B7BFF,0xFFFFA45C,0xFF39C995,0xFFFF6B91,0xFFE7C75B,0xFF48BFD0,0xFF8A9BB8};
    private SubjectColors(){}
    static int forSubject(String subject){
        String s=subject==null?"":subject.toLowerCase(Locale.ROOT).replace('ё','е');
        if(s.contains("матем")||s.contains("алгебр")||s.contains("геометр"))return PALETTE[0];
        if(s.contains("русск")||s.contains("литерат")||s.contains("родн"))return PALETTE[4];
        if(s.contains("англ")||s.contains("немец")||s.contains("иностран"))return PALETTE[1];
        if(s.contains("истор")||s.contains("обществ")||s.contains("географ"))return PALETTE[2];
        if(s.contains("биолог")||s.contains("физкульт")||s.contains("эколог"))return PALETTE[3];
        if(s.contains("хими"))return PALETTE[6];
        if(s.contains("физик")||s.contains("информ")||s.contains("технолог"))return PALETTE[5];
        return PALETTE[Math.floorMod(s.hashCode(),PALETTE.length)];
    }
}