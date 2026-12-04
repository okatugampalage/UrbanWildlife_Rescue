package wildlife.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
/**
 * Outcome of a concurrent batch: the successful results, the error messages,
 * an activity log and the names of the worker threads that took part.
 *
 * @param <T> the type of the successful results
 */
public class BatchResult<T> {

    private final List<T> successes = new ArrayList<>();
    private final List<String> errors = new ArrayList<>();
    private final List<String> activity = Collections.synchronizedList(new ArrayList<>());
    private final Set<String> threadsUsed = ConcurrentHashMap.newKeySet();

    /** Called from a worker thread: remembers which thread ran the task. */
    public void recordThread() {
        threadsUsed.add(Thread.currentThread().getName());
    }

    /** Thread-safe activity entry, e.g. "Report 3 handled by rescue-worker-2". */
    public void log(String message) {
        activity.add(message);
    }

    void addSuccess(T value) {
        successes.add(value);
    }

    void addError(String message) {
        errors.add(message);
    }

    public List<T> getSuccesses() {
        return successes;
    }

    public List<String> getErrors() {
        return errors;
    }

    public List<String> getActivity() {
        return new ArrayList<>(activity);
    }

    public Set<String> getThreadsUsed() {
        return threadsUsed;
    }
}
