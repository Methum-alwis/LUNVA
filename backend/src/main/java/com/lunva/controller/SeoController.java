package com.lunva.controller;

import com.lunva.entity.Product;
import com.lunva.service.CategoryService;
import com.lunva.service.ProductService;
import com.lunva.service.PayHereService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

/**
 * Generates a live XML sitemap for search engines covering the LUNVA storefront,
 * MEN/WOMEN collections, 10 canonical departments, and all PUBLISHED verified products.
 */
@RestController
public class SeoController {

    @Autowired
    private ProductService eventService;

    @Autowired
    private PayHereService payHereService;

    @GetMapping(value = "/sitemap.xml", produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> sitemapXml() {
        String baseUrl = payHereService != null ? payHereService.getPublicBaseUrl() : "https://lunva.lk";
        String today = LocalDate.now().toString();

        StringBuilder xml = new StringBuilder(4096);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");

        appendUrl(xml, baseUrl + "/", today, "daily", "1.0");
        appendUrl(xml, baseUrl + "/events", today, "daily", "0.9");
        appendUrl(xml, baseUrl + "/events?gender=WOMEN", today, "daily", "0.9");
        appendUrl(xml, baseUrl + "/events?gender=MEN", today, "daily", "0.9");
        appendUrl(xml, baseUrl + "/about", today, "monthly", "0.6");
        appendUrl(xml, baseUrl + "/contact", today, "monthly", "0.6");

        for (String cat : CategoryService.CANONICAL_CATEGORIES) {
            String encoded = URLEncoder.encode(cat, StandardCharsets.UTF_8);
            appendUrl(xml, baseUrl + "/events?category=" + encoded, today, "weekly", "0.8");
        }

        List<Product> published = eventService.getAllEvents().stream()
                .filter(e -> e.getId() != null && e.isPublished() && !e.isNeedsImage())
                .toList();
        for (Product e : published) {
            appendUrl(xml, baseUrl + "/events/" + e.getId(), today, "weekly", "0.8");
        }

        xml.append("</urlset>\n");
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_XML)
                .body(xml.toString());
    }

    private static void appendUrl(StringBuilder sb, String loc, String lastmod, String freq, String priority) {
        sb.append("  <url>\n");
        sb.append("    <loc>").append(escapeXml(loc)).append("</loc>\n");
        sb.append("    <lastmod>").append(lastmod).append("</lastmod>\n");
        sb.append("    <changefreq>").append(freq).append("</changefreq>\n");
        sb.append("    <priority>").append(priority).append("</priority>\n");
        sb.append("  </url>\n");
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }
}
