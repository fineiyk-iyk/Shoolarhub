package com.example.domain

import kotlin.math.*

/**
 * Safe recursive-descent mathematical expression parser for the Scientific Calculator.
 * Does NOT use eval() or script engines.
 */
object ScientificCalculatorParser {

    fun evaluate(expression: String, isDegreeMode: Boolean = true): Result<Double> {
        return try {
            val sanitized = expression.trim()
            if (sanitized.isEmpty()) return Result.success(0.0)
            val tokens = tokenize(sanitized)
            val parser = Parser(tokens, isDegreeMode)
            val value = parser.parseExpression()
            if (parser.hasMore()) {
                return Result.failure(IllegalArgumentException("Unexpected token: ${parser.peek()}"))
            }
            if (value.isNaN() || value.isInfinite()) {
                return Result.failure(ArithmeticException("Math domain error"))
            }
            Result.success(value)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun formatResult(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val rounded = if (abs(value) < 1e-12) 0.0 else value
        val longVal = rounded.toLong()
        return if (abs(rounded - longVal) < 1e-10 && abs(rounded) < 1e12) {
            longVal.toString()
        } else {
            String.format(java.util.Locale.US, "%.10g", rounded)
                .replace(Regex("(\\.\\d*?[1-9])0+$"), "$1")
                .replace(Regex("\\.0+$"), "")
        }
    }

    private sealed interface Token {
        data class Number(val value: Double) : Token
        data class Identifier(val name: String) : Token
        data class Operator(val symbol: Char) : Token
        data object LeftParen : Token
        data object RightParen : Token
        data object Factorial : Token
        data object Percent : Token
    }

    private fun tokenize(input: String): List<Token> {
        val tokens = mutableListOf<Token>()
        var i = 0
        val normalized = input
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")
            .replace("√", "sqrt")

        while (i < normalized.length) {
            val ch = normalized[i]
            when {
                ch.isWhitespace() -> i++
                ch.isDigit() || ch == '.' -> {
                    val start = i
                    var hasDot = ch == '.'
                    i++
                    while (i < normalized.length) {
                        val c = normalized[i]
                        if (c.isDigit()) {
                            i++
                        } else if (c == '.' && !hasDot) {
                            hasDot = true
                            i++
                        } else if ((c == 'E' || c == 'e') && i + 1 < normalized.length &&
                            (normalized[i + 1].isDigit() || normalized[i + 1] == '+' || normalized[i + 1] == '-')
                        ) {
                            // Scientific notation only if followed by digit or sign+digit
                            val afterE = normalized[i + 1]
                            if (afterE.isDigit()) {
                                i += 2
                            } else if (i + 2 < normalized.length && normalized[i + 2].isDigit()) {
                                i += 3
                            } else {
                                break
                            }
                        } else {
                            break
                        }
                    }
                    val numStr = normalized.substring(start, i)
                    val num = numStr.toDoubleOrNull()
                        ?: throw IllegalArgumentException("Invalid number: $numStr")
                    tokens.add(Token.Number(num))
                }
                ch.isLetter() -> {
                    val start = i
                    while (i < normalized.length && normalized[i].isLetter()) i++
                    val name = normalized.substring(start, i).lowercase()
                    when (name) {
                        "pi" -> tokens.add(Token.Number(PI))
                        "e" -> tokens.add(Token.Number(E))
                        else -> tokens.add(Token.Identifier(name))
                    }
                }
                ch == '(' -> {
                    // Implicit multiplication: e.g. 2(3) or )(
                    if (tokens.lastOrNull() is Token.Number ||
                        tokens.lastOrNull() is Token.RightParen ||
                        tokens.lastOrNull() is Token.Factorial ||
                        tokens.lastOrNull() is Token.Percent
                    ) {
                        tokens.add(Token.Operator('*'))
                    }
                    tokens.add(Token.LeftParen)
                    i++
                }
                ch == ')' -> {
                    tokens.add(Token.RightParen)
                    i++
                }
                ch == '!' -> {
                    tokens.add(Token.Factorial)
                    i++
                }
                ch == '%' -> {
                    tokens.add(Token.Percent)
                    i++
                }
                ch in charArrayOf('+', '-', '*', '/', '^') -> {
                    tokens.add(Token.Operator(ch))
                    i++
                }
                else -> throw IllegalArgumentException("Unsupported character: $ch")
            }
        }
        return tokens
    }

    private class Parser(
        private val tokens: List<Token>,
        private val isDegreeMode: Boolean
    ) {
        private var pos = 0

        fun hasMore(): Boolean = pos < tokens.size
        fun peek(): Token? = tokens.getOrNull(pos)

        fun parseExpression(): Double {
            var left = parseTerm()
            while (true) {
                val op = (peek() as? Token.Operator)?.symbol
                if (op == '+' || op == '-') {
                    pos++
                    val right = parseTerm()
                    left = if (op == '+') left + right else left - right
                } else {
                    break
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parsePower()
            while (true) {
                val next = peek()
                if (next is Token.Operator && (next.symbol == '*' || next.symbol == '/')) {
                    pos++
                    val right = parsePower()
                    if (next.symbol == '/') {
                        if (abs(right) < 1e-15) throw ArithmeticException("Division by zero")
                        left /= right
                    } else {
                        left *= right
                    }
                } else if (next is Token.Identifier || next is Token.LeftParen) {
                    // Implicit multiplication e.g. 2pi or 2sin(30)
                    val right = parsePower()
                    left *= right
                } else {
                    break
                }
            }
            return left
        }

        private fun parsePower(): Double {
            val base = parseUnary()
            val next = peek()
            return if (next is Token.Operator && next.symbol == '^') {
                pos++
                val exponent = parsePower() // right-associative
                base.pow(exponent)
            } else {
                base
            }
        }

        private fun parseUnary(): Double {
            val next = peek()
            if (next is Token.Operator && (next.symbol == '+' || next.symbol == '-')) {
                pos++
                val operand = parseUnary()
                return if (next.symbol == '-') -operand else operand
            }
            return parsePostfix()
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (true) {
                when (peek()) {
                    is Token.Factorial -> {
                        pos++
                        value = factorial(value)
                    }
                    is Token.Percent -> {
                        pos++
                        value /= 100.0
                    }
                    else -> break
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            return when (val token = peek()) {
                is Token.Number -> {
                    pos++
                    token.value
                }
                is Token.LeftParen -> {
                    pos++
                    val value = parseExpression()
                    if (peek() !is Token.RightParen) {
                        throw IllegalArgumentException("Missing closing parenthesis")
                    }
                    pos++
                    value
                }
                is Token.Identifier -> {
                    pos++
                    val arg = if (peek() is Token.LeftParen) {
                        pos++
                        val inside = parseExpression()
                        if (peek() !is Token.RightParen) {
                            throw IllegalArgumentException("Missing closing parenthesis for ${token.name}")
                        }
                        pos++
                        inside
                    } else {
                        parseUnary()
                    }
                    applyFunction(token.name, arg)
                }
                else -> throw IllegalArgumentException("Expected number or function")
            }
        }

        private fun applyFunction(name: String, arg: Double): Double {
            val rad = if (isDegreeMode) Math.toRadians(arg) else arg
            return when (name) {
                "sin" -> sin(rad)
                "cos" -> cos(rad)
                "tan" -> {
                    if (abs(cos(rad)) < 1e-12) throw ArithmeticException("tan undefined")
                    tan(rad)
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("asin domain [-1, 1]")
                    val res = asin(arg)
                    if (isDegreeMode) Math.toDegrees(res) else res
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw ArithmeticException("acos domain [-1, 1]")
                    val res = acos(arg)
                    if (isDegreeMode) Math.toDegrees(res) else res
                }
                "atan" -> {
                    val res = atan(arg)
                    if (isDegreeMode) Math.toDegrees(res) else res
                }
                "sqrt" -> {
                    if (arg < 0.0) throw ArithmeticException("sqrt of negative number")
                    sqrt(arg)
                }
                "log" -> {
                    if (arg <= 0.0) throw ArithmeticException("log domain > 0")
                    log10(arg)
                }
                "ln" -> {
                    if (arg <= 0.0) throw ArithmeticException("ln domain > 0")
                    ln(arg)
                }
                "exp" -> exp(arg)
                "abs" -> abs(arg)
                else -> throw IllegalArgumentException("Unknown function: $name")
            }
        }

        private fun factorial(n: Double): Double {
            if (n < 0 || n > 170 || abs(n - n.toLong()) > 1e-9) {
                throw ArithmeticException("Factorial requires non-negative integer <= 170")
            }
            var acc = 1.0
            for (k in 2..n.toInt()) acc *= k
            return acc
        }
    }
}
