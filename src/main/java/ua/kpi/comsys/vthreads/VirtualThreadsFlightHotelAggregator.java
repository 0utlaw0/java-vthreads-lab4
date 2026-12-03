package ua.kpi.comsys.vthreads;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class VirtualThreadsFlightHotelAggregator extends AbstractFlightHotelAggregator {

    public VirtualThreadsFlightHotelAggregator() {
        super(SimulatedTravelProvider.defaultProviders());
    }

    public VirtualThreadsFlightHotelAggregator(List<TravelProvider> providers) {
        super(providers);
    }

    @Override
    public AggregatedResult aggregateOffers(SearchQuery query) {
        validateQuery(query);
        long startNanos = System.nanoTime();

        List<TravelOffer> aggregatedOffers = new ArrayList<>();

        try (ExecutorService vThreadExecutor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<List<TravelOffer>>> futures = new ArrayList<>(providers.size());
            for (TravelProvider provider : providers) {
                futures.add(vThreadExecutor.submit(() -> provider.fetchOffers(query)));
            }

            for (Future<List<TravelOffer>> future : futures) {
                try {
                    List<TravelOffer> offers = future.get();
                    if (offers != null) {
                        aggregatedOffers.addAll(offers);
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (ExecutionException ignored) {
                    // Provider failed — ignore its result
                }
            }
        }

        return buildResult(query, aggregatedOffers, startNanos);
    }
}