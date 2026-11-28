package exiledsector.data;

import exiledsector.ModCsv;
import org.apache.log4j.Logger;
import org.json.JSONArray;
import org.json.JSONException;

import java.util.List;

public final class CsvTable<T> {

    @FunctionalInterface
    public interface Parser<T> {
        T parse(CsvRows csv, JSONArray rows) throws JSONException;
    }

    private final String path;
    private final String idColumn;
    private final Logger log;
    private final T emptyValue;
    private final Parser<T> parser;
    private volatile T loadedValue;

    public CsvTable(String path, String idColumn, Logger log, T emptyValue, Parser<T> parser) {
        this.path = path;
        this.idColumn = idColumn;
        this.log = log;
        this.emptyValue = emptyValue;
        this.parser = parser;
        this.loadedValue = emptyValue;
    }

    public String path() {
        return path;
    }

    public void load() {
        ModCsv.load(idColumn, path, log, this::register);
    }

    public List<String> register(JSONArray rows) throws JSONException {
        return register(rows, parser);
    }

    public List<String> register(JSONArray rows, Parser<T> rowsParser) throws JSONException {
        CsvRows csv = new CsvRows(path);
        loadedValue = rowsParser.parse(csv, rows);
        csv.report(log);
        return csv.problems();
    }

    public T get() {
        return loadedValue;
    }

    public void set(T value) {
        loadedValue = value;
    }

    public void clear() {
        loadedValue = emptyValue;
    }
}
