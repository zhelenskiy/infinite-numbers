package com.zhelenskiy.infinite.numbers.utils

import com.ionspin.kotlin.bignum.integer.BigInteger
import com.zhelenskiy.infinite.numbers.Border.Inclusive
import com.zhelenskiy.infinite.numbers.RealNumber
import com.zhelenskiy.infinite.numbers.Segment
import com.zhelenskiy.infinite.numbers.cache.CacheInternals
import com.zhelenskiy.infinite.numbers.cache.EvaluationCache
import com.zhelenskiy.infinite.numbers.diff
import com.zhelenskiy.infinite.numbers.rangeTo
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.one
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.two
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.zero
import com.zhelenskiy.infinite.numbers.rational.RationalNumber

// Exponents and logarithms are evaluated with Taylor series in fixed-point arithmetic: a value v is stored
// as an integer v * 2^w. Every rounding error is accounted for, so the produced segments always contain the exact value.

/** Number of binary digits requested at the first approximation step; it is doubled at every following step. */
private const val INITIAL_BITS = 32

/** Exponents of two that do not fit this number of bits are not representable in memory anyway. */
private const val MAX_EXPONENT_BITS = 30

/**
 * Computes the exponential function `e^x`.
 *
 * @param x The exponent.
 * @return A [RealNumber] representing `e^x`.
 */
public fun exp(x: RealNumber): RealNumber =
    if (x == zero) one else refine { bits ->
        val (lower, upper) = x.approximate(bits)
        expSegment(lower.value, upper.value, bits)
    }

/**
 * Computes the natural logarithm of [x], which must be known to be positive: the evaluation of
 * the result does not terminate for a non-rational [x] that equals zero.
 */
internal fun lnOfPositive(x: RealNumber): RealNumber =
    if (x == one) zero else refine { bits -> lnSegment(x, bits) }

/**
 * Computes the logarithm of [x] with the given [base]. Both must be known to be positive, and [base] must not be 1.
 */
internal fun logOfPositive(x: RealNumber, base: RealNumber): RealNumber =
    if (x == one) zero else refine { bits ->
        val (baseLower, baseUpper) = lnSegment(base, bits) ?: return@refine null
        if (baseLower.value <= zero && baseUpper.value >= zero) return@refine null
        val (lower, upper) = lnSegment(x, bits) ?: return@refine null
        listOf(
            lower.value / baseLower.value, lower.value / baseUpper.value,
            upper.value / baseLower.value, upper.value / baseUpper.value,
        ).toSegment()
    }

/**
 * Computes `base^exponent` as `e^(exponent * ln(base))`. The [base] must be known to be positive.
 */
internal fun powOfPositive(base: RealNumber, exponent: RealNumber): RealNumber = refine { bits ->
    val (lnLower, lnUpper) = lnSegment(base, bits) ?: return@refine null
    val (lower, upper) = exponent.approximate(bits)
    val product = listOf(
        lnLower.value * lower.value, lnLower.value * upper.value,
        lnUpper.value * lower.value, lnUpper.value * upper.value,
    ).toSegment()
    expSegment(product.lowerBound.value, product.upperBound.value, bits)
}

/**
 * Returns the rational [degree]-th root of this positive number or `null` if the root is irrational.
 */
internal fun RationalNumber.rationalRootOrNull(degree: IntegerNumber): RationalNumber? {
    // The fraction is irreducible, so both parts must be perfect powers.
    val numeratorRoot = numerator.integerRootOrNull(degree) ?: return null
    val denominatorRoot = denominator.integerRootOrNull(degree) ?: return null
    return RationalNumber(numeratorRoot, denominatorRoot, calculateGcd = false)
}

private fun IntegerNumber.integerRootOrNull(degree: IntegerNumber): IntegerNumber? {
    if (this == one || degree == one) return this
    // 2^degree is already greater than this number
    if (degree >= IntegerNumber(storage.bitLength())) return null
    var bits = INITIAL_BITS
    while (true) {
        val (lnLower, lnUpper) = lnBounds(this, bits)
        val root = expSegment(lnLower.value / degree, lnUpper.value / degree, bits)
        if (root.diff < one) {
            val candidate = IntegerNumber(floorDiv(root.upperBound.value.numerator.storage, root.upperBound.value.denominator.storage))
            return candidate.takeIf { it >= root.lowerBound.value && it.pow(degree) == this }
        }
        bits *= 2
    }
}

