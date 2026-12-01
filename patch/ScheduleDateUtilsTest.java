package ru.schoolwidget;

import org.junit.Test;
import java.util.Calendar;
import static org.junit.Assert.*;

public class ScheduleDateUtilsTest {
    private Calendar date(int year,int month,int day) {
        Calendar value=Calendar.getInstance();
        value.clear();
        value.set(year,month-1,day,0,0,0);
        return value;
    }

    @Test
    public void parsesNumericDateWithYear() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("Расписание 02.12.2026","Ср",date(2026,12,1)));
    }

    @Test
    public void parsesRussianMonthDate() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("Среда, 2 декабря 2026","Ср",date(2026,12,1)));
    }

    @Test
    public void rejectsDateThatConflictsWithWeekday() {
        assertNull(ScheduleDateUtils.detectScheduleDate("02.12.2026","Пн",date(2026,12,1)));
    }

    @Test
    public void rejectsImpossibleDate() {
        assertNull(ScheduleDateUtils.detectScheduleDate("31.02.2026",null,date(2026,2,1)));
    }

    @Test
    public void infersNextDateFromWeekday() {
        assertEquals("2026-12-03", ScheduleDateUtils.detectScheduleDate("", "Чт", date(2026,12,2)));
    }

    @Test
    public void doesNotShiftAFutureDateIntoAnotherYearToHideWeekdayMismatch() {
        assertNull(ScheduleDateUtils.detectScheduleDate("на 03.12", "Пт", date(2026,12,2)));
    }

    @Test
    public void skipsTimeLikeNumbersBeforeTheActualDate() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("Звонки 08.00, дата 02.12.2026","Ср",date(2026,12,1)));
    }

    @Test
    public void parsesIsoDate() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("2026-12-02","Ср",date(2026,12,1)));
    }

    @Test
    public void doesNotTreatAnUnlabelledDottedTimeAsADate() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("Звонки 09.12","Ср",date(2026,12,2)));
    }

    @Test
    public void parsesLabelledNumericDateWithoutYear() {
        assertEquals("2026-12-02", ScheduleDateUtils.detectScheduleDate("Дата: 02.12","Ср",date(2026,12,1)));
    }
}
