package io.github.kaboom420.indicators

internal fun builtIns(): List<StudyDefinition> = buildList {
    Entries("Moving averages", this).movingaverages()
    Entries("Trend", this).trend()
    Entries("Momentum", this).momentum()
    Entries("Volatility", this).volatility()
    Entries("Volume", this).volume()
    Entries("Statistics", this).statistics()
    Entries("Candlesticks", this).candlesticks()
}

private fun Entries.movingaverages() {
    add("SMA", "Simple Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(sma(int())).column()
    }
    add("EMA", "Exponential Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(ema(int())).column()
    }
    add("RMA", "Wilder Moving Average", true, period(14),
        source = Source.CLOSE) {
        align(rma(int())).column()
    }
    add("WMA", "Weighted Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(wma(int())).column()
    }
    add("HMA", "Hull Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(hma(int())).column()
    }
    add("DEMA", "Double Exponential Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(dema(int())).column()
    }
    add("TEMA", "Triple Exponential Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(tema(int())).column()
    }
    add("TRIMA", "Triangular Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(trima(int())).column()
    }
    add("ZLEMA", "Zero Lag Exponential Moving Average", true, period(20),
        source = Source.CLOSE) {
        align(zlema(int())).column()
    }
    add("ALMA", "Arnaud Legoux Moving Average", true,
        period(9), factor(0.85, "Offset", 0.0, 1.0), factor(6.0, "Sigma", 0.01),
        source = Source.CLOSE) {
        align(alma(int(), number(1), number(2))).column()
    }
    add("KAMA", "Kaufman Adaptive Moving Average", true, period(10), period(2, "Fast"), period(30, "Slow"),
        source = Source.CLOSE) {
        align(kama(int(), int(1), int(2))).column()
    }
    add("T3", "Tillson T3", true, period(5), factor(0.7, "Factor", 0.0, 1.0),
        source = Source.CLOSE) {
        align(t3(int(), number(1))).column()
    }
    add("VWMA", "Volume Weighted Moving Average", true, period(20)) {
        vwma(int()).column()
    }
    add("CMA", "Cumulative Mean", true,
        source = Source.CLOSE) {
        align(cumulativeMean()).column()
    }
    add("MEDIAN", "Rolling Median", true, period(20),
        source = Source.CLOSE) {
        align(median(int())).column()
    }
    add("QUANTILE", "Rolling Quantile", true, period(20), factor(0.75, "Fraction", 0.0, 1.0),
        source = Source.CLOSE) {
        align(quantile(int(), number(1))).column()
    }
    add("LINREG", "Linear Regression", true, period(20, "Length", 2), period(0, "Offset", 0),
        source = Source.CLOSE) {
        align(linreg(int(), int(1))).column()
    }
}

private fun Entries.trend() {
    add("SUPERTREND", "Supertrend", true, period(10), factor(3.0),
        outputs = "Up|Down") {
        supertrend(int(), number(1)).trend()
    }
    add("PSAR", "Parabolic SAR", true,
        factor(0.02, "Start", 0.001, 1.0), factor(0.02, "Step", 0.001, 1.0), factor(0.2, "Max", 0.001, 1.0),
        outputs = "Up|Down", dots = setOf(0, 1)) {
        parabolicSar(number(), number(1), number(2)).trend()
    }
    add("DMI", "Directional Movement Index", false, period(14), period(14, "Smoothing"),
        outputs = "+DI|-DI|DX|ADX", levels = listOf(20.0, 40.0)) {
        dmi(int(), int(1)).map { doubleArrayOf(it.plus, it.minus, it.dx, it.adx ?: Double.NaN) }
    }
    add("ADX", "Average Directional Index", false, period(14), period(14, "Smoothing"),
        levels = listOf(20.0, 40.0)) {
        adx(int(), int(1)).column()
    }
    add("AROON", "Aroon", false, period(25),
        outputs = "Up|Down", levels = listOf(30.0, 70.0)) {
        aroon(int()).pair()
    }
    add("AROONOSC", "Aroon Oscillator", false, period(25),
        outputs = "Osc", levels = listOf(0.0)) {
        aroon(int()).map(Directions::spread).column()
    }
    add("VORTEX", "Vortex Indicator", false, period(14),
        outputs = "VI+|VI-", levels = listOf(1.0)) {
        vortex(int()).pair()
    }
    add("CHANDELIER", "Chandelier Exit", true, period(22), factor(3.0), period(22, "ATR"),
        outputs = "Long|Short") {
        chandelier(int(), number(1), int(2)).pair()
    }
    add("ICHIMOKU", "Ichimoku Cloud · aligned", true,
        period(9, "Fast"), period(26, "Base"), period(52, "Slow"), period(26, "Shift", 0),
        outputs = "Conversion|Base|Cloud high|Cloud low") {
        ichimoku(int(), int(1), int(2), int(3)).map {
            doubleArrayOf(it.conversion ?: Double.NaN, it.base ?: Double.NaN,
                it.cloudTop ?: Double.NaN, it.cloudBottom ?: Double.NaN)
        }
    }
    add("PIVOTS", "Classic Pivots · prior UTC day", true,
        outputs = "P|R1|R2|R3|S1|S2|S3") {
        sessionPivots().map { doubleArrayOf(it.pivot, it.r1, it.r2, it.r3, it.s1, it.s2, it.s3) }
    }
    add("PIVOT_HIGH", "Confirmed Pivot High", true, period(2, "Left"), period(2, "Right"),
        outputs = "High", source = Source.HIGH, dots = setOf(0)) {
        align(pivotHigh(int(), int(1))).column()
    }
    add("PIVOT_LOW", "Confirmed Pivot Low", true, period(2, "Left"), period(2, "Right"),
        outputs = "Low", source = Source.LOW, dots = setOf(0)) {
        align(pivotLow(int(), int(1))).column()
    }
    add("K_ER", "Kaufman Efficiency Ratio", false, period(10),
        source = Source.CLOSE, levels = listOf(0.5)) {
        align(efficiency(int())).column()
    }
    add("SLOPE", "Linear Regression Slope", false, period(20, "Length", 2),
        outputs = "Slope", source = Source.CLOSE, levels = listOf(0.0)) {
        align(regression(int())).map(Regression::slope).column()
    }
}

