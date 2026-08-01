/**
 * Calculates EMA for a series of candles.
 *
 * @param candles  array of { time, open, high, low, close }
 * @param period   EMA period (9 or 15)
 * @returns        array of { time, value } for the line series
 */
export function calculateEMA(candles, period) {
  if (!candles || candles.length < period) return []

  const k = 2 / (period + 1)    // multiplier
  const result = []

  // Seed with SMA of first `period` candles
  let sum = 0
  for (let i = 0; i < period; i++) {
    sum += candles[i].close
  }
  let ema = sum / period

  // First EMA point — at index (period - 1)
  result.push({
    time:  candles[period - 1].time,
    value: parseFloat(ema.toFixed(2))
  })

  // Calculate EMA for remaining candles
  for (let i = period; i < candles.length; i++) {
    ema = (candles[i].close * k) + (ema * (1 - k))
    result.push({
      time:  candles[i].time,
      value: parseFloat(ema.toFixed(2))
    })
  }

  return result
}

/**
 * Returns the latest EMA value — useful for crossover detection.
 */
export function getLatestEMA(candles, period) {
  const ema = calculateEMA(candles, period)
  return ema.length > 0 ? ema[ema.length - 1].value : null
}

/**
 * Detects EMA crossover in the last N candles.
 * Returns 'bullish', 'bearish', or null.
 *
 * Bullish: 9 EMA crosses ABOVE 15 EMA
 * Bearish: 9 EMA crosses BELOW 15 EMA
 */
export function detectCrossover(candles, lookback = 3) {
  if (candles.length < 20) return null

  const ema9  = calculateEMA(candles, 9)
  const ema15 = calculateEMA(candles, 15)

  // Align arrays — ema15 starts later so use its length
  const len = Math.min(ema9.length, ema15.length)
  if (len < lookback + 1) return null

  // Check last `lookback` candles for a crossover
  for (let i = len - lookback; i < len - 1; i++) {
    const prev9  = ema9[i - 1]?.value
    const prev15 = ema15[i - 1]?.value
    const curr9  = ema9[i].value
    const curr15 = ema15[i].value

    if (!prev9 || !prev15) continue

    // Was below, now above → bullish crossover
    if (prev9 <= prev15 && curr9 > curr15) {
      return { type: 'bullish', time: ema9[i].time }
    }

    // Was above, now below → bearish crossover
    if (prev9 >= prev15 && curr9 < curr15) {
      return { type: 'bearish', time: ema9[i].time }
    }
  }

  return null
}

/**
 * Creates horizontal price line configs for range levels.
 * These are passed to Lightweight Charts' createPriceLine().
 */
export function buildRangeLines(rangeLevel) {
  if (!rangeLevel) return []

  return [
    {
      price: rangeLevel.dailyUpper,
      color: '#ef5350',
      lineWidth: 1,
      lineStyle: 2,       // dashed
      axisLabelVisible: true,
      title: `D-Upper ${rangeLevel.dailyUpper}`,
    },
    {
      price: rangeLevel.dailyLower,
      color: '#26a69a',
      lineWidth: 1,
      lineStyle: 2,
      axisLabelVisible: true,
      title: `D-Lower ${rangeLevel.dailyLower}`,
    },
    {
      price: rangeLevel.weeklyUpper,
      color: '#ff9800',
      lineWidth: 1,
      lineStyle: 0,       // solid
      axisLabelVisible: true,
      title: `W-Upper ${rangeLevel.weeklyUpper}`,
    },
    {
      price: rangeLevel.weeklyLower,
      color: '#2962ff',
      lineWidth: 1,
      lineStyle: 0,
      axisLabelVisible: true,
      title: `W-Lower ${rangeLevel.weeklyLower}`,
    },
  ]
}