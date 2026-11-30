package dataservice.core;

import java.util.*;
import dataservice.api.DataService;

public final class InMemoryDataService implements DataService {
    private final Map<String, String> storage = new HashMap<>();
    public Optional<String> findDataByKey(String key) {
        return Optional.ofNullable(storage.get(Objects.requireNonNull(key)));
    }
    public void saveData(String key, String data) {
        storage.put(Objects.requireNonNull(key), Objects.requireNonNull(data));
    }
    public boolean deleteData(String key) {
        return storage.remove(Objects.requireNonNull(key)) != null;
    }
}
