package real

import com.zhelenskiy.infinite.numbers.PotentiallyInfiniteRealNumberApi
import com.zhelenskiy.infinite.numbers.RealNumber
import com.zhelenskiy.infinite.numbers.cache.EvaluationCache
import com.zhelenskiy.infinite.numbers.rational.FractionFormat
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.one
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.ten
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.two
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.zero
import com.zhelenskiy.infinite.numbers.rational.RationalNumber
import com.zhelenskiy.infinite.numbers.rational.invoke
import com.zhelenskiy.infinite.numbers.utils.*
import com.zhelenskiy.infinite.numbers.utils.invoke
import java.math.BigDecimal
import java.math.MathContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@OptIn(PotentiallyInfiniteRealNumberApi::class)
class ExpLogTest : AbstractRealNumberTest() {

    /** Checks floor for every number of digits up to the length of [expected], so no digit count is a special case. */
    context(_: EvaluationCache)
    private fun assertDigits(expected: String, actual: RealNumber) {
        val digits = expected.substringAfter('.').length
        val sign = if (expected.startsWith('-')) -one else one
        val magnitude = sign * actual
        for (count in 0..digits) {
            val prefix = expected.removePrefix("-").dropLast(digits - count).removeSuffix(".")
            assertEquals(RationalNumber(prefix), magnitude.floorToRationalNumber(fractionDigitsCount = IntegerNumber(count)))
        }
    }

    private val ln2 = "0.69314718055994530941723212145817656807550013436025"
    private val ln10 = "2.30258509299404568401799145468436420760110148862877"
    private val ePowE = "15.15426224147926418976043027262991190552854853685613"
    private val ePowPi = "23.14069263277926900572908636794854738026610624260021"

    @Test
    fun knownConstants() = testImpl {
        assertDigits(ln2, ln(two))
        assertDigits("-$ln2", ln(one / 2))
        assertDigits(ln10, ln(ten))
        assertDigits("2.71828182845904523536028747135266249775724709369995", exp(one))
        assertDigits(ePowE, exp(e))
        assertDigits(ePowE, e.pow(e))
        assertDigits(ePowE, limit(e) { it.pow(it) })
        assertDigits(ePowPi, e.pow(pi))
        assertDigits("1.41421356237309504880168872420969807856967187537694", two.pow(one / 2))
    }

    @Test
    fun agreesWithDoubles() = testImpl {
        for (string in listOf("0.0000001", "0.001", "0.3", "0.5", "0.9999", "1.0001", "1.5", "2", "3", "1023", "1024", "1025", "123456789")) {
            val expected = kotlin.math.ln(string.toDouble())
            val actual = ln(RationalNumber(string)).roundToRationalNumber(fractionDigitsCount = IntegerNumber(20))
            assertEquals(expected, actual.toDouble(), 1e-13, "ln($string)")
        }
        for (string in listOf("-50", "-1.5", "-0.6931471805", "-0.0001", "0.0001", "0.6931471806", "1", "1.4", "20.25", "100")) {
            val expected = kotlin.math.exp(string.toDouble())
            val actual = exp(RationalNumber(string)).roundToRationalNumber(fractionDigitsCount = IntegerNumber(40))
            assertEquals(1.0, actual.toDouble() / expected, 1e-12, "exp($string)")
        }
    }

    private fun RationalNumber.toDouble() =
        BigDecimal(numerator.toString()).divide(BigDecimal(denominator.toString()), MathContext.DECIMAL64).toDouble()

    @Test
    fun segmentsContainExactValue() = testImpl {
        // The segments of exp(ln(x)) have to contain x at every precision
        for (x in listOf("0.000001", "0.7", "1.0000001", "2", "7/3", "1000000007").map { RationalNumber(it) }) {
            val roundTrips = listOfNotNull(
                exp(ln(x)),
                if (x < ten) ln(exp(x)) else null, // e^1000000007 does not fit in memory
                log(x * x, x) * x / 2,
            )
            for (roundTrip in roundTrips) {
                for (digits in 0..40) {
                    val (lower, upper) = contextOf<EvaluationCache>().observe(roundTrip, ten.pow(-digits))
                    assertTrue(lower.value <= x && x <= upper.value, "$x is not in [$lower, $upper]")
                }
            }
        }
    }

    @Test
    fun manyDigitsOfRationalResults() = testImpl {
        fun check(expected: RationalNumber, actual: RealNumber) {
            val count = IntegerNumber(50)
            assertEquals(expected.roundToRationalNumber(fractionDigitsCount = count), actual.roundToRationalNumber(fractionDigitsCount = count))
        }
        val hundred = IntegerNumber(100)
        check(two / 3, log(hundred, IntegerNumber(1000)))
        check(two, log(hundred, ten))
        check(-two, log(one / hundred, ten))
        check(-two, log(hundred, one / 10))
        check(one, ln(e))
        check(two, ln(e * e))
        check(-one, ln(1 / e))
        check(two, log(pi * pi, pi))
    }

    @Test
    fun rationalPowersAreExact() = testImpl {
        // floor terminates only if the result is known exactly
        fun check(expected: String, base: String, exponent: String) =
            assertEquals<RealNumber>(RationalNumber(expected), RationalNumber(base).pow(RationalNumber(exponent)))
        check("4", "8", "2/3")
        check("1/4", "8", "-2/3")
        check("4/9", "8/27", "2/3")
        check("4", "-8", "2/3")
        check("-2", "-8", "1/3")
        check("0", "0", "1/2")
        check("1", "1", "5/322560")
        check("1234567890123456789", "1524157875323883675019051998750190521", "1/2")
        assertFailsWith<IllegalArgumentException> { RationalNumber("-4").pow(one / 2) }
        assertFailsWith<IllegalArgumentException> { zero.pow(-one / 2) }
    }

    @Test
    fun realBaseWithRationalExponent() = testImpl {
        val cubeRootOfE = "1.39561242508608952862"
        assertDigits(cubeRootOfE, e.pow(one / 3))
        assertDigits("-$cubeRootOfE", (-e).pow(one / 3))
        assertFailsWith<IllegalArgumentException> { (-e).pow(one / 2) }
    }

    @Test
    fun extremeArguments() = testImpl {
        assertEquals(zero, exp(-ten.pow(30)).roundToRationalNumber(fractionDigitsCount = IntegerNumber(20)))
        assertEquals<RealNumber>(one, exp(zero))
        assertEquals<RealNumber>(zero, ln(one))
        // ln(10^1000) = 1000 * ln(10)
        assertEquals(
            RationalNumber("2302.58509299404568401799"),
            ln(ten.pow(1000)).floorToRationalNumber(fractionDigitsCount = IntegerNumber(20)),
        )
    }

    @Test
    fun illegalArguments() = testImpl {
        assertFailsWith<IllegalArgumentException> { ln(zero) }
        assertFailsWith<IllegalArgumentException> { ln(-e) }
        assertFailsWith<IllegalArgumentException> { log(two, one) }
        assertFailsWith<IllegalArgumentException> { log(two, zero) }
        assertFailsWith<IllegalArgumentException> { log(two, -two) }
        assertFailsWith<IllegalArgumentException> { log(zero, two) }
    }
}
