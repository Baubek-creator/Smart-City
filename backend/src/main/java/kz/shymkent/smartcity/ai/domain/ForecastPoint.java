package kz.shymkent.smartcity.ai.domain;

/** One projected month of citywide complaint volume (mini-project #10). {@code method}
 *  is always populated so the dashboard can show *how* a number was produced --
 *  important for a thesis defense audience assessing whether the forecast is trustworthy,
 *  and simply good practice for any statistic shown to municipal decision-makers. */
public record ForecastPoint(String yearMonth, double predictedCount, String method) {
}
