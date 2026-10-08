package javax.inject;

// Stand-in for the javax.inject library (fixture only).
public interface Provider<T> {
    T get();
}
