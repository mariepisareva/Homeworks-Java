package dataservice.decorator;

import java.util.*;
import dataservice.api.DataService;
import java.util.function.*;
import dataservice.sink.MetricSink;

public final class MetricsDataServiceDecorator extends DataServiceDecorator {
    private final LongSupplier nanoTime;
    private final MetricSink metricSink;
    public MetricsDataServiceDecorator(DataService delegate, LongSupplier nanoTime, MetricSink metricSink) {
        super(delegate);
        this.nanoTime = Objects.requireNonNull(nanoTime);
        this.metricSink = Objects.requireNonNull(metricSink);
    }
    public Optional<String> findDataByKey(String key) {
        return measure("find", () -> delegate.findDataByKey(key));
    }
    public void saveData(String key, String data) {
        measure("save", () -> { delegate.saveData(key, data); return Boolean.TRUE; });
    }
    public boolean deleteData(String key) {
        return measure("delete", () -> delegate.deleteData(key));
    }
    private <T> T measure(String operation, Supplier<T> action) {
        long start = nanoTime.getAsLong();
        Throwable failure = null;
        try {
            return action.get();
        } catch (RuntimeException | Error e) {
            failure = e;
            throw e;
        } finally {
            try {
                metricSink.record(operation, nanoTime.getAsLong() - start);
            } catch (RuntimeException | Error e) {
                if (failure == null) throw e;
                if (failure != e) failure.addSuppressed(e);
            }
        }
    }
}
