package kz.shymkent.smartcity.ai.presentation;

import kz.shymkent.smartcity.ai.application.ForecastComplaintVolumeUseCase;
import kz.shymkent.smartcity.complaint.application.GetComplaintVolumeStatsUseCase;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mini-project #10 -- internal analytics, staff-only. Composes {@code complaint}'s
 *  read-only stats with {@code ai}'s forecasting algorithm; see
 *  {@code ForecastComplaintVolumeUseCase}'s class comment for why that composition
 *  happens here rather than inside either module. */
@RestController
@RequestMapping("/api/ai/forecast")
public class ForecastController {

    private final GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase;
    private final ForecastComplaintVolumeUseCase forecastComplaintVolumeUseCase;

    public ForecastController(GetComplaintVolumeStatsUseCase getComplaintVolumeStatsUseCase,
                               ForecastComplaintVolumeUseCase forecastComplaintVolumeUseCase) {
        this.getComplaintVolumeStatsUseCase = getComplaintVolumeStatsUseCase;
        this.forecastComplaintVolumeUseCase = forecastComplaintVolumeUseCase;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('DEPARTMENT_STAFF','DEPARTMENT_HEAD','CITY_EXECUTIVE','SYSTEM_ADMINISTRATOR')")
    public ForecastComplaintVolumeUseCase.ForecastResult forecast(@RequestParam(defaultValue = "6") int months) {
        var stats = getComplaintVolumeStatsUseCase.get();
        return forecastComplaintVolumeUseCase.forecast(stats.byMonth(), Math.min(Math.max(months, 1), 12));
    }
}
