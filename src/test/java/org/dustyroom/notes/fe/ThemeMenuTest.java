package org.dustyroom.notes.fe;

import org.dustyroom.notes.support.ProfileTestBase;
import org.dustyroom.notes.support.persistence.ProfilePreferences;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Isolated;

@Isolated("Switches the application look and feel")
class ThemeMenuTest extends ProfileTestBase {
    @Test
    void menuAppliesFixedThemesAndRestoresTheSavedMode() throws Exception {
        ThemeMenuFixture menu = own(new ThemeMenuFixture(getProfile(), false));
        menu.openEditorMenu();
        menu.assertState("initial");

        menu.select(ThemeMode.Dark);
        menu.assertState("dark");
        menu.assertDarkPaper(true);
        menu.select(ThemeMode.Light);
        menu.assertState("light");
        menu.assertDarkPaper(false);
        menu.assertRestartSelects(ThemeMode.Light);
    }

    @Test
    void systemSelectionQueriesDesktopImmediatelyOutsideTheEventThread() throws Exception {
        ProfilePreferences.load(getProfile().getPreferences(), "theme/light.xml");
        ThemeMenuFixture menu = own(new ThemeMenuFixture(getProfile(), true));
        menu.observeSystemTheme();
        menu.select(ThemeMode.System);
        menu.assertState("system");
        menu.awaitDesktopTheme();
    }
}
