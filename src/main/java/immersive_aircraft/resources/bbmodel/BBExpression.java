package immersive_aircraft.resources.bbmodel;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Small pure-Java arithmetic expression evaluator replacing mXparser 1:1 for the
 * expressions used in Blockbench animations: variable.&lt;name&gt;, + - * /,
 * parentheses, unary minus/plus, and numeric literals.
 * Syntax errors evaluate to Float.NaN, matching mXparser's getSyntaxStatus() == false.
 */
public final class BBExpression {
    private static final Pattern NUMERIC_LITERAL = Pattern.compile(
            "[+-]?(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?"
    );

    private final List<Token> tokens;
    private final boolean valid;
    private int position;

    private BBExpression(String source) {
        tokens = tokenize(source == null ? "" : source);
        valid = !tokens.isEmpty() && tokens.get(tokens.size() - 1).type == TokenType.END;
    }

    public static BBExpression compile(String source) {
        return new BBExpression(source);
    }

    public static float evaluate(String source, Map<String, Float> variables) {
        return compile(source).evaluate(variables);
    }

    public static boolean isNumericLiteral(String value) {
        return value != null && NUMERIC_LITERAL.matcher(value.trim()).matches();
    }

    public boolean isValid() {
        return valid;
    }

    public float evaluate(Map<String, Float> variables) {
        if (!valid) return Float.NaN;
        position = 0;
        try {
            float result = parseExpression(variables);
            if (position < tokens.size() && tokens.get(position).type != TokenType.END) {
                return Float.NaN;
            }
            return result;
        } catch (RuntimeException e) {
            return Float.NaN;
        }
    }

    private float parseExpression(Map<String, Float> variables) {
        float value = parseTerm(variables);
        while (peek().type == TokenType.PLUS || peek().type == TokenType.MINUS) {
            TokenType op = next().type;
            float right = parseTerm(variables);
            value = op == TokenType.PLUS ? value + right : value - right;
        }
        return value;
    }

    private float parseTerm(Map<String, Float> variables) {
        float value = parseUnary(variables);
        while (peek().type == TokenType.STAR || peek().type == TokenType.SLASH) {
            TokenType op = next().type;
            float right = parseUnary(variables);
            value = op == TokenType.STAR ? value * right : value / right;
        }
        return value;
    }

    private float parseUnary(Map<String, Float> variables) {
        if (peek().type == TokenType.PLUS) {
            next();
            return parseUnary(variables);
        }
        if (peek().type == TokenType.MINUS) {
            next();
            return -parseUnary(variables);
        }
        return parsePrimary(variables);
    }

    private float parsePrimary(Map<String, Float> variables) {
        Token token = next();
        if (token.type == TokenType.NUMBER) {
            return Float.parseFloat(token.text);
        }
        if (token.type == TokenType.IDENTIFIER) {
            String name = token.text;
            if (name.equals("variable") && peek().type == TokenType.DOT) {
                next();
                Token variableName = next();
                if (variableName.type != TokenType.IDENTIFIER) {
                    throw new IllegalArgumentException("Expected variable name after 'variable.'");
                }
                name = variableName.text;
            }
            Float value = variables == null ? null : variables.get(name);
            return value == null ? 0.0f : value;
        }
        if (token.type == TokenType.LPAREN) {
            float value = parseExpression(variables);
            if (next().type != TokenType.RPAREN) {
                throw new IllegalArgumentException("Missing closing parenthesis");
            }
            return value;
        }
        throw new IllegalArgumentException("Unexpected token: " + token.text);
    }

    private Token peek() {
        return position < tokens.size() ? tokens.get(position) : tokens.get(tokens.size() - 1);
    }

    private Token next() {
        Token token = peek();
        if (position < tokens.size() - 1) position++;
        return token;
    }

    private static List<Token> tokenize(String source) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        int length = source.length();
        while (i < length) {
            char c = source.charAt(i);
            if (Character.isWhitespace(c)) {
                i++;
                continue;
            }
            if (c == '+' || c == '-' || c == '*' || c == '/' || c == '(' || c == ')' || c == '.') {
                TokenType type;
                switch (c) {
                    case '+': type = TokenType.PLUS; break;
                    case '-': type = TokenType.MINUS; break;
                    case '*': type = TokenType.STAR; break;
                    case '/': type = TokenType.SLASH; break;
                    case '(': type = TokenType.LPAREN; break;
                    case ')': type = TokenType.RPAREN; break;
                    default: type = TokenType.DOT; break;
                }
                tokens.add(new Token(type, String.valueOf(c)));
                i++;
                continue;
            }
            if (Character.isDigit(c) || (c == '.' && i + 1 < length && Character.isDigit(source.charAt(i + 1)))) {
                int start = i;
                while (i < length && Character.isDigit(source.charAt(i))) i++;
                if (i < length && source.charAt(i) == '.') {
                    i++;
                    while (i < length && Character.isDigit(source.charAt(i))) i++;
                }
                if (i < length && (source.charAt(i) == 'e' || source.charAt(i) == 'E')) {
                    int expStart = i;
                    i++;
                    if (i < length && (source.charAt(i) == '+' || source.charAt(i) == '-')) i++;
                    if (i < length && Character.isDigit(source.charAt(i))) {
                        while (i < length && Character.isDigit(source.charAt(i))) i++;
                    } else {
                        i = expStart;
                    }
                }
                tokens.add(new Token(TokenType.NUMBER, source.substring(start, i)));
                continue;
            }
            if (Character.isLetter(c) || c == '_') {
                int start = i;
                while (i < length && (Character.isLetterOrDigit(source.charAt(i)) || source.charAt(i) == '_')) i++;
                tokens.add(new Token(TokenType.IDENTIFIER, source.substring(start, i)));
                continue;
            }
            // Unknown character -> invalid expression
            return new ArrayList<>();
        }
        tokens.add(new Token(TokenType.END, ""));
        return tokens;
    }

    private enum TokenType {
        NUMBER, IDENTIFIER, DOT, PLUS, MINUS, STAR, SLASH, LPAREN, RPAREN, END
    }

    private static final class Token {
        final TokenType type;
        final String text;

        Token(TokenType type, String text) {
            this.type = type;
            this.text = text;
        }

        @Override
        public String toString() {
            return type + "(" + text + ")";
        }
    }
}
