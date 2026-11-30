package dataservice.decorator;

import java.util.*;
import dataservice.api.DataService;

public final class ValidationDataServiceDecorator extends DataServiceDecorator {
    public ValidationDataServiceDecorator(DataService delegate) { super(delegate); }
    private static void validate(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) throw new IllegalArgumentException(name + " must not be blank");
    }
    public Optional<String> findDataByKey(String key) {
        validate(key, "key");
        return delegate.findDataByKey(key);
    }
    public void saveData(String key, String data) {
        validate(key, "key");
        validate(data, "data");
        if (data.length() > 1000) throw new IllegalArgumentException("data exceeds 1000 characters");
        delegate.saveData(key, data);
    }
    public boolean deleteData(String key) {
        validate(key, "key");
        return delegate.deleteData(key);
    }
}
