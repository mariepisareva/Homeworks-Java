package dataservice.app;

import dataservice.api.*;
import dataservice.core.*;
import dataservice.cache.*;
import dataservice.decorator.*;
import dataservice.event.*;

public final class Main {
    private Main() {}
    public static void main(String[] args) {
        DataService storage = new InMemoryDataService();
        DataService cached = new CachingDataServiceDecorator(storage, CachePolicies.presentResultsOnly());
        ObservableDataServiceDecorator observable = new ObservableDataServiceDecorator(cached);
        observable.addListener(event -> System.out.println(event));
        DataService service = new ValidationDataServiceDecorator(new LoggingDataServiceDecorator(
            new MetricsDataServiceDecorator(observable, System::nanoTime,
                (operation, nanos) -> System.out.println(operation + ": " + nanos + " ns")), System.out::println));
        service.saveData("example", "hello");
        service.findDataByKey("example");
        service.deleteData("example");
    }
}
