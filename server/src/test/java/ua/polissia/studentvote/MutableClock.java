package ua.polissia.studentvote;

import java.time.*;

/** Годинник для тестів: дозволяє «перемотати» час, щоб почати чи завершити голосування. */
public class MutableClock extends Clock {
    private Instant now = Instant.now();

    public void advance(Duration d) { now = now.plus(d); }
    @Override public ZoneId getZone() { return ZoneOffset.UTC; }
    @Override public Clock withZone(ZoneId zone) { return this; }
    @Override public Instant instant() { return now; }
}
