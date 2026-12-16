package real

import com.zhelenskiy.infinite.numbers.PotentiallyInfiniteRealNumberApi
import com.zhelenskiy.infinite.numbers.RealNumber
import com.zhelenskiy.infinite.numbers.cache.EvaluationCache
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.one
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.two
import com.zhelenskiy.infinite.numbers.rational.IntegerNumber.Companion.zero
import com.zhelenskiy.infinite.numbers.rational.RationalNumber
import com.zhelenskiy.infinite.numbers.rational.invoke
import com.zhelenskiy.infinite.numbers.utils.*
import kotlin.test.Test

public class SeriesTest : AbstractRealNumberTest() {

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun finiteSequence() = testImpl {
        val series = sequenceOf(one)
        assertEquals(series.limit { zero }, one)
    }

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun constantSequence() = testImpl {
        val series = generateSequence<RationalNumber>(one) { it }
        assertEquals(one, series.limit { zero })
    }

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun sequence() = testImpl {
        val series = generateSequence<RationalNumber>(one) { it / 2 }
        assertEquals(zero, series.limit { two.pow(-it) })
        assertEquals(two, series.sum { two.pow(-it) })
        assertEquals(zero, series.product { two.pow(-it) })
        val piSeries = series.map { it * pi }
        assertEquals(zero, piSeries.limit { two.pow(-it) * 4 })
        assertEquals(2 * pi, piSeries.sum { two.pow(-it) * 4 })
        assertEquals(zero, piSeries.product { two.pow(-it) * 4 })
    }

    private val realPi = "3.14159265358979323846264338327950288419716939937510582097494459230781640628620899862803482534211706798214808651328230664709384460955058223172535940812848111745028410270193852110555964462294895493038196"
    private val realE = "2.71828182845904523536028747135266249775724709369995957496696762772407663035354759457138217852516642742746639193200305992181741359662904357290033429526059563073813232862794349076323382988075319525101901"

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun pi() = testImpl {
        assertEquals(RationalNumber("3.14159"), pi)
        testPositiveConstant(realPi, pi)
    }

    @PotentiallyInfiniteRealNumberApi
    context(_: Comparator<RealNumber>, _: EvaluationCache)
    fun testPositiveConstant(expectedDecimalString: String, number: RealNumber) {
        val fractionalDigits = expectedDecimalString.substringAfter('.', missingDelimiterValue = "")
        val otherDigits = expectedDecimalString.dropLast(fractionalDigits.length)
        for (digitNumber in 0..fractionalDigits.length) {
            val expectedRational = RationalNumber("$otherDigits${fractionalDigits.take(digitNumber)}")
            val actualRational = number.floorToRationalNumber(fractionDigitsCount = IntegerNumber(digitNumber))
            assertEquals(expectedRational, actualRational)
        }
    }

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun e() = testImpl {
        assertEquals(RationalNumber("2.71828"), e)
        testPositiveConstant(realE, e)
    }

    @OptIn(PotentiallyInfiniteRealNumberApi::class)
    @Test
    fun ePowE() = testImpl(precision = 50) {
        val ePowE = limit(e) { it.pow(it) }
        assertEquals(
            RationalNumber("15.15426224147926418976043027262991190552854853685614"),
            ePowE.roundToRationalNumber(fractionDigitsCount = IntegerNumber(50)),
        )
    }
}
