package com.trading.api.service;

import com.trading.common.dto.RangeLevel;
import com.zerodhatech.kiteconnect.KiteConnect;
import com.zerodhatech.kiteconnect.kitehttp.exceptions.KiteException;
import com.zerodhatech.models.Quote;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Calculates VIX-based daily and weekly expected ranges
 * for NIFTY 50 and NIFTY BANK.
 *
 * Formulas (from mentor's Excel):
 *   Daily  Upper/Lower = spot ± ROUND(vix * spot / √365, 0)
 *   Weekly Upper/Lower = spot ± (vix * spot / √52)
 *
 * Inputs:
 *   spot = today's opening price of NIFTY/BANKNIFTY
 *   vix  = previous day's closing value of India VIX (as decimal, e.g. 0.15 for 15%)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RangeCalculatorService {

    private final KiteConnect kiteConnect;

    // Kite instrument tokens
    private static final String NIFTY_TOKEN     = "256265";   // NIFTY 50
    private static final String BANKNIFTY_TOKEN = "260105";   // NIFTY BANK
    private static final String VIX_TOKEN       = "264969";   // India VIX

    /**
     * Fetches live quotes and calculates ranges for NIFTY and BANKNIFTY.
     * Call this after market opens at 9:15 AM IST to get the day's ranges.
     *
     * spot = OHLC open price of NIFTY/BANKNIFTY (first candle of the day)
     * vix  = previous day VIX close (available from Kite quote)
     */
    public List<RangeLevel> calculateRanges() {
        try {
            // Fetch quotes for all three instruments in one API call
            String[] tokens = {NIFTY_TOKEN, BANKNIFTY_TOKEN, VIX_TOKEN};
            Map<String, Quote> quotes = kiteConnect.getQuote(tokens);

            Quote nifty     = quotes.get("NSE:NIFTY 50");
            Quote bankNifty = quotes.get("NSE:NIFTY BANK");
            Quote vixQuote  = quotes.get("NSE:INDIA VIX");

            if (nifty == null || bankNifty == null || vixQuote == null) {
                log.error("Could not fetch required quotes. Check instrument tokens.");
                return List.of();
            }

            // VIX is quoted as a percentage (e.g. 15.23)
            // Convert to decimal for formula (15.23 → 0.1523)
            double vix = vixQuote.ohlc.close / 100.0;

            // Spot = today's opening price
            double niftySpot     = nifty.ohlc.open;
            double bankNiftySpot = bankNifty.ohlc.open;

            log.info("Range calc inputs → NIFTY spot: {} | BANKNIFTY spot: {} | VIX: {}%",
                niftySpot, bankNiftySpot, vixQuote.ohlc.close);

            List<RangeLevel> ranges = new ArrayList<>();
            ranges.add(buildRange("NIFTY 50",   niftySpot,     vix));
            ranges.add(buildRange("NIFTY BANK",  bankNiftySpot, vix));

            return ranges;

        } catch (KiteException | IOException e) {
            log.error("Failed to fetch quotes for range calculation: {}", e.getMessage());
            throw new RuntimeException("Range calculation failed: " + e.getMessage(), e);
        }
    }

    private RangeLevel buildRange(String symbol, double spot, double vix) {
        // Daily range formula: spot ± ROUND(vix * spot / √365, 0)
        double dailyMove   = vix * spot / Math.sqrt(365);
        double dailyUpper  = Math.round(spot + dailyMove);
        double dailyLower  = Math.round(spot - dailyMove);

        // Weekly range formula: spot ± (vix * spot / √52)
        double weeklyMove  = vix * spot / Math.sqrt(52);
        double weeklyUpper = Math.round((spot + weeklyMove) * 100.0) / 100.0;
        double weeklyLower = Math.round((spot - weeklyMove) * 100.0) / 100.0;

        log.info("{} ranges → Daily: [{} - {}] | Weekly: [{} - {}]",
            symbol, dailyLower, dailyUpper, weeklyLower, weeklyUpper);

        return RangeLevel.builder()
            .symbol(symbol)
            .spot(spot)
            .vix(vix * 100)  // store as percentage for display
            .dailyUpper(dailyUpper)
            .dailyLower(dailyLower)
            .weeklyUpper(weeklyUpper)
            .weeklyLower(weeklyLower)
            .calculatedFor(LocalDate.now())
            .build();
    }
}