package com.lunva.controller;

import com.lunva.dto.PaymentTrendData;
import com.lunva.dto.ReportData;
import com.lunva.service.ReportService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    @Autowired
    private ReportService reportService;

    @GetMapping("/dashboard")
    public ResponseEntity<ReportData> getDashboardData() {
        try {
            ReportData reportData = reportService.generateReport();
            return ResponseEntity.ok(reportData);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> getExecutiveOverview() {
        try {
            return ResponseEntity.ok(reportService.getExecutiveOverview());
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/sales-series")
    public ResponseEntity<Map<String, Object>> getSalesSeries(@RequestParam(defaultValue = "daily") String period) {
        try {
            return ResponseEntity.ok(reportService.getSalesTimeSeries(period));
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/payment-trends")
    public ResponseEntity<List<PaymentTrendData>> getPaymentTrends() {
        try {
            List<PaymentTrendData> trends = reportService.getPaymentTrends();
            return ResponseEntity.ok(trends);
        } catch (Exception e) {
            return ResponseEntity.internalServerError().build();
        }
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(defaultValue = "sales") String type) {
        String kind = type != null ? type.trim().toLowerCase() : "sales";
        String csv = reportService.generateCsvExport(kind);
        String filename = "lunva-" + kind + "-report-" + LocalDate.now() + ".csv";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    @GetMapping("/health")
    public ResponseEntity<String> healthCheck() {
        return ResponseEntity.ok("Report service is running");
    }
}
