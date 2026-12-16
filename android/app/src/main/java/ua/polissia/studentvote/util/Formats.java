package ua.polissia.studentvote.util;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Форматування дат і назв статусів (чиста Java — покрито модульними тестами). */
public final class Formats {
    private static final ZoneId KYIV = ZoneId.of("Europe/Kyiv");
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(KYIV);

    private Formats() {
    }

    public static String dateTime(String iso) {
        if (iso == null || iso.isEmpty() || "null".equals(iso)) return "—";
        try {
            return DATE_TIME.format(Instant.parse(iso));
        } catch (Exception e) {
            return iso;
        }
    }

    public static String period(String startIso, String endIso) {
        return dateTime(startIso) + " – " + dateTime(endIso);
    }

    public static String phase(String phase) {
        switch (phase == null ? "" : phase) {
            case "ACTIVE": return "Триває";
            case "UPCOMING": return "Заплановано";
            case "FINISHED": return "Завершено";
            case "DRAFT": return "Чернетка";
            default: return phase;
        }
    }

    public static String provider(String p) {
        switch (p == null ? "" : p) {
            case "EMAIL": return "Університетська пошта";
            case "DIIA_DEMO": return "Дія (демо-імітація)";
            case "BANKID_DEMO": return "BankID (демо-імітація)";
            default: return p;
        }
    }

    public static String percent(double value) {
        return String.format(Locale.US, "%.1f %%", value).replace('.', ',');
    }

    /** Нормалізує код квитанції: верхній регістр, дефіси після кожних 4 символів. */
    public static String normalizeReceipt(String raw) {
        if (raw == null) return "";
        String clean = raw.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < clean.length(); i++) {
            if (i > 0 && i % 4 == 0) sb.append('-');
            sb.append(clean.charAt(i));
        }
        return sb.toString();
    }

    /** Попередня перевірка університетської пошти на клієнті (остаточна — на сервері). */
    public static boolean looksLikeEmail(String email) {
        return email != null && email.trim().matches("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    }
}
