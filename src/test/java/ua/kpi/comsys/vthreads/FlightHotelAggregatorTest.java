package ua.kpi.comsys.vthreads;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class FlightHotelAggregatorTest {

    static Stream<AbstractFlightHotelAggregator> aggregatorsWithDeterministicProviders() {
        List<TravelProvider> providers = List.of(
                q -> List.of(new TravelOffer("SkyScanner", new BigDecimal("199.99"), 4.5, "Flight 1")),
                q -> { throw new RuntimeException("Provider timeout"); },
                q -> List.of(new TravelOffer("Expedia", new BigDecimal("350.00"), 4.8, "Hotel + Flight"))
        );

        return Stream.of(
                new ThreadPoolFlightHotelAggregator(providers, 4),
                new CompletableFutureFlightHotelAggregator(providers, 4),
                new VirtualThreadsFlightHotelAggregator(providers)
        );
    }

    @ParameterizedTest
    @MethodSource("aggregatorsWithDeterministicProviders")
    void shouldAggregateValidOffersAndIgnoreFailedProvider(AbstractFlightHotelAggregator aggregator) throws Exception {
        try (aggregator) {
            SearchQuery query = new SearchQuery("KBP", "LHR", LocalDate.now().plusDays(14));
            AggregatedResult result = aggregator.aggregateOffers(query);

            assertNotNull(result);
            assertTrue(result.traceId().startsWith("TRACE-FLIGHT-"));
            assertEquals(query, result.query());
            assertEquals(2, result.offers().size());
            assertTrue(result.executionTimeMs() >= 0);
        }
    }

    @Test
    void shouldThrowIllegalArgumentExceptionOnInvalidInputs() {
        try (var aggregator = new VirtualThreadsFlightHotelAggregator()) {
            LocalDate validDate = LocalDate.now().plusDays(10);

            // Invalid origin
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("kbp", "LHR", validDate)));
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("KYIV", "LHR", validDate)));

            // Invalid destination / same as origin
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("KBP", "123", validDate)));
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("KBP", "KBP", validDate)));

            // Invalid dates
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("KBP", "LHR", LocalDate.now().minusDays(1))));
            assertThrows(IllegalArgumentException.class,
                    () -> aggregator.aggregateOffers(new SearchQuery("KBP", "LHR", LocalDate.now().plusYears(1).plusDays(1))));
        }
    }
}