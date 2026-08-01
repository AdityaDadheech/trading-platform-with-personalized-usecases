package com.trading.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RangeLevel {
    private String symbol;           // "NIFTY 50" or "NIFTY BANK"
    private double spot;             // opening price
    private double vix;              // previous day VIX close
    private double dailyUpper;
    private double dailyLower;
    private double weeklyUpper;
    private double weeklyLower;
    private LocalDate calculatedFor;
}