package kz.shymkent.smartcity.ai.application;

import kz.shymkent.smartcity.ai.domain.ForecastPoint;
import kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats;
import org.springframework.stereotype.Service;

import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Mini-project #10 (AI Forecast). A pure function over historical monthly counts --
 * takes {@link ComplaintVolumeStats}'s {@code byMonth} series as input rather than
 * querying {@code complaint.infrastructure} itself, keeping the same one-way
 * {@code ai -> complaint} dependency direction as {@code CategorizeComplaintUseCase}
 * (the orchestration -- fetching the stats, then forecasting from them -- happens in
 * {@code ai.presentation.ForecastController}).
 *
 * <p>Method: a 3-month (or shorter, if less history exists) moving average as the level,
 * nudged by an ordinary-least-squares linear trend across the full series. Deliberately
 * simple and named honestly in {@link ForecastPoint#method()} rather than dressed up as
 * something more sophisticated than it is -- appropriate for a bounded historical series
 * and, more importantly, fully explainable to a non-technical municipal reader.
 */
@Service
public class ForecastComplaintVolumeUseCase {
    private static final ZoneId CITY_ZONE = ZoneId.of("Asia/Almaty");

    public ForecastResult forecast(List<ComplaintVolumeStats.MonthlyCategoryCount> history, int monthsAhead) {
        return forecast(history, monthsAhead, YearMonth.now(CITY_ZONE));
    }

    ForecastResult forecast(List<ComplaintVolumeStats.MonthlyCategoryCount> history, int monthsAhead,
                            YearMonth currentMonth) {
        NavigableMap<YearMonth, Long> byMonth = new TreeMap<>();
        for (var row : history) {
            YearMonth month = YearMonth.parse(row.yearMonth());
            if (month.isBefore(currentMonth)) {
                byMonth.merge(month, row.count(), Long::sum);
            }
        }

        // Fill gaps through the last complete month. The current month is partial.
        List<Long> series = new ArrayList<>();
        if (!byMonth.isEmpty()) {
            for (YearMonth month = byMonth.firstKey(); month.isBefore(currentMonth); month = month.plusMonths(1)) {
                series.add(byMonth.getOrDefault(month, 0L));
            }
        }

        if (series.size() < 2) {
            double baseline = series.isEmpty() ? 0 : series.getFirst();
            List<ForecastPoint> points = new ArrayList<>();
            for (int i = 1; i <= monthsAhead; i++) {
                points.add(new ForecastPoint(currentMonth.plusMonths(i).toString(), baseline, "insufficient history - flat baseline"));
            }
            return new ForecastResult(points, "insufficient_data");
        }

        int window = Math.min(3, series.size());
        double movingAverage = series.subList(series.size() - window, series.size()).stream()
                .mapToLong(Long::longValue).average().orElse(0);
        double slope = linearSlope(series);

        List<ForecastPoint> points = new ArrayList<>();
        for (int i = 1; i <= monthsAhead; i++) {
            double predicted = Math.max(0, movingAverage + slope * (i + 1));
            points.add(new ForecastPoint(currentMonth.plusMonths(i).toString(), Math.round(predicted * 10) / 10.0,
                    window + "-month moving average + linear trend"));
        }
        return new ForecastResult(points, "ok");
    }

    private double linearSlope(List<Long> series) {
        int n = series.size();
        double sumX = 0, sumY = 0, sumXY = 0, sumXX = 0;
        for (int i = 0; i < n; i++) {
            double x = i;
            double y = series.get(i);
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumXX += x * x;
        }
        double denominator = n * sumXX - sumX * sumX;
        return denominator == 0 ? 0 : (n * sumXY - sumX * sumY) / denominator;
    }

    public record ForecastResult(List<ForecastPoint> points, String dataQuality) {
    }
}
