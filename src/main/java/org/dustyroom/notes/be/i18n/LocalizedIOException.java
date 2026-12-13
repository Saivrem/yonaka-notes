package org.dustyroom.notes.be.i18n;

import java.io.IOException;

/** Keep the catalog key so a persistent save error follows language changes. */
public final class LocalizedIOException extends IOException {
    private final String key;

    public LocalizedIOException(String key) {
        this(key, null);
    }

    public LocalizedIOException(String key, Throwable cause) {
        super(I18n.text(key), cause);
        this.key = key;
    }

    @Override
    public String getLocalizedMessage() {
        return I18n.text(key);
    }
}
