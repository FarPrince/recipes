package com.flauschcode.broccoli.recipe.ingredients;

import com.flauschcode.broccoli.recipe.sections.RecipeSections;
import java.util.Objects;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public class IngredientBuilder {

    private static final Pattern NEW_LINE_PATTERN = Pattern.compile("\n");

    private static final String VULGAR_FRACTION_PATTERN = "[¼½¾⅐⅑⅒⅓⅔⅕⅖⅗⅘⅙⅚⅛⅜⅝⅞]";
    private static final String DECIMAL_PATTERN = "\\d+([./,]\\d+)?";
    private static final String MIXED_INTEGER_PATTERN = "\\d+\\s+\\d+/\\d+";

    private static final String QUANTITY_PATTERN = "(" + VULGAR_FRACTION_PATTERN + "|" + MIXED_INTEGER_PATTERN  + "|" + DECIMAL_PATTERN + ")";

    // "2-3", "2 – 3" and "2 to 3" are one quantity; "2 tomatoes" is not a range.
    private static final String RANGE_SEPARATOR = "(\\s*[-–]\\s*|\\s+(?:to|bis)\\s+)";

    private static final Pattern RANGE_PATTERN = Pattern.compile(
            "^" + QUANTITY_PATTERN + "(" + RANGE_SEPARATOR + QUANTITY_PATTERN + ")?"
    );

    private IngredientBuilder() {}

    public static List<Ingredient> from(String ingredients) {
        if (ingredients ==  null) {
            return new ArrayList<>();
        }

        return NEW_LINE_PATTERN.splitAsStream(ingredients)
                .filter(s -> !RecipeSections.isHeader(s))
                .map(IngredientBuilder::parse)
                .filter(Objects::nonNull)
                .collect(Collectors.toList());
    }

    /** Parses a single ingredient line, or returns null if the line is blank. Section headers are not handled here. */
    public static Ingredient parse(String line) {
        String s = line.replaceFirst("^\\s*[-–](?!$)", "").trim();
        if (s.isEmpty()) {
            return null;
        }
        Matcher matcher = RANGE_PATTERN.matcher(s);
        if (matcher.find()) {
            return new Ingredient(matcher.group(), s.substring(matcher.end()));
        }
        return new Ingredient("", s);
    }

}
