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

    @Test
    public void acceptsAllWeekdayAbbreviations() {
        assertEquals("Пн", ScheduleValidator.canonicalDay("пн"));
        assertEquals("Вт", ScheduleValidator.canonicalDay("вт"));
        assertEquals("Ср", ScheduleValidator.canonicalDay("ср"));
        assertEquals("Чт", ScheduleValidator.canonicalDay("чт"));
        assertEquals("Пт", ScheduleValidator.canonicalDay("пт"));
        assertEquals("Сб", ScheduleValidator.canonicalDay("сб"));
        assertEquals("Вс", ScheduleValidator.canonicalDay("вс"));
    }

    @Test
    public void allowsAnUnspecifiedRoom() {
        assertNull(ScheduleValidator.validate("Пн|08:00|08:30|Математика|"));
    }

    @Test
    public void rejectsMissingSubject() {
        assertTrue(ScheduleValidator.validate("Пн|08:00|08:30||21").contains("не указан предмет"));
    }

    @Test
    public void allowsSameTimeOnDifferentDays() {
        assertNull(ScheduleValidator.validate("Пн|08:00|08:30|Математика|21\\nВт|08:00|08:40|Физика|22"));
    }
}
