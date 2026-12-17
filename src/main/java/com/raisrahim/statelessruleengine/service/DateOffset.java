package com.raisrahim.statelessruleengine.service;

import java.time.Duration;
import java.time.Period;

record DateOffset(Period period, Duration duration) {
    static DateOffset parse(String value) {
        int timeSeparator = value.indexOf('T');
        if (timeSeparator < 0) {
            return new DateOffset(Period.parse(value), Duration.ZERO);
        }
        String datePart = value.substring(0, timeSeparator);
        String timePart = value.substring(timeSeparator);
        boolean negative = value.startsWith("-");
        Period period = datePart.equals("P") || datePart.equals("-P") || datePart.equals("+P")
                ? Period.ZERO
                : Period.parse(datePart);
        Duration duration = Duration.parse((negative ? "-" : "") + timePart);
        return new DateOffset(period, duration);
    }
}
