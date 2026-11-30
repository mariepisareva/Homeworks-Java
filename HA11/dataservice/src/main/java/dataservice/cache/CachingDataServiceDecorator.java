package dataservice.cache;

import java.util.*;
import dataservice.api.DataService;
import dataservice.decorator.DataServiceDecorator;

public final class CachingDataServiceDecorator extends DataServiceDecorator {
    private final Map<String, Optional<String>> cache = new HashMap<>();
    private final CachePolicy cachePolicy;
    public CachingDataServiceDecorator(DataService delegate, CachePolicy cachePolicy) {
        super(delegate);
        this.cachePolicy = Objects.requireNonNull(cachePolicy);
    }
    public Optional<String> findDataByKey(String key) {
        if (cache.containsKey(key)) return cache.get(key);
        Optional<String> result = Objects.requireNonNull(delegate.findDataByKey(key));
        if (cachePolicy.shouldCache(key, result)) cache.put(key, result);
        return result;
    }
    public void saveData(String key, String data) {
        delegate.saveData(key, data);
        cache.put(key, Optional.of(data));
    }
    public boolean deleteData(String key) {
        boolean result = delegate.deleteData(key);
        cache.remove(key);
        return result;
    }
}
