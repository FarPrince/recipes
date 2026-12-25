package com.flauschcode.broccoli.recipe.importing;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.JUnit4;

import java.time.Duration;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

@RunWith(JUnit4.class)
public class DurationFormatterTest {

    @Test
    public void format_durations() {
        Duration duration = Duration.ofDays(2).plusHours(4).plusMinutes(45);

        String formatted = DurationFormatter.format(duration);
        assertThat(formatted, is("52:45"));
    }

    @Test
    public void format_pads_minutes_like_the_editor() {
        assertThat(DurationFormatter.format(Duration.ofMinutes(5)), is("0:05"));
        assertThat(DurationFormatter.format(Duration.ofMinutes(75)), is("1:15"));
        assertThat(DurationFormatter.format(Duration.ofSeconds(30)), is(""));
    }
}