/**
 * Creates a [RealNumber] from approximations of increasing precision.
 * [approximation] returns `null` when the precision is not sufficient to give any bounds.
 */
@OptIn(CacheInternals::class)
private fun refine(approximation: context(EvaluationCache) (bits: Int) -> Segment?): RealNumber = RealNumber {
    val cache = contextOf<EvaluationCache>()
    iterator {
        var bits = INITIAL_BITS
        while (true) {
            approximation(cache, bits)?.let { yield(it) }
            bits *= 2
        }
    }
}

context(cache: EvaluationCache)
private fun RealNumber.approximate(bits: Int): Segment =
    if (this is RationalNumber) Inclusive(this)..Inclusive(this) else cache.observe(this, dyadic(BigInteger.ONE, -bits))

private fun List<RationalNumber>.toSegment(): Segment = Inclusive(min())..Inclusive(max())

context(cache: EvaluationCache)
private fun lnSegment(x: RealNumber, bits: Int): Segment? {
    val (lower, upper) = x.approximate(bits)
    if (lower.value <= zero) return null
    val lowerLn = lnBounds(lower.value, bits)
    val upperLn = if (lower.value == upper.value) lowerLn else lnBounds(upper.value, bits)
    return lowerLn.lowerBound..upperLn.upperBound
}

/** An inclusive range of integers representing a fixed-point number known up to rounding errors. */
private class FixedPointRange(val lower: BigInteger, val upper: BigInteger) {
    operator fun plus(other: FixedPointRange) = FixedPointRange(lower + other.lower, upper + other.upper)

    operator fun times(factor: Int): FixedPointRange {
        val multiplier = BigInteger.fromInt(factor)
        return if (factor >= 0) FixedPointRange(lower * multiplier, upper * multiplier)
        else FixedPointRange(upper * multiplier, lower * multiplier)
    }
}

/**
 * Bounds `ln(x)` for a positive [x] with an error less than `2^-bits`.
 *
 * With `x = 2^k * m`, `1/2 < m < 2`, the result is `k * ln(2) + 2 * atanh((m - 1) / (m + 1))`.
 */
private fun lnBounds(x: RationalNumber, bits: Int): Segment {
    val numerator = x.numerator.storage
    val denominator = x.denominator.storage
    val k = numerator.bitLength() - denominator.bitLength()
    val scaledNumerator = if (k < 0) numerator shl -k else numerator
    val scaledDenominator = if (k > 0) denominator shl k else denominator

    val w = bits + bitLength(bits) + bitLength(k) + 8
    val difference = scaledNumerator - scaledDenominator
    val mantissaLn = atanh(difference.abs(), scaledNumerator + scaledDenominator, w) *
            (if (difference < BigInteger.ZERO) -2 else 2)
    val result = if (k == 0) mantissaLn else mantissaLn + ln2(w) * k
    return Inclusive(dyadic(result.lower, -w))..Inclusive(dyadic(result.upper, -w))
}

/** `ln(2) = 2 * atanh(1/3)`. */
private fun ln2(w: Int): FixedPointRange = atanh(BigInteger.ONE, BigInteger.fromInt(3), w) * 2

/**
 * Computes `atanh(z) = z + z^3/3 + z^5/5 + ...` for `z = numerator / denominator`, `0 <= z <= 1/3`.
 *
 * All the divisions round down, so the sum is a lower bound. The error of each stored power of `z` is less than 2 units,
 * so each summand adds less than 3 units of error, and the tail after the first power rounded to zero is less than 3 units.
 */
private fun atanh(numerator: BigInteger, denominator: BigInteger, w: Int): FixedPointRange {
    var power = (numerator shl w) / denominator
    val square = (power * power) shr w
    var sum = BigInteger.ZERO
    var terms = 0
    while (power > BigInteger.ZERO) {
        sum += power / BigInteger.fromInt(2 * terms + 1)
        power = (power * square) shr w
        terms++
    }
    return FixedPointRange(sum, sum + BigInteger.fromInt(3 * terms + 3))
}

