package ru.schoolwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleValidatorTest {
    @Test
    public void acceptsValidLesson() {
        assertNull(ScheduleValidator.validate("Ср|08:00|08:40|Физика|21"));
    }

    @Test
    public void acceptsFullAndShortWeekdayNames() {
        assertEquals("Ср", ScheduleValidator.canonicalDay("среда"));
        assertEquals("Пн", ScheduleValidator.canonicalDay("понедельник"));
        assertEquals("Пт", ScheduleValidator.canonicalDay("пт"));
    }

    @Test
    public void rejectsUnknownDayInsteadOfSavingQuestionMark() {
        assertTrue(ScheduleValidator.validate("?|08:00|08:40|Физика|21").contains("укажи день"));
    }

    @Test
    public void rejectsInvalidTimeRange() {
        assertTrue(ScheduleValidator.validate("Вт|09:00|08:40|Физика|21").contains("позже начала"));
    }

    @Test
    public void rejectsDuplicateLessonStartTimes() {
        assertTrue(ScheduleValidator.validate("Ср|08:00|08:40|Физика|21\nСр|08:00|08:40|Алгебра|10").contains("уже есть урок"));
    }

    @Test
    public void rejectsOverlappingLessons() {
        assertTrue(ScheduleValidator.validate("Ср|08:00|08:40|Физика|21\nСр|08:30|09:10|Алгебра|10").contains("пересекается"));
    }

    @Test
    public void acceptsLessonsThatTouchAtTheBell() {
        assertNull(ScheduleValidator.validate("Ср|08:00|08:40|Физика|21\nСр|08:40|09:10|Алгебра|10"));
    }
}
