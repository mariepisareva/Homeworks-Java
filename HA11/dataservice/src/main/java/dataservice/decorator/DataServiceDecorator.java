package dataservice.decorator;

import java.util.*;
import dataservice.api.DataService;

public abstract class DataServiceDecorator implements DataService {
    protected final DataService delegate;
    protected DataServiceDecorator(DataService delegate) {
        this.delegate = Objects.requireNonNull(delegate);
    }
    public Optional<String> findDataByKey(String key) { return delegate.findDataByKey(key); }
    public void saveData(String key, String data) { delegate.saveData(key, data); }
    public boolean deleteData(String key) { return delegate.deleteData(key); }
}
