package com.hcms.fs.ms.data.file;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the values of one row. A bad value is reported and comes back as null. */
public class Row {

    private static final Pattern EMAIL = Pattern.compile("[^\\s@]+@[^\\s@]+\\.[^\\s@]+");
    private static final Pattern TIME =
            Pattern.compile("(?i)(?:TODAY([+-]\\d{1,4})?|(\\d{4}-\\d\\d-\\d\\d))[ T](\\d\\d:\\d\\d)");
    // Excel turns 2027-06 into the first day of that month, so a full date is fine too.
    private static final Pattern MONTH = Pattern.compile(
            "(?i)MONTH([+-]\\d{1,3})?|(20\\d\\d-\\d\\d)(?:-\\d\\d(?: \\d\\d:\\d\\d)?)?");

    private final String place;
    private final Map<String, String> values;
    private final Clock clock;
    private final List<String> problems;
    private boolean ok = true;

    /** @param place where to find it, such as "Row 5" */
    Row(String place, Map<String, String> values, Clock clock, List<String> problems) {
        this.place = place;
        this.values = values;
        this.clock = clock;
        this.problems = problems;
    }

    String place() {
        return place;
    }

    /** False once anything in this row was reported. */
    public boolean ok() {
        return ok;
    }

    public void problem(String message) {
        ok = false;
        problems.add(place + " " + message);
    }

    public void problem(String column, String message) {
        ok = false;
        problems.add(place + ", " + column + ": " + message);
    }

    String raw(String column) {
        return values.getOrDefault(column, "");
    }

    public boolean isBlank(String column) {
        return raw(column).isEmpty();
    }

    /** Blank is allowed and comes back as "". */
    public String optional(String column, int max) {
        String value = raw(column);
        if (value.length() > max) {
            problem(column, "must be " + max + " characters or less");
            return null;
        }
        return value;
    }

    public String text(String column, int max) {
        if (isBlank(column)) {
            problem(column, "must not be blank");
            return null;
        }
        return optional(column, max);
    }

    /** In small letters, because logins and records are matched by email. */
    public String email(String column) {
        String value = text(column, 50);
        if (value != null && !EMAIL.matcher(value).matches()) {
            problem(column, "is not an email address");
            return null;
        }
        return value == null ? null : value.toLowerCase();
    }

    public Integer integer(String column, int min, int max) {
        String value = text(column, 20);
        if (value == null) {
            return null;
        }
        try {
            int parsed = Integer.parseInt(value);
            if (parsed >= min && parsed <= max) {
                return parsed;
            }
        } catch (NumberFormatException e) {
            // Reported below.
        }
        problem(column, "must be a whole number from " + min + " to " + max);
        return null;
    }

    /** Reads rupees, such as 499.50, and returns paise. */
    public Long rupees(String column) {
        String value = text(column, 20);
        if (value == null) {
            return null;
        }
        try {
            long paise = new BigDecimal(value).movePointRight(2).longValueExact();
            if (paise >= 100 && paise <= 50_000_000) {
                return paise;
            }
        } catch (ArithmeticException | NumberFormatException e) {
            // Reported below.
        }
        problem(column, "must be rupees from 1 to 500000, such as 499.50");
        return null;
    }

    public Boolean yesOrNo(String column) {
        String value = text(column, 10);
        if (value == null) {
            return null;
        }
        switch (value.toLowerCase()) {
            case "yes", "true":
                return true;
            case "no", "false":
                return false;
            default:
                problem(column, "must be yes or no");
                return null;
        }
    }

    public <E extends Enum<E>> E choice(String column, Class<E> type) {
        String value = text(column, 30);
        if (value == null) {
            return null;
        }
        for (E option : type.getEnumConstants()) {
            if (option.name().equalsIgnoreCase(value)) {
                return option;
            }
        }
        problem(column, "must be one of " + String.join(", ",
                Arrays.stream(type.getEnumConstants()).map(Enum::name).toList()));
        return null;
    }

    /** Clinic time, such as 2026-12-19 11:00, or TODAY-3 11:00 so that a file does not get old. */
    public LocalDateTime time(String column) {
        String value = text(column, 30);
        if (value == null) {
            return null;
        }
        Matcher m = TIME.matcher(value);
        try {
            if (m.matches()) {
                LocalDate date = m.group(2) != null
                        ? LocalDate.parse(m.group(2))
                        : LocalDate.now(clock).plusDays(offset(m.group(1)));
                return date.atTime(LocalTime.parse(m.group(3)));
            }
        } catch (DateTimeException e) {
            // Reported below.
        }
        problem(column, "must look like 2026-12-19 11:00 or TODAY+3 11:00");
        return null;
    }

    public LocalDateTime pastTime(String column) {
        LocalDateTime time = time(column);
        if (time != null && time.isAfter(LocalDateTime.now(clock))) {
            problem(column, "must not be in the future");
            return null;
        }
        return time;
    }

    /** Such as 2027-06, or MONTH+6. */
    public String month(String column) {
        String value = text(column, 20);
        if (value == null) {
            return null;
        }
        Matcher m = MONTH.matcher(value);
        try {
            if (m.matches()) {
                return (m.group(2) != null
                        ? YearMonth.parse(m.group(2))
                        : YearMonth.now(clock).plusMonths(offset(m.group(1)))).toString();
            }
        } catch (DateTimeException e) {
            // Reported below.
        }
        problem(column, "must look like 2027-06 or MONTH+6");
        return null;
    }

    private static int offset(String text) {
        return text == null ? 0 : Integer.parseInt(text);
    }
}
