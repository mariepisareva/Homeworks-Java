package dataservice.decorator;

import java.util.*;
import dataservice.api.DataService;
import dataservice.sink.LogSink;

public final class LoggingDataServiceDecorator extends DataServiceDecorator {
    private final LogSink logSink;
    public LoggingDataServiceDecorator(DataService delegate, LogSink logSink) {
        super(delegate);
        this.logSink = Objects.requireNonNull(logSink);
    }
    public Optional<String> findDataByKey(String key) {
        Optional<String> result = delegate.findDataByKey(key);
        logSink.log("find key=" + key + " found=" + result.isPresent());
        return result;
    }
    public void saveData(String key, String data) {
        delegate.saveData(key, data);
        logSink.log("save key=" + key);
    }
    public boolean deleteData(String key) {
        boolean result = delegate.deleteData(key);
        logSink.log("delete key=" + key + " deleted=" + result);
        return result;
    }
}
