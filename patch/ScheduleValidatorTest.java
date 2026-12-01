package ru.schoolwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleValidatorTest {
    @Test
    public void acceptsValidLesson() {
        assertNull(ScheduleValidator.validate("Ср|08:00|08:40|Физика|21"));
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
    public void replacesOnlyTheUpdatedDay() {
        String oldValue = "Вт|08:00|08:40|Физика|21\nСр|08:00|08:40|Химия|12";
        String newValue = "Ср|08:50|09:30|Алгебра|10";
        assertEquals("Вт|08:00|08:40|Физика|21\nСр|08:50|09:30|Алгебра|10",
                ScheduleValidator.mergeByDay(oldValue, newValue));
    }
}
