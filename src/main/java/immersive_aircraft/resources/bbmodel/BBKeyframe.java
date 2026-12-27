package immersive_aircraft.resources.bbmodel;

import com.google.gson.JsonObject;
import immersive_aircraft.util.math.Vector3f;

import java.util.Locale;
import java.util.Map;

/**
 * 1.12.2 port of upstream BBKeyframe, with the pure-Java BBExpression evaluator
 * replacing mXparser. Only numeric literals are cached as constants.
 */
public class BBKeyframe {
    public final BBAnimator.Channel channel;
    public final float time;
    public final BBExpression[] expressions;
    private final float[] constants = {Float.NaN, Float.NaN, Float.NaN};
    private final String[] sources = new String[3];

    public BBKeyframe(JsonObject element) {
        this.channel = BBAnimator.Channel.valueOf(element.getAsJsonPrimitive("channel").getAsString().toUpperCase(Locale.ROOT));
        this.time = element.getAsJsonPrimitive("time").getAsFloat();
        this.expressions = new BBExpression[3];
        JsonObject point = element.getAsJsonArray("data_points").get(0).getAsJsonObject();
        compileExpression(point, "x", 0);
        compileExpression(point, "y", 1);
        compileExpression(point, "z", 2);
    }

    private void compileExpression(JsonObject point, String axis, int index) {
        String value = point.getAsJsonPrimitive(axis).getAsString();
        sources[index] = value;
        BBExpression expression = BBExpression.compile(value);
        expressions[index] = expression;
        // Only numeric literals are cached; other expressions depend on changing state.
        if (expression.isValid() && BBExpression.isNumericLiteral(value)) {
            constants[index] = expression.evaluate(BBAnimationVariables.snapshot());
        }
    }

    public Vector3f evaluate() {
        return evaluate(BBAnimationVariables.snapshot());
    }

    public Vector3f evaluate(Map<String, Float> variables) {
        return new Vector3f(
                calculate(0, variables),
                calculate(1, variables),
                calculate(2, variables)
        );
    }

    private float calculate(int index, Map<String, Float> variables) {
        if (!Float.isNaN(constants[index])) {
            return constants[index];
        }
        return expressions[index].evaluate(variables);
    }

    public String source(int index) {
        return sources[index];
    }
}
