package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class ThreadPoolFlightHotelAggregator extends AbstractFlightHotelAggregator {

    private final ExecutorService executorService;

    public ThreadPoolFlightHotelAggregator() {
        this(SimulatedTravelProvider.defaultProviders(), 10);
    }

    public ThreadPoolFlightHotelAggregator(int poolSize) {
        this(SimulatedTravelProvider.defaultProviders(), poolSize);
    }

    public ThreadPoolFlightHotelAggregator(List<TravelProvider> providers, int poolSize) {
        super(providers);
        this.executorService = Executors.newFixedThreadPool(poolSize);
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        validateQuery(query);
        long startNanos = System.nanoTime();

        List<Future<List<TravelOffer>>> futures = new ArrayList<>(providers.size());
        for (TravelProvider provider : providers) {
            futures.add(executorService.submit(() -> provider.fetchOffers(query)));
        }

        List<TravelOffer> aggregatedOffers = new ArrayList<>();
        for (Future<List<TravelOffer>> future : futures) {
            try {
                List<TravelOffer> offers = future.get();
                if (offers != null) {
                    aggregatedOffers.addAll(offers);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException ignored) {
                // Provider failed (e.g., timeout) — ignore its result as required
            }
        }

        return buildResult(query, Collections.unmodifiableList(aggregatedOffers), startNanos);
    }

    @Override
    public void close() {
        executorService.shutdown();
    }
}