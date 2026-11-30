package dataservice.event;

import java.util.*;
import dataservice.api.DataService;
import dataservice.decorator.DataServiceDecorator;

public final class ObservableDataServiceDecorator extends DataServiceDecorator {
    private final List<DataServiceListener> listeners = new ArrayList<>();
    public ObservableDataServiceDecorator(DataService delegate) { super(delegate); }
    public boolean addListener(DataServiceListener listener) {
        Objects.requireNonNull(listener);
        for (DataServiceListener registered : listeners) if (registered == listener) return false;
        return listeners.add(listener);
    }
    public boolean removeListener(DataServiceListener listener) {
        Objects.requireNonNull(listener);
        for (int i = 0; i < listeners.size(); i++) {
            if (listeners.get(i) == listener) { listeners.remove(i); return true; }
        }
        return false;
    }
    private void publish(DataEvent event) {
        for (DataServiceListener listener : List.copyOf(listeners)) listener.onDataChanged(event);
    }
    public void saveData(String key, String data) {
        delegate.saveData(key, data);
        publish(new DataEvent(DataOperation.SAVED, key, Optional.of(data)));
    }
    public boolean deleteData(String key) {
        boolean deleted = delegate.deleteData(key);
        if (deleted) publish(new DataEvent(DataOperation.DELETED, key, Optional.empty()));
        return deleted;
    }
}