private fun Entries.momentum() {
    add("RSI", "Relative Strength Index", false, period(14),
        source = Source.CLOSE, levels = listOf(30.0, 50.0, 70.0)) {
        align(rsi(int())).column()
    }
    add("CUTLER", "Cutler RSI", false, period(14),
        source = Source.CLOSE, levels = listOf(30.0, 50.0, 70.0)) {
        align(cutlerRsi(int())).column()
    }
    add("MACD", "Moving Average Convergence Divergence", false,
        period(12, "Fast"), period(26, "Slow"), period(9, "Signal"),
        outputs = "MACD|Signal|Hist", source = Source.CLOSE, levels = listOf(0.0), bars = setOf(2)) {
        align(macd(int(), int(1), int(2))).osc()
    }
    add("PPO", "Percentage Price Oscillator", false, period(12, "Fast"), period(26, "Slow"), period(9, "Signal"),
        outputs = "PPO|Signal|Hist", source = Source.CLOSE, levels = listOf(0.0), bars = setOf(2)) {
        align(ppo(int(), int(1), int(2))).osc()
    }
    add("STOCH", "Stochastic Oscillator", false, period(14), period(3, "K"), period(3, "D"),
        outputs = "%K|%D", levels = listOf(20.0, 80.0)) {
        stoch(int(), int(1), int(2)).osc(false)
    }
    add("STOCHRSI", "Stochastic RSI", false, period(14, "RSI"), period(14, "Window"), period(3, "K"), period(3, "D"),
        outputs = "%K|%D", source = Source.CLOSE, levels = listOf(20.0, 80.0)) {
        align(stochRsi(int(), int(1), int(2), int(3))).osc(false)
    }
    add("WILLR", "Williams %R", false, period(14),
        levels = listOf(-80.0, -20.0)) {
        williamsR(int()).column()
    }
    add("CCI", "Commodity Channel Index", false, period(20), factor(0.015, "Scale", 0.001),
        source = Source.HLC3, levels = listOf(-100.0, 100.0)) {
        align(cci(int(), number(1))).column()
    }
    add("CMO", "Chande Momentum Oscillator", false, period(14),
        source = Source.CLOSE, levels = listOf(-50.0, 0.0, 50.0)) {
        align(cmo(int())).column()
    }
    add("TSI", "True Strength Index", false, period(25, "Slow"), period(13, "Fast"),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(tsi(int(), int(1))).column()
    }
    add("TRIX", "Triple Exponential Oscillator", false, period(15),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(trix(int())).column()
    }
    add("MOM", "Momentum", false, period(10),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(change(int())).column()
    }
    add("ROC", "Rate of Change", false, period(10),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(roc(int())).column()
    }
    add("AO", "Awesome Oscillator", false, period(5, "Fast"), period(34, "Slow"),
        levels = listOf(0.0), bars = setOf(0)) {
        awesome(int(), int(1)).column()
    }
    add("BOP", "Balance of Power", false,
        levels = listOf(0.0), bars = setOf(0)) {
        balanceOfPower().column()
    }
    add("COPPOCK", "Coppock Curve", false, period(14, "Long"), period(11, "Short"), period(10, "Smoothing"),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(coppock(int(), int(1), int(2))).column()
    }
    add("RVGI", "Relative Vigor Index", false, period(10),
        outputs = "RVI|Signal", levels = listOf(0.0)) {
        relativeVigor(int()).osc(false)
    }
    add("UO", "Ultimate Oscillator", false, period(7, "Fast"), period(14, "Medium"), period(28, "Slow"),
        levels = listOf(30.0, 70.0)) {
        ultimate(int(), int(1), int(2)).column()
    }
    add("DISPARITY", "Disparity Index", false, period(14),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(disparity(int())).column()
    }
}

private fun Entries.volatility() {
    add("ATR", "Average True Range", false, period(14)) {
        atr(int()).column()
    }
    add("NATR", "Normalized ATR", false, period(14)) {
        natr(int()).column()
    }
    add("TR", "True Range", false) {
        trueRange().column()
    }
    add("BB", "Bollinger Bands", true, period(20), factor(2.0, "Deviations"),
        outputs = "Basis|Upper|Lower", source = Source.CLOSE) {
        align(bollinger(int(), number(1))).channels()
    }
    add("BBW", "Bollinger Bandwidth", false, period(20), factor(2.0, "Deviations"),
        source = Source.CLOSE) {
        align(bandwidth(int(), number(1))).column()
    }
    add("BBP", "Bollinger %B", false, period(20), factor(2.0, "Deviations"),
        source = Source.CLOSE, levels = listOf(0.0, 1.0)) {
        align(percentB(int(), number(1))).column()
    }
    add("DONCHIAN", "Donchian Channels", true, period(20),
        outputs = "Middle|Upper|Lower") {
        donchian(int()).channels()
    }
    add("KELTNER", "Keltner Channels", true, period(20), factor(2.0), period(10, "ATR"),
        outputs = "Basis|Upper|Lower") {
        keltner(int(), number(1), int(2)).channels()
    }
    add("ENV", "Moving Average Envelope", true, period(20), factor(2.5, "Percent"),
        outputs = "Basis|Upper|Lower", source = Source.CLOSE) {
        align(envelope(int(), number(1))).channels()
    }
    add("CHOP", "Choppiness Index", false, period(14, "Length", 2),
        levels = listOf(38.2, 61.8)) {
        choppiness(int()).column()
    }
    add("CHV", "Chaikin Volatility", false, period(10), period(10, "Change"),
        levels = listOf(0.0)) {
        chaikinVolatility(int(), int(1)).column()
    }
    add("PARK", "Parkinson Volatility", false, period(20), factor(365.0, "Bars per year", 1.0, 10000000.0)) {
        parkinson(int(), number(1)).column()
    }
    add("HV", "Historical Volatility", false,
        period(20, "Length", 2), factor(365.0, "Bars per year", 1.0, 10000000.0),
        source = Source.CLOSE) {
        align(historicalVolatility(int(), number(1))).column()
    }
    add("ULCER", "Ulcer Index", false, period(14),
        source = Source.CLOSE) {
        align(ulcer(int())).column()
    }
    add("VR", "Volatility Ratio", false, period(5, "Fast"), period(20, "Slow"),
        source = Source.CLOSE, levels = listOf(0.0)) {
        align(volatilityRatio(int(), int(1))).column()
    }
}

private fun Entries.volume() {
    add("VOL", "Traded Volume", false,
        levels = listOf(0.0), bars = setOf(0)) {
        lag(0).on<Bar>(Bar::volume).column()
    }
    add("VWAP", "Session VWAP · typical price", true, period(24, "Hours")) {
        vwap(VolumePrice.TYPICAL) { sessionId(it.time, int().toLong() * 3_600_000L) }.column()
    }
    add("VWAP_EXACT", "Session VWAP · from turnover", true, period(24, "Hours")) {
        vwap(VolumePrice.TRADED) { sessionId(it.time, int().toLong() * 3_600_000L) }.column()
    }
    add("VWAP_BANDS", "VWAP Deviation Bands", true, factor(1.0),
        outputs = "VWAP|Upper|Lower") {
        weightedPrice().map { it.bands(number()) }.channels()
    }
    add("OBV", "On Balance Volume", false) {
        obv().column()
    }
    add("MFI", "Money Flow Index", false, period(14),
        levels = listOf(20.0, 80.0)) {
        mfi(int()).column()
    }
    add("MFV", "Money Flow Volume", false,
        levels = listOf(0.0), bars = setOf(0)) {
        moneyFlowVolume().column()
    }
    add("ADL", "Accumulation Distribution", false) {
        accumulationDistribution().column()
    }
    add("CMF", "Chaikin Money Flow", false, period(20),
        levels = listOf(0.0)) {
        cmf(int()).column()
    }
    add("CHO", "Chaikin Oscillator", false, period(3, "Fast"), period(10, "Slow"),
        levels = listOf(0.0)) {
        chaikinOscillator(int(), int(1)).column()
    }
    add("PVT", "Price Volume Trend", false) {
        pvt().column()
    }
    add("EFI", "Elder Force Index", false, period(13),
        levels = listOf(0.0)) {
        forceIndex(int()).column()
    }
    add("EOM", "Ease of Movement", false, period(14),
        levels = listOf(0.0)) {
        easeOfMovement(int()).column()
    }
    add("PVO", "Percentage Volume Oscillator", false, period(12, "Fast"), period(26, "Slow"), period(9, "Signal"),
        outputs = "PVO|Signal|Hist", levels = listOf(0.0), bars = setOf(2)) {
        volumeOscillator(int(), int(1), int(2)).osc()
    }
    add("RVOL", "Relative Volume", false, period(20),
        levels = listOf(1.0), bars = setOf(0)) {
        relativeVolume(int()).column()
    }
    add("NVI", "Negative Volume Index", false) {
        nvi().column()
    }
    add("PVI", "Positive Volume Index", false) {
        pvi().column()
    }
    add("DELTA", "Taker Volume Delta", false,
        levels = listOf(0.0), bars = setOf(0)) {
        volumeDelta().column()
    }
    add("CVD", "Cumulative Volume Delta", false,
        levels = listOf(0.0)) {
        cvd().column()
    }
}

