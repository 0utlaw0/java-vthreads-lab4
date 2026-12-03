package ua.kpi.comsys.vthreads;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class CompletableFutureFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService asyncExecutor;

    public CompletableFutureFlightHotelAggregator() {
        this(SimulatedTravelProvider.defaultProviders(), 10);
    }

    public CompletableFutureFlightHotelAggregator(int poolSize) {
        this(SimulatedTravelProvider.defaultProviders(), poolSize);
    }

    public CompletableFutureFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        super(providers);
        this.asyncExecutor = Executors.newFixedThreadPool(poolSize);
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        validateQuery(query);
        long startNanos = System.nanoTime();

        List<CompletableFuture<List<TravelOffer>>> futures = providers.stream()
                .map(provider -> CompletableFuture
                        .supplyAsync(() -> provider.fetchOffers(query), asyncExecutor)
                        .exceptionally(ex -> Collections.emptyList()))
                .toList();

        CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).join();

        List<TravelOffer> aggregatedOffers = futures.stream()
                .map(CompletableFuture::join)
                .flatMap(List::stream)
                .toList();

        return buildResult(query, aggregatedOffers, startNanos);
    }

    @Override
    public void close() {
        asyncExecutor.shutdown();
    }
}