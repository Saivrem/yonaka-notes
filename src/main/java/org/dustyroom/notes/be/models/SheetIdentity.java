package org.dustyroom.notes.be.models;

/**
 * Identifies one logical sheet for the lifetime of an open notebook.
 * A sheet and its save snapshots share this instance so a completed save can
 * match the sheet even if its position or contents have changed.
 * The sheet revision tracks changes to its contents separately.
 *
 * <p>Equality is intentionally based on object identity. Each new or duplicated
 * sheet gets a fresh instance. Reopening a TIFF creates fresh identities for
 * all sheets because these tokens are never written to the file.
 */
final class SheetIdentity {
}
