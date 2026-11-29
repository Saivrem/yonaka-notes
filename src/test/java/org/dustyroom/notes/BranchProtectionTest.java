package org.dustyroom.notes;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

class BranchProtectionTest {
    @Test
    void shouldFailForBranchProtectionVerification() {
        Assertions.fail("Intentional failure for issue #28");
    }
}