/** Bounds `e^x` for all `x` in `[lower, upper]`. */
private fun expSegment(lower: RationalNumber, upper: RationalNumber, bits: Int): Segment =
    Inclusive(expBound(lower, bits, isUpper = false))..Inclusive(expBound(upper, bits, isUpper = true))

/**
 * Returns an upper or a lower bound of `e^x` that differs from the exact value by less than `2^-bits`.
 *
 * With `x = k * ln(2) + r`, `0 <= r < ln(2)`, the result is `2^k * e^r`.
 */
private fun expBound(x: RationalNumber, bits: Int, isUpper: Boolean): RationalNumber {
    if (x == zero) return one
    val numerator = x.numerator.storage
    val denominator = x.denominator.storage
    val isNegative = numerator < BigInteger.ZERO

    fun negligible(): RationalNumber = if (isUpper) dyadic(BigInteger.ONE, -bits) else zero

    if (numerator.abs().bitLength() - denominator.bitLength() >= MAX_EXPONENT_BITS) {
        if (isNegative) return negligible()
        throw ArithmeticException("Exponent is too large")
    }
    val integerPart = (numerator.abs() / denominator).intValue(exactRequired = true)
    // e^x < 2^x <= 2^-bits for such negative x
    if (isNegative && integerPart >= bits) return negligible()

    // e^x < 2^(1.5 * x), so that many additional digits are needed to keep the absolute precision
    val w = bits + bitLength(bits) + bitLength(integerPart) + 16 + (if (isNegative) 0 else integerPart + integerPart / 2 + 2)

    val scaledX = (numerator shl w).let { if (isUpper) -floorDiv(-it, denominator) else floorDiv(it, denominator) }
    val ln2 = ln2(w)
    // Such choice of the divisor makes the remainder non-negative for any rounding of ln(2) used below
    val k = floorDiv(scaledX, if (scaledX >= BigInteger.ZERO) ln2.upper else ln2.lower).intValue(exactRequired = true)
    val usedLn2 = if ((k >= 0) == isUpper) ln2.lower else ln2.upper
    val remainder = scaledX - usedLn2 * BigInteger.fromInt(k)

    // All the divisions round down, so the sum is a lower bound. The error of each summand is less than 2 units,
    // and the tail after the first summand rounded to zero is less than 8 units.
    var term = BigInteger.ONE shl w
    var sum = BigInteger.ZERO
    var terms = 0
    while (term > BigInteger.ZERO) {
        sum += term
        terms++
        term = ((term * remainder) shr w) / BigInteger.fromInt(terms)
    }
    return dyadic(if (isUpper) sum + BigInteger.fromInt(2 * terms + 8) else sum, k - w)
}

private fun bitLength(n: Int): Int = Int.SIZE_BITS - (if (n < 0) -n else n).countLeadingZeroBits()

private fun floorDiv(dividend: BigInteger, positiveDivisor: BigInteger): BigInteger {
    val quotient = dividend / positiveDivisor
    return if (dividend < BigInteger.ZERO && quotient * positiveDivisor != dividend) quotient - BigInteger.ONE else quotient
}

/** Returns an irreducible fraction equal to `mantissa * 2^exponent`. */
private fun dyadic(mantissa: BigInteger, exponent: Int): RationalNumber {
    if (mantissa == BigInteger.ZERO) return zero
    if (exponent >= 0) return IntegerNumber(mantissa shl exponent)
    val magnitude = mantissa.abs()
    var trailingZeros = 0
    while (trailingZeros < -exponent && !magnitude.bitAt(trailingZeros.toLong())) trailingZeros++
    val numerator = magnitude shr trailingZeros
    return RationalNumber(
        numerator = IntegerNumber(if (mantissa < BigInteger.ZERO) -numerator else numerator),
        denominator = IntegerNumber(BigInteger.ONE shl (-exponent - trailingZeros)),
        calculateGcd = false,
    )
}
