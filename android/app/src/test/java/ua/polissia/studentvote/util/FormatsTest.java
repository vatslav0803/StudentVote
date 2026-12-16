package ua.polissia.studentvote.util;

import org.junit.Test;

import static org.junit.Assert.*;

public class FormatsTest {
    @Test
    public void formatsInstantInKyivTime() {
        assertEquals("13.12.2026 20:00", Formats.dateTime("2026-12-13T18:00:00Z"));
        assertEquals("—", Formats.dateTime(null));
    }

    @Test
    public void translatesPhases() {
        assertEquals("Триває", Formats.phase("ACTIVE"));
        assertEquals("Завершено", Formats.phase("FINISHED"));
    }

    @Test
    public void normalizesReceipt() {
        assertEquals("ABCD-EFGH-JK23", Formats.normalizeReceipt(" abcd efgh-jk23 "));
    }

    @Test
    public void checksEmailFormat() {
        assertTrue(Formats.looksLikeEmail("student1@polissiauniver.edu.ua"));
        assertFalse(Formats.looksLikeEmail("student1@"));
        assertFalse(Formats.looksLikeEmail(""));
    }
}
