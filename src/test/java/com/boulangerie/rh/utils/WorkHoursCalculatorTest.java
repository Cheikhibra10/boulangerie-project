package com.boulangerie.rh.utils;

import com.boulangerie.rh.model.Presence;
import com.boulangerie.rh.model.StatutPresence;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WorkHoursCalculatorTest {

    private final LaborRules rules = LaborRules.senegal();
    private final WorkHoursCalculator calc = new WorkHoursCalculator(rules, d -> false);

    private static final LocalDate MON = LocalDate.of(2026, 10, 19);
    private static final LocalDate SUN = LocalDate.of(2026, 10, 25);

    private static LocalDate d(int day) { return LocalDate.of(2026, 10, day); }

    private static Presence presence(int day, int in, int out, boolean nextDay) {
        return new Presence()
                .setDate(d(day))
                .setStatut(StatutPresence.PRESENT)
                .setHeureArrivee(LocalTime.of(in, 0))
                .setHeureDepart(LocalTime.of(out, 0))
                .setDepartLendemain(nextDay);
    }

    private static List<Shift> shifts(Presence... presences) {
        return ShiftMapper.fromPresences(List.of(presences)).shifts();
    }

    private static List<Shift> sixDays9h() {
        List<Presence> list = new ArrayList<>();
        for (int i = 19; i <= 24; i++) list.add(presence(i, 8, 17, false));
        return ShiftMapper.fromPresences(list).shifts();
    }

    @Test
    void nightShiftCrossingMidnight() {
        WorkedMinutes m = calc.calculate(shifts(presence(19, 22, 6, true)), MON, SUN);
        assertThat(m.total()).isEqualTo(480);
        assertThat(m.night()).isEqualTo(420); // 22:00-05:00
    }

    @Test
    void weeklyBands_54h() {
        WorkedMinutes m = calc.calculate(sixDays9h(), MON, SUN);
        assertThat(m.normal()).isEqualTo(2400);
        assertThat(m.ot15()).isEqualTo(480);
        assertThat(m.ot40()).isEqualTo(360);
    }

    @Test
    void periodStartingMidWeek_countsEarlierDaysTowardThreshold() {
        WorkedMinutes m = calc.calculate(sixDays9h(), d(22), SUN); // Thu-Sat only
        assertThat(m.total()).isEqualTo(1620);
        assertThat(m.normal()).isEqualTo(780);   // 13h left before 40h
        assertThat(m.ot15()).isEqualTo(480);
        assertThat(m.ot40()).isEqualTo(360);
    }

    @Test
    void saturdayNightIntoSunday_isSplitPerCalendarDay() {
        WorkedMinutes m = calc.calculate(shifts(presence(24, 22, 6, true)), MON, SUN);
        assertThat(m.total()).isEqualTo(480);
        assertThat(m.night()).isEqualTo(120);      // Sat 22-24: ordinary night
        assertThat(m.special()).isEqualTo(300);    // Sun 00-05: Sunday night
        // Sun 05-06 (60 min) is Sunday daytime: no premium, so no class
    }

    @Test
    void publicHoliday_wholeDayIsSpecial() {
        WorkHoursCalculator withHoliday = new WorkHoursCalculator(rules, day -> day.equals(d(21)));
        WorkedMinutes m = withHoliday.calculate(shifts(presence(21, 8, 16, false)), MON, SUN);
        assertThat(m.special()).isEqualTo(480);
    }

    @Test
    void missingClockOutIsAnAnomaly_andAbsentRowsAreIgnored() {
        ShiftMapper.Result r = ShiftMapper.fromPresences(List.of(
                new Presence().setDate(d(19)).setStatut(StatutPresence.PRESENT).setHeureArrivee(LocalTime.of(8, 0)),
                new Presence().setDate(d(20)).setStatut(StatutPresence.ABSENT)));
        assertThat(r.anomalies()).hasSize(1);
        assertThat(r.anomalies().get(0).kind()).isEqualTo(ShiftMapper.Anomaly.Kind.MISSING_CLOCK_OUT);
    }

    @Test
    void money_hourlyRate1000() {
        PremiumCalculator pc = new PremiumCalculator(rules);
        WorkedMinutes wm = new WorkedMinutes(3000, 2400, 480, 120, 300, 240);
        PremiumCalculator.Premiums p = pc.compute(wm, new BigDecimal("173330")); // 173330 / 173.33 = 1000
        assertThat(p.ot15()).isEqualByComparingTo("9200");   // 8h x 1000 x 1.15
        assertThat(p.ot40()).isEqualByComparingTo("2800");   // 2h x 1000 x 1.40
        assertThat(p.night()).isEqualByComparingTo("3000");  // 5h x 1000 x 0.60
        assertThat(p.special()).isEqualByComparingTo("4000");// 4h x 1000 x 1.00
    }

    @Test
    void bandsMustSumToTotal() {
        assertThatThrownBy(() -> new WorkedMinutes(100, 50, 20, 10, 0, 0))
                .isInstanceOf(IllegalStateException.class);
    }
}