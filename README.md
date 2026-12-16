# Infinite Numbers

A Kotlin multiplatform library providing arbitrary-precision numeric types with support for integers, rational numbers, and real numbers.

## Features

### Number Types

- **IntegerNumber**: Arbitrary-precision integers
- **RationalNumber**: Arbitrary-precision rational numbers represented as irreducible fractions (numerator/denominator)
- **RealNumber**: Real numbers with precise interval arithmetic and lazy evaluation

### Arithmetic Operations

- **Basic operations**: Addition, subtraction, multiplication, division
- **Powers and roots**: `pow()`, `root()`, `square()`
- **Exponents and logarithms**: `exp()`, `ln()`, `log()` with custom base
- **Comparison**: Full ordering support for rational numbers and approximate ordering support for other real numbers

### Mathematical Constants

- **e** (Euler's number): Computed via Taylor series
- **π** (Pi): Computed using Machin-like formula for high precision

### Advanced Features

- **Interval arithmetic**
- **Binary search**
- **Reverse function search**
- **Monotonic limits**
- **Series summation**
- **Evaluation caching**

### Formatting

- Multiple fraction formats:
  - `DOT`: Decimal notation (e.g., "3.(14159)")
  - `COMMA`: European notation (e.g., "3,(14159)")
  - `DIVISION`: Fraction notation (e.g., "22/7")
  - `MIXED`: Mixed number notation (e.g., "3 1/7")
- Custom radix support (base 2-36)
- Configurable precision for real numbers

## Supported Platforms

- JVM
- Android
- JS
- Wasm (wasmJs, wasmWasi)
- iOS (iosArm64, iosSimulatorArm64, iosX64)
- macOS (macosArm64)
- tvOS (tvosArm64, tvosSimulatorArm64)
- watchOS (watchosArm64, watchosDeviceArm64, watchosSimulatorArm64)
- Linux (linuxX64, linuxArm64)
- Windows (mingwX64)

## Installation

The library is published to [GitHub Packages](https://github.com/zhelenskiy/infinite-numbers/packages) as `com.zhelenskiy:infinite-numbers`.
GitHub requires authentication even for public packages, so you need a
[personal access token (classic)](https://docs.github.com/en/packages/learn-github-packages/introduction-to-github-packages#authenticating-to-github-packages)
with the `read:packages` scope.

### Kotlin Toolchain

Add this to `module.yaml`:

```yaml
repositories:
  - id: infiniteNumbers
    url: https://maven.pkg.github.com/zhelenskiy/infinite-numbers
    credentials:
      file: github.properties
      usernameKey: username
      passwordKey: password

dependencies:
  - com.zhelenskiy:infinite-numbers:0.1.0
```

Put `username=<GitHub login>` and `password=<token>` into `github.properties`, and do not commit that file.

### Gradle

```kotlin
repositories {
    mavenCentral()
    maven("https://maven.pkg.github.com/zhelenskiy/infinite-numbers") {
        credentials {
            username = providers.gradleProperty("gpr.user").get()
            password = providers.gradleProperty("gpr.key").get()
        }
    }
}

dependencies {
    implementation("com.zhelenskiy:infinite-numbers:0.1.0")
}
```

Put `gpr.user` and `gpr.key` into `~/.gradle/gradle.properties`.

## Usage

### Basic Examples

```kotlin
// Create an evaluation cache for efficient computation
context(SimpleEvaluationCache()) {
    // Integer arithmetic
    val a = IntegerNumber(5)
    val b = IntegerNumber(3)
    val sum = a + b  // 8

    // Rational numbers
    val half = RationalNumber(1, 2)
    val third = RationalNumber(1, 3)
    val result = half + third  // 5/6

    // Real numbers with arbitrary precision
    val sqrt2 = two.root(two)
    val piApprox = pi  // High-precision π

    // Mixed operations
    val mixed = a + half + sqrt2

    // Powers and roots
    val squared = IntegerNumber(3).pow(2)  // 9
    val cubeRoot = IntegerNumber(27).root(IntegerNumber(3))  // 3
    val power = two.pow(RationalNumber(3, 2))  // 2^(3/2) = 2√2
}
```

### Formatting Examples

```kotlin
val fraction = RationalNumber(22, 7)

// Different formats
fraction.toString(FractionFormat.DOT)      // "3.(142857)..."
fraction.toString(FractionFormat.COMMA)    // "3,(142857)..."
fraction.toString(FractionFormat.DIVISION) // "22/7"
fraction.toString(FractionFormat.MIXED)    // "3 1/7"

// Custom radix
val num = IntegerNumber(255)
num.toString(radix = 16)  // "ff"
num.toString(radix = 2)   // "11111111"
```

### Advanced Mathematical Operations

```kotlin
context(SimpleEvaluationCache(), RealNumberComparator) {
    // Logarithms
    val log10_100 = log(IntegerNumber(100), ten)  // 2
    val naturalLog = ln(e)  // 1

    // Real number powers
    val result = two.pow(pi)  // 2^π

    // Binary search to solve equations
    val sqrt5 = binarySearch(
        expected = IntegerNumber(5),
        searchBounds = Border.Inclusive(zero)..Border.PlusInfinity,
        function = { x: RealNumber -> x * x }
    )  // Finds x where x² = 5

    // Working with intervals
    val bounds = Border.Inclusive(one)..Border.Inclusive(ten)
}
```

### Computing Mathematical Constants with Precision

```kotlin
context(SimpleEvaluationCache(), RealNumberComparator) {
    // Round pi to 20 decimal digits
    val piRounded = pi.roundToRationalNumber(fractionDigitsCount = IntegerNumber(20))
    println(piRounded.toString(FractionFormat.DOT))
    // Output: 3.14159265358979323846

    // Round e to 20 decimal digits
    val eRounded = e.roundToRationalNumber(fractionDigitsCount = IntegerNumber(20))
    println(eRounded.toString(FractionFormat.DOT))
    // Output: 2.71828182845904523536

    // Combine constants: e^π rounded to 20 digits
    val ePowerPi = e.pow(pi)
    val ePowerPiRounded = ePowerPi.roundToRationalNumber(fractionDigitsCount = IntegerNumber(20))
    println(ePowerPiRounded.toString(FractionFormat.DOT))
    // Output: 23.14069263277926900573

    // Compute π + e rounded to 20 digits
    val piPlusE = pi + e
    val piPlusERounded = piPlusE.roundToRationalNumber(fractionDigitsCount = IntegerNumber(20))
    println(piPlusERounded.toString(FractionFormat.DOT))
    // Output: 5.85987448204883847382
}
```

### Number Construction

```kotlin
// From integers
val int1 = IntegerNumber(42)
val int2 = IntegerNumber(Long.MAX_VALUE)

// From strings
val large = IntegerNumber("123456789012345678901234567890")

// Rationals from numerator and denominator
val rational = RationalNumber(numerator = IntegerNumber(22), denominator = IntegerNumber(7))

// Simplified constructor
val half = RationalNumber(1, 2)
val half1 = one / 2

// From primitive types
val fromInt = IntegerNumber(100)
val fromLong = IntegerNumber(1000L)
```

### Context Parameters

The library uses Kotlin's context parameters for managing computation state:

- **`EvaluationCache`**: Required for arithmetic operations with real numbers, provides memoization
- **`Comparator<RealNumber>`**: Required for comparison operations on real numbers, infinite sequences and limits

```kotlin
// Create contexts once and reuse
val cache = SimpleEvaluationCache()
val comparator = realNumberApproximateComparator(ten.pow(-20))

context(cache, comparator) {
    // All operations here benefit from caching and comparison
    val result = computeComplexExpression()
}
```

## Building

This project uses the [Kotlin Toolchain](https://kotlin-toolchain.org) (formerly Amper). Use the provided `kotlin` script (`kotlin.bat` on Windows):

```bash
./kotlin build                       # build all platforms
./kotlin test --platform jvm         # run the tests on the JVM
./kotlin test --platform macosArm64  # or another platform: android, iosSimulatorArm64, linuxX64, mingwX64, ...
```

The JS and Wasm tests run in Node.js:

```bash
./kotlin task :infinite-numbers:linkJsTest
./kotlin build --platform wasmJs --platform wasmWasi
node .github/run-web-tests.mjs js wasmJs wasmWasi
```

Avoid `./kotlin test` without `--platform`. It also starts the browser runner for wasmJs, which stops after 30 seconds
and, if a parent directory contains a `package.json`, installs its npm packages there.

## Releasing

1. Set the new version in `settings.publishing.version` in `module.yaml` and in the installation instructions above.
2. Commit and push the change, then push a matching tag, for example `git tag v0.1.0 && git push origin v0.1.0`.

GitHub Actions then runs the tests and publishes all platforms to GitHub Packages.
