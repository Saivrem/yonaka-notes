package org.dustyroom.notes.support.editor;

import lombok.Value;

@Value
public class SheetFormState {
    String width;
    String height;
    String dpi;
    String preview;
    boolean portrait;
    boolean landscape;
    boolean portraitEnabled;
    boolean landscapeEnabled;
    boolean widthEditable;
    boolean heightEditable;
}
