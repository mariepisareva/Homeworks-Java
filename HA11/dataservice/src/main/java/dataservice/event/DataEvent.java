package dataservice.event;

import java.util.*;

public record DataEvent(DataOperation operation, String key, Optional<String> value) {
    public DataEvent {
        Objects.requireNonNull(operation);
        Objects.requireNonNull(key);
        Objects.requireNonNull(value);
        if ((operation == DataOperation.SAVED) != value.isPresent())
            throw new IllegalArgumentException("Value does not match operation");
    }
}
