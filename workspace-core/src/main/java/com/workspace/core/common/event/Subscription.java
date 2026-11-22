package com.workspace.core.common.event;

/**
 * EventBus.subscribe(...) tarafından döndürülen abonelik token'ı.
 * try-with-resources veya manuel cancel() çağrısıyla aboneliği sonlandırır.
 */
public interface Subscription extends AutoCloseable {

    /** Aboneliği iptal eder. İdempotent — birden fazla çağrı güvenlidir. */
    void cancel();

    /** AutoCloseable desteği — try-with-resources ile kullanım için. */
    @Override
    default void close() {
        cancel();
    }
}
