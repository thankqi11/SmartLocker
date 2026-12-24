package vn.smartlocker.service;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AppTime {
    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("HH:mm · dd/MM/yyyy");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final ZoneId zone;

    public AppTime(@Value("${smartlocker.time-zone}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public LocalDateTime now() {
        return LocalDateTime.ofInstant(Instant.now().truncatedTo(ChronoUnit.MILLIS), ZoneOffset.UTC);
    }

    public LocalDate localDay(LocalDateTime utc) {
        return localDateTime(utc).toLocalDate();
    }

    public LocalDateTime localDateTime(LocalDateTime utc) {
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toLocalDateTime();
    }

    public long clockMillis() { return Instant.now().toEpochMilli(); }

    public long epochMillis(LocalDateTime utc) {
        return utc.toInstant(ZoneOffset.UTC).toEpochMilli();
    }

    public String clockDisplay() { return LocalDateTime.now(zone).format(CLOCK); }

    public String zoneName() { return zone.getId(); }

    public LocalDate today() { return LocalDate.now(zone); }

    public LocalDateTime nextMinute() {
        return now().atOffset(ZoneOffset.UTC).atZoneSameInstant(zone)
                .truncatedTo(ChronoUnit.MINUTES).plusMinutes(1).toLocalDateTime();
    }

    public LocalDateTime utc(LocalDateTime local) {
        return local.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    public String duration(int minutes) {
        int hours = minutes / 60;
        int remainder = minutes % 60;
        if (hours == 0) { return remainder + " phút"; }
        return remainder == 0 ? hours + " giờ" : hours + " giờ " + remainder + " phút";
    }

    public String display(LocalDateTime utc) {
        return utc == null ? "—" : localDateTime(utc).format(DISPLAY);
    }
}
