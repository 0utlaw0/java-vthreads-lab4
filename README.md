# Лабораторна робота №4: Високопродуктивні сервіси на віртуальних потоках (Java 25 LTS)

## Відомості про студента та розрахунок варіанта
* **Група:** ІМ-42
* **Номер залікової книжки / списку ($N$):** 6
* **Формула варіанта:** $V = N \bmod 3 = 6 \bmod 3 = 0$
* **Варіант 0:** Агрегатор тарифів авіаперельотів та готелів (`FlightHotelAggregator`)

## Опис проєкту
Сервіс агрегує пропозиції від трьох зовнішніх провайдерів (`SkyScanner`, `Booking`, `Expedia`) із блокуючими мережевими затримками (`200–800 мс`) та 15% ймовірністю таймауту. Реалізовано три підходи в пакеті `ua.kpi.comsys.vthreads`:
1. `ThreadPoolFlightHotelAggregator` — класичний фіксований пул платформних потоків (`Executors.newFixedThreadPool(10)`).
2. `CompletableFutureFlightHotelAggregator` — асинхронна композиція через `CompletableFuture.supplyAsync()` та `CompletableFuture.allOf()`.
3. `VirtualThreadsFlightHotelAggregator` — легковагові віртуальні потоки (`Executors.newVirtualThreadPerTaskExecutor()`).

## Вимоги
* JDK 25 LTS
* Gradle (підтримується через Gradle Wrapper `./gradlew`)

## Інструкція із запуску тестів та бенчмарку

### Запуск модульних тестів (JUnit 5)
```bash
./gradlew test