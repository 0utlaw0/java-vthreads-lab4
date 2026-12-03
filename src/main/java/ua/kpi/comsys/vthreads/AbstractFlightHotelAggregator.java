package ua.kpi.comsys.vthreads;

import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

public abstract class AbstractFlightHotelAggregator implements FlightHotelAggregator, AutoCloseable {

    private static final Pattern IATA_PATTERN = Pattern.compile("^[A-Z]{3}$");
    protected final List<TravelProvider> providers;

    protected AbstractFlightHotelAggregator(List<TravelProvider> providers) {
        if (providers == null || providers.isEmpty()) {
            throw new IllegalArgumentException("Providers list must not be null or empty");
        }
        this.providers = List.copyOf(providers);
    }

    protected void validateQuery(SearchQuery query) {
        if (query == null) {
            throw new IllegalArgumentException("SearchQuery must not be null");
        }
        if (query.origin() == null || !IATA_PATTERN.matcher(query.origin()).matches()) {
            throw new IllegalArgumentException("Invalid origin IATA code: " + query.origin());
        }
        if (query.destination() == null || !IATA_PATTERN.matcher(query.destination()).matches()) {
            throw new IllegalArgumentException("Invalid destination IATA code: " + query.destination());
        }
        if (Objects.equals(query.origin(), query.destination())) {
            throw new IllegalArgumentException("Origin and destination must not be equal: " + query.origin());
        }
        LocalDate now = LocalDate.now();
        LocalDate maxDate = now.plusYears(1);
        if (query.date() == null || query.date().isBefore(now) || query.date().isAfter(maxDate)) {
            throw new IllegalArgumentException(
                    "Date must be between %s and %s, got: %s".formatted(now, maxDate, query.date())
            );
        }
    }

    protected AggregatedResult buildResult(SearchQuery query, List<TravelOffer> offers, long startNanos) {
        long executionTimeMs = (System.nanoTime() - startNanos) / 1_000_000L;
        String traceId = "TRACE-FLIGHT-" + UUID.randomUUID();
        return new AggregatedResult(traceId, query, List.copyOf(offers), executionTimeMs);
    }

    @Override
    public void close() {
        // Override in subclasses holding ExecutorService
    }
}