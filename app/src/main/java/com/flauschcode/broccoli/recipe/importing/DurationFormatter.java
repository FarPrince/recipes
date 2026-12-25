package com.flauschcode.broccoli.recipe.importing;

import java.time.Duration;
import java.util.Locale;

// The same h:mm the editor's time field produces, so imported times read and edit like typed ones.
public class DurationFormatter {

    private DurationFormatter() {}

    public static String format(Duration duration) {
        long minutes = duration.toMinutes();
        if (minutes <= 0) {
            return "";
        }
        return String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60);
    }
}
