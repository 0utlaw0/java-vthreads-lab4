package ua.kpi.comsys.vthreads;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

public class SimulatedTravelProvider implements TravelProvider {

    private final String providerName;
    private final int minDelayMs;
    private final int maxDelayMs;
    private final double failureProbability;

    public SimulatedTravelProvider(String providerName) {
        this(providerName, 200, 800, 0.15);
    }

    public SimulatedTravelProvider(String providerName, int minDelayMs, int maxDelayMs, double failureProbability) {
        this.providerName = providerName;
        this.minDelayMs = minDelayMs;
        this.maxDelayMs = maxDelayMs;
        this.failureProbability = failureProbability;
    }

    @Override
    public List<TravelOffer> fetchOffers(SearchQuery query) {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        int delayMs = (minDelayMs == maxDelayMs)
                ? minDelayMs
                : random.nextInt(minDelayMs, maxDelayMs + 1);

        try {
            Thread.sleep(delayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Provider interrupted: " + providerName, e);
        }

        if (random.nextDouble() < failureProbability) {
            throw new RuntimeException("Provider timeout");
        }

        int count = random.nextInt(1, 4);
        return java.util.stream.IntStream.range(0, count)
                .mapToObj(i -> generateOffer(query, random, i + 1))
                .toList();
    }

    private TravelOffer generateOffer(SearchQuery query, ThreadLocalRandom random, int index) {
        double rawPrice = random.nextDouble(50.00, 2500.00);
        BigDecimal price = BigDecimal.valueOf(rawPrice).setScale(2, RoundingMode.HALF_UP);

        double rawRating = random.nextDouble(1.0, 5.0);
        double rating = Math.round(rawRating * 10.0) / 10.0;

        String details = "%s -> %s (%s) | Package #%d via %s"
                .formatted(query.origin(), query.destination(), query.date(), index, providerName);

        return new TravelOffer(providerName, price, rating, details);
    }

    public static List<TravelProvider> defaultProviders() {
        return List.of(
                new SimulatedTravelProvider("SkyScanner"),
                new SimulatedTravelProvider("Booking"),
                new SimulatedTravelProvider("Expedia")
        );
    }
}