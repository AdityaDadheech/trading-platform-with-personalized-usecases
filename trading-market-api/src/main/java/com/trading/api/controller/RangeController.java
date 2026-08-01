package com.trading.api.controller;

import com.trading.api.dto.ApiResponse;
import com.trading.api.service.RangeCalculatorService;
import com.trading.common.dto.RangeLevel;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Slf4j
@RestController
@RequestMapping("/api/v1/range")
@RequiredArgsConstructor
public class RangeController {

    private final RangeCalculatorService rangeCalculatorService;

    /**
     * Returns VIX-based daily and weekly ranges for NIFTY and BANKNIFTY.
     * Call after 9:15 AM IST when opening price is available.
     *
     * GET /api/v1/range
     */
    @GetMapping
    public ResponseEntity<ApiResponse<List<RangeLevel>>> getRanges() {
        List<RangeLevel> ranges = rangeCalculatorService.calculateRanges();
        return ResponseEntity.ok(ApiResponse.ok(ranges));
    }
}