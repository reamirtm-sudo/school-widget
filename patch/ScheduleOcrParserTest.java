package ru.schoolwidget;

import org.junit.Test;
import static org.junit.Assert.*;

public class ScheduleOcrParserTest {
    @Test
    public void readsPhysicalEducationWithoutRoom() {
        ScheduleOcrParser.Cell cell = ScheduleOcrParser.parseCell("Физ.культ.");
        assertNotNull(cell);
        assertEquals("Физкультура", cell.subject);
        assertEquals("-", cell.room);
    }

    @Test
    public void readsHistoryAndCabinet() {
        ScheduleOcrParser.Cell cell = ScheduleOcrParser.parseCell("История 36");
        assertNotNull(cell);
        assertEquals("История", cell.subject);
        assertEquals("36", cell.room);
    }

    @Test
    public void normalizesBackslashInSplitCabinetNumbers() {
        ScheduleOcrParser.Cell cell = ScheduleOcrParser.parseCell("Англ.яз.41\\44");
        assertNotNull(cell);
        assertEquals("Английский язык", cell.subject);
        assertEquals("41/44", cell.room);
    }

    @Test
    public void ignoresEmptyAndTinyOcrFragments() {
        assertNull(ScheduleOcrParser.parseCell("---"));
        assertNull(ScheduleOcrParser.parseCell("Ан"));
        assertNull(ScheduleOcrParser.parseCell("|"));
    }

    @Test
    public void choosesCandidateThatIncludesCabinetWhenSubjectsAgree() {
        ScheduleOcrParser.Cell cell = ScheduleOcrParser.chooseBetter(
                "История", 90, "История 36", 72);
        assertNotNull(cell);
        assertEquals("История", cell.subject);
        assertEquals("36", cell.room);
    }
}
