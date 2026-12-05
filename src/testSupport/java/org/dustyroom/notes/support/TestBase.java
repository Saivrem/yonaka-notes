package org.dustyroom.notes.support;

import java.io.IOException;
import java.util.function.Supplier;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;

@TestInstance(TestInstance.Lifecycle.PER_METHOD)
public abstract class TestBase {
    protected final FixtureFiles resources = FixtureFiles.ROOT;
    private ExtensionContext.Store store;

    @RegisterExtension
    final BeforeEachCallback invocationResources = context ->
            store = context.getStore(ExtensionContext.Namespace.create(TestBase.class, context.getUniqueId()));

    protected final <T> T resource(Class<T> type, Supplier<T> factory) {
        return store.computeIfAbsent(type, ignored -> factory.get(), type);
    }

    // The invocation store also closes transient resources when a step or assertion fails.
    protected final <T extends AutoCloseable> T own(T resource) {
        store.put(resource, resource);
        return resource;
    }

    protected final void release(AutoCloseable resource) {
        store.remove(resource);
    }

    protected final <T> void assertByExpected(String file, Class<T> type, T actual) throws IOException {
        resources.assertByExpected(file, type, actual);
    }
}
