package com.flauschcode.broccoli.recipe.ingredients;

import java.text.DecimalFormat;
import java.text.Normalizer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ScaledQuantityBuilder {

    private static final DecimalFormat decimalFormat = new DecimalFormat("0.##");
    private static final Pattern RANGE = Pattern.compile("([^-–]+?)" + IngredientBuilder.RANGE_SEPARATOR + "([^-–]+)");

    public String from(String quantity, float scaleFactor) {
        quantity = quantity.trim();
        quantity = quantity.replace(",",".");

        try {
            Matcher range = RANGE.matcher(quantity);
            if (range.matches()) {
                String first = scale(range.group(1), scaleFactor);
                String second = scale(range.group(3), scaleFactor);
                // Word separators keep their spaces: "2 to 3" scales to "4 to 6".
                String separator = range.group(2).trim();
                return first + (separator.length() > 1 ? " " + separator + " " : "-") + second;
            }

            return scale(quantity, scaleFactor);
        } catch (NumberFormatException e) {
            return quantity;
        }
    }

    private String scale(String quantity, float scaleFactor) {
        quantity = quantity.trim();

        if (isMixedInteger(quantity)) {
            return scaleMixedInteger(quantity, scaleFactor);
        }

        if (isFraction(quantity)) {
            return scaleFraction(quantity, scaleFactor);
        }

        if (isVulgarFraction(quantity)) {
            return scaleVulgarFraction(quantity, scaleFactor);
        }

        float q = Float.parseFloat(quantity);
        return prettyPrint(q * scaleFactor);
    }

    private boolean isMixedInteger(String quantity) {
        return quantity.matches("\\d+ \\d+/\\d+");
    }

    private String scaleMixedInteger(String quantity, float scaleFactor) {
        String[] mixedParts = quantity.split(" ");

        String[] rat = mixedParts[1].split("/");
        float fractionPart = Float.parseFloat(rat[0]) / Float.parseFloat(rat[1]);
        float f = Float.parseFloat(mixedParts[0]) + fractionPart;

        return prettyPrint(f * scaleFactor);
    }

    private boolean isFraction(String quantity) {
        return quantity.contains("/");
    }

    private String scaleFraction(String quantity, float scaleFactor) {
        String[] rat = quantity.split("/");
        float f = Float.parseFloat(rat[0]) / Float.parseFloat(rat[1]);
        return prettyPrint(f * scaleFactor);
    }

    // https://stackoverflow.com/a/26039424/5369519
    private boolean isVulgarFraction(String quantity) {
        return quantity.matches("[¼½¾⅐⅑⅒⅓⅔⅕⅖⅗⅘⅙⅚⅛⅜⅝⅞]");
    }

    private String scaleVulgarFraction(String quantity, float scaleFactor) {
        String[] fraction = Normalizer.normalize(quantity, Normalizer.Form.NFKD).split("\u2044");
        if (fraction.length == 2) {
            float f = (float) Integer.parseInt(fraction[0]) / Integer.parseInt(fraction[1]);
            return prettyPrint(f * scaleFactor);
        }
        throw new NumberFormatException();
    }

    private String prettyPrint(float f) {
        int i = (int) f;
        return f == i ? String.valueOf(i) : decimalFormat.format(f);
    }

}
