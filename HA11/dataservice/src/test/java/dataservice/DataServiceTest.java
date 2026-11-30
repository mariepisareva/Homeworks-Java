package dataservice;

import dataservice.api.*;
import dataservice.core.*;
import dataservice.cache.*;
import dataservice.decorator.*;
import dataservice.event.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import static org.junit.jupiter.api.Assertions.*;

class DataServiceTest {
    private static class Spy implements DataService {
        final DataService storage = new InMemoryDataService();
        int finds, saves, deletes;
        RuntimeException failure;
        private void check() { if (failure != null) throw failure; }
        public Optional<String> findDataByKey(String key) { finds++; check(); return storage.findDataByKey(key); }
        public void saveData(String key, String data) { saves++; check(); storage.saveData(key, data); }
        public boolean deleteData(String key) { deletes++; check(); return storage.deleteData(key); }
    }

    @Test void storageSupportsCrudAndIndependentInstances() {
        DataService s = new InMemoryDataService();
        assertEquals(Optional.empty(), s.findDataByKey("k"));
        s.saveData("k", "a");
        assertEquals(Optional.of("a"), s.findDataByKey("k"));
        s.saveData("k", "b");
        assertEquals(Optional.of("b"), s.findDataByKey("k"));
        assertEquals(Optional.empty(), new InMemoryDataService().findDataByKey("k"));
        assertTrue(s.deleteData("k"));
        assertFalse(s.deleteData("k"));
        assertEquals(Optional.empty(), s.findDataByKey("k"));
        s.saveData("", "");
        assertEquals(Optional.of(""), s.findDataByKey(""));
    }
    @Test void nullArgumentsAreRejected() {
        DataService s = new InMemoryDataService();
        assertThrows(NullPointerException.class, () -> s.findDataByKey(null));
        assertThrows(NullPointerException.class, () -> s.deleteData(null));
        assertThrows(NullPointerException.class, () -> s.saveData(null, "x"));
        assertThrows(NullPointerException.class, () -> s.saveData("k", null));
        assertThrows(NullPointerException.class, () -> new DataServiceDecorator(null) {});
        assertThrows(NullPointerException.class, () -> new CachingDataServiceDecorator(s, null));
        assertThrows(NullPointerException.class, () -> new LoggingDataServiceDecorator(s, null));
        assertThrows(NullPointerException.class, () -> new MetricsDataServiceDecorator(s, null, (o,n) -> {}));
        assertThrows(NullPointerException.class, () -> new MetricsDataServiceDecorator(s, () -> 0, null));
    }
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings = {" ", "\t"})
    void invalidInputNeverReachesDelegate(String input) {
        Spy spy = new Spy();
        DataService s = new ValidationDataServiceDecorator(spy);
        Class<? extends RuntimeException> type = input == null ? NullPointerException.class : IllegalArgumentException.class;
        assertThrows(type, () -> s.findDataByKey(input));
        assertThrows(type, () -> s.deleteData(input));
        assertThrows(type, () -> s.saveData(input, "valid"));
        assertThrows(type, () -> s.saveData("k", input));
        assertEquals(0, spy.finds + spy.saves + spy.deletes);
    }
    @Test void validationChecksLengthBoundary() {
        Spy spy = new Spy();
        DataService s = new ValidationDataServiceDecorator(spy);
        String valid = "a".repeat(1000);
        s.saveData("k", valid);
        assertThrows(IllegalArgumentException.class, () -> s.saveData("k", "a".repeat(1001)));
        assertEquals(1, spy.saves);
        assertEquals(Optional.of(valid), s.findDataByKey("k"));
        assertTrue(s.deleteData("k"));
    }
    @Test void secondFindUsesCache() {
        Spy spy = new Spy(); spy.storage.saveData("k", "a");
        DataService s = new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly());
        assertEquals(Optional.of("a"), s.findDataByKey("k"));
        assertEquals(Optional.of("a"), s.findDataByKey("k"));
        assertEquals(1, spy.finds);
    }
    @Test void policiesDifferOnMissingValues() {
        Spy a = new Spy(), b = new Spy();
        DataService all = new CachingDataServiceDecorator(a, CachePolicies.allResults());
        DataService present = new CachingDataServiceDecorator(b, CachePolicies.presentResultsOnly());
        for (int i = 0; i < 2; i++) {
            assertEquals(Optional.empty(), all.findDataByKey("k"));
            assertEquals(Optional.empty(), present.findDataByKey("k"));
        }
        assertEquals(1, a.finds); assertEquals(2, b.finds);
    }
    @Test void cacheRejectsNullOptional() {
        DataService broken = new DataServiceDecorator(new InMemoryDataService()) {
            public Optional<String> findDataByKey(String key) { return null; }
        };
        DataService s = new CachingDataServiceDecorator(broken, CachePolicies.allResults());
        assertThrows(NullPointerException.class, () -> s.findDataByKey("k"));
    }
    @Test void successfulMutationsUpdateOrInvalidateCacheEvenOnFalseDelete() {
        Spy spy = new Spy();
        DataService s = new CachingDataServiceDecorator(spy, CachePolicies.allResults());
        assertEquals(Optional.empty(), s.findDataByKey("k"));
        s.saveData("k", "new");
        assertEquals(Optional.of("new"), s.findDataByKey("k"));
        assertEquals(1, spy.finds);
        assertTrue(s.deleteData("k"));
        assertEquals(Optional.empty(), s.findDataByKey("k"));
        assertEquals(2, spy.finds);
        assertFalse(s.deleteData("k"));
        spy.storage.saveData("k", "external");
        assertEquals(Optional.of("external"), s.findDataByKey("k"));
        assertEquals(3, spy.finds);
    }
    @Test void failedMutationsPreserveCache() {
        Spy spy = new Spy();
        DataService s = new CachingDataServiceDecorator(spy, CachePolicies.allResults());
        s.saveData("k", "old");
        spy.failure = new IllegalStateException("broken");
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.saveData("k", "new")));
        assertEquals(Optional.of("old"), s.findDataByKey("k"));
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.deleteData("k")));
        assertEquals(Optional.of("old"), s.findDataByKey("k"));
        assertEquals(0, spy.finds);
    }
    @Test void loggingUsesExactMessagesAndSkipsFailures() {
        Spy spy = new Spy(); List<String> logs = new ArrayList<>();
        DataService s = new LoggingDataServiceDecorator(spy, logs::add);
        assertEquals(Optional.empty(), s.findDataByKey("k"));
        s.saveData("k", "a");
        assertEquals(Optional.of("a"), s.findDataByKey("k"));
        assertTrue(s.deleteData("k")); assertFalse(s.deleteData("k"));
        assertEquals(List.of("find key=k found=false", "save key=k", "find key=k found=true", "delete key=k deleted=true", "delete key=k deleted=false"), logs);
        spy.failure = new IllegalStateException();
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.findDataByKey("k")));
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.saveData("k", "a")));
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.deleteData("k")));
        assertEquals(5, logs.size());
    }
    @Test void metricsRecordsSuccessAndFailureWithTwoClockReadsEach() {
        Spy spy = new Spy(); AtomicLong clock = new AtomicLong(100);
        List<String> metrics = new ArrayList<>();
        DataService s = new MetricsDataServiceDecorator(spy, () -> clock.getAndAdd(7), (o,n) -> metrics.add(o + ":" + n));
        s.saveData("k", "a"); assertEquals(Optional.of("a"), s.findDataByKey("k")); assertTrue(s.deleteData("k"));
        spy.failure = new IllegalStateException();
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.findDataByKey("k")));
        assertEquals(List.of("save:7", "find:7", "delete:7", "find:7"), metrics);
        assertEquals(156L, clock.get());
    }
    @Test void observerPublishesOnlySuccessfulMutationsAndSupportsUnsubscribe() {
        Spy spy = new Spy(); ObservableDataServiceDecorator s = new ObservableDataServiceDecorator(spy);
        List<DataEvent> events = new ArrayList<>(); DataServiceListener listener = events::add;
        assertTrue(s.addListener(listener)); assertFalse(s.addListener(listener));
        assertThrows(NullPointerException.class, () -> s.addListener(null));
        assertThrows(NullPointerException.class, () -> s.removeListener(null));
        s.saveData("k", "a"); s.findDataByKey("k");
        assertTrue(s.deleteData("k")); assertFalse(s.deleteData("k"));
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "k", Optional.of("a")), new DataEvent(DataOperation.DELETED, "k", Optional.empty())), events);
        spy.failure = new IllegalStateException();
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.saveData("k", "b")));
        assertSame(spy.failure, assertThrows(IllegalStateException.class, () -> s.deleteData("k")));
        assertEquals(2, events.size());
        assertTrue(s.removeListener(listener)); assertFalse(s.removeListener(listener));
        spy.failure = null; s.saveData("k", "b"); assertEquals(2, events.size());
    }
    @Test void observerUsesSnapshotInRegistrationOrder() {
        ObservableDataServiceDecorator s = new ObservableDataServiceDecorator(new InMemoryDataService());
        List<String> order = new ArrayList<>();
        DataServiceListener second = e -> order.add("second");
        DataServiceListener third = e -> order.add("third");
        s.addListener(e -> { order.add("first"); s.removeListener(second); s.addListener(third); });
        s.addListener(second);
        s.saveData("k", "a"); s.saveData("k", "b");
        assertEquals(List.of("first", "second", "first", "third"), order);
    }
    @Test void observerPropagatesListenerExceptionWithoutRollingBackStorage() {
        ObservableDataServiceDecorator s = new ObservableDataServiceDecorator(new InMemoryDataService());
        IllegalStateException failure = new IllegalStateException();
        s.addListener(e -> { throw failure; });
        assertSame(failure, assertThrows(IllegalStateException.class, () -> s.saveData("k", "a")));
        assertEquals(Optional.of("a"), s.findDataByKey("k"));
    }
    @Test void completeChainValidatesAndPublishesAndInvalidatesCache() {
        Spy spy = new Spy(); List<String> logs = new ArrayList<>(), metrics = new ArrayList<>();
        List<DataEvent> events = new ArrayList<>(); AtomicLong clock = new AtomicLong();
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(new CachingDataServiceDecorator(spy, CachePolicies.presentResultsOnly()));
        observable.addListener(events::add);
        DataService s = new ValidationDataServiceDecorator(new LoggingDataServiceDecorator(new MetricsDataServiceDecorator(observable, () -> clock.getAndAdd(5), (o,n) -> metrics.add(o + ":" + n)), logs::add));
        assertThrows(IllegalArgumentException.class, () -> s.saveData(" ", "a"));
        assertTrue(logs.isEmpty()); assertTrue(metrics.isEmpty()); assertTrue(events.isEmpty());
        assertEquals(0, spy.saves); assertEquals(0, clock.get());
        s.saveData("k", "a");
        assertEquals(List.of("save key=k"), logs); assertEquals(List.of("save:5"), metrics);
        assertEquals(List.of(new DataEvent(DataOperation.SAVED, "k", Optional.of("a"))), events);
        assertEquals(Optional.of("a"), s.findDataByKey("k")); assertEquals(0, spy.finds);
        assertTrue(s.deleteData("k"));
        assertEquals(new DataEvent(DataOperation.DELETED, "k", Optional.empty()), events.get(1));
        assertEquals(Optional.empty(), s.findDataByKey("k")); assertEquals(1, spy.finds);
        assertEquals(2, events.size());
        assertEquals(List.of("save:5", "find:5", "delete:5", "find:5"), metrics);
    }
}