private fun Entries.statistics() {
    add("STD", "Standard Deviation", false, period(20),
        source = Source.CLOSE) {
        align(stdev(int())).column()
    }
    add("VAR", "Rolling Variance", false, period(20),
        source = Source.CLOSE) {
        align(variance(int())).column()
    }
    add("ZSCORE", "Standard Score", false, period(20),
        source = Source.CLOSE, levels = listOf(-2.0, 0.0, 2.0)) {
        align(zScore(int())).column()
    }
    add("MAD", "Mean Absolute Deviation", false, period(20),
        source = Source.CLOSE) {
        align(meanDeviation(int())).column()
    }
    add("PCTRANK", "Percentile Rank", false, period(50),
        source = Source.CLOSE, levels = listOf(20.0, 80.0)) {
        align(percentileRank(int())).column()
    }
    add("HIGHEST", "Highest Value", true, period(20),
        source = Source.HIGH) {
        align(highest(int())).column()
    }
    add("LOWEST", "Lowest Value", true, period(20),
        source = Source.LOW) {
        align(lowest(int())).column()
    }
    add("HIGHESTBARS", "Bars Since Highest", false, period(20),
        source = Source.HIGH) {
        align(highestBars(int())).column()
    }
    add("LOWESTBARS", "Bars Since Lowest", false, period(20),
        source = Source.LOW) {
        align(lowestBars(int())).column()
    }
    add("LOG", "Log Return", false, period(1),
        source = Source.CLOSE, levels = listOf(0.0), bars = setOf(0)) {
        align(logReturn(int())).column()
    }
    add("SUM", "Rolling Sum", false, period(20),
        source = Source.CLOSE) {
        align(sum(int())).column()
    }
    add("CUM", "Cumulative Total", false,
        source = Source.CLOSE) {
        align(cumulative()).column()
    }
}

private fun Entries.candlesticks() {
    add("DOJI", "Doji", false, factor(0.1, "Fraction", 0.0, 1.0),
        outputs = "Doji", bars = setOf(0)) {
        candlePatterns(number()).map { doubleArrayOf(if (it.doji) 1.0 else 0.0) }
    }
    add("HAMMER", "Hammer and Inverted Hammer", false,
        outputs = "Shape", bars = setOf(0)) {
        candlePatterns().map { doubleArrayOf(if (it.hammer) 1.0 else if (it.invertedHammer) -1.0 else 0.0) }
    }
    add("ENGULF", "Engulfing", false,
        outputs = "Direction", levels = listOf(0.0), bars = setOf(0)) {
        candlePatterns().map { doubleArrayOf(it.engulfing.toDouble()) }
    }
    add("HARAMI", "Harami", false,
        outputs = "Direction", levels = listOf(0.0), bars = setOf(0)) {
        candlePatterns().map { doubleArrayOf(it.harami.toDouble()) }
    }
    add("INSIDE", "Inside and Outside Bars", false,
        outputs = "Shape", levels = listOf(0.0), bars = setOf(0)) {
        candlePatterns().map { doubleArrayOf(if (it.inside) 1.0 else if (it.outside) -1.0 else 0.0) }
    }
    add("MARUBOZU", "Marubozu", false,
        outputs = "Direction", levels = listOf(0.0), bars = setOf(0)) {
        candlePatterns().map { doubleArrayOf(it.marubozu.toDouble()) }
    }
}
