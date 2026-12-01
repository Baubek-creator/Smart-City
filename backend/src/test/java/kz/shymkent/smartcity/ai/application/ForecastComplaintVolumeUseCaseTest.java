package kz.shymkent.smartcity.ai.application;

import kz.shymkent.smartcity.complaint.application.ComplaintVolumeStats.MonthlyCategoryCount;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ForecastComplaintVolumeUseCaseTest {
    private final ForecastComplaintVolumeUseCase forecast = new ForecastComplaintVolumeUseCase();

    @Test
    void fillsMissingAndTrailingMonthsAndIgnoresPartialCurrentMonth() {
        var history = List.of(
                new MonthlyCategoryCount("2026-01", "roads", 2),
                new MonthlyCategoryCount("2026-01", "utilities", 3),
                new MonthlyCategoryCount("2026-04", "roads", 20),
                new MonthlyCategoryCount("2026-06", "roads", 1000));

        var result = forecast.forecast(history, 1, YearMonth.of(2026, 6));

        // January through May contains 5, 0, 0, 20, 0. The slope is 1 per month.
        assertThat(result.dataQuality()).isEqualTo("ok");
        assertThat(result.points()).singleElement().satisfies(point -> {
            assertThat(point.yearMonth()).isEqualTo("2026-07");
            assertThat(point.predictedCount()).isEqualTo(8.7);
        });
    }

    @Test
    void usesAnInsufficientDataBaselineWhenNoCompleteMonthsExist() {
        var result = forecast.forecast(List.of(new MonthlyCategoryCount("2026-06", "roads", 10)),
                1, YearMonth.of(2026, 6));

        assertThat(result.dataQuality()).isEqualTo("insufficient_data");
        assertThat(result.points()).singleElement().satisfies(point -> {
            assertThat(point.yearMonth()).isEqualTo("2026-07");
            assertThat(point.predictedCount()).isZero();
        });
    }
}
