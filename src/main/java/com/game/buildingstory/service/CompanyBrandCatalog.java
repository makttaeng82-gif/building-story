package com.game.buildingstory.service;

import org.springframework.stereotype.Component;

import java.util.Map;

/** 기업별 모노그램과 색. 화면 장식에만 쓰고 게임 수치에는 관여하지 않는다. */
@Component
public class CompanyBrandCatalog {
    private record Brand(String monogram, String color) {
    }

    private static final Map<String, Brand> BRANDS = Map.ofEntries(
            Map.entry("bytecore", new Brand("BC", "#3b82f6")),
            Map.entry("neonsoft", new Brand("NS", "#8b5cf6")),
            Map.entry("cloudnine", new Brand("CN", "#06b6d4")),
            Map.entry("freshmill", new Brand("FM", "#22c55e")),
            Map.entry("goldenfood", new Brand("GF", "#f59e0b")),
            Map.entry("dailybrew", new Brand("DB", "#a16207")),
            Map.entry("marketway", new Brand("MW", "#ef4444")),
            Map.entry("quickbox", new Brand("QB", "#f97316")),
            Map.entry("hubstore", new Brand("HS", "#ec4899")),
            Map.entry("ironworks", new Brand("IW", "#64748b")),
            Map.entry("motorline", new Brand("ML", "#0ea5e9")),
            Map.entry("nextchem", new Brand("NC", "#14b8a6")),
            Map.entry("signalnet", new Brand("SN", "#06b6d4")),
            Map.entry("bluewave", new Brand("BW", "#3b82f6")),
            Map.entry("linktel", new Brand("LT", "#6366f1")),
            Map.entry("corevision", new Brand("CV", "#8b5cf6")),
            Map.entry("greentable", new Brand("GT", "#22c55e")),
            Map.entry("logibridge", new Brand("LB", "#f59e0b")),
            Map.entry("hanbitrobotics", new Brand("HR", "#ef4444")),
            Map.entry("orbitalnet", new Brand("ON", "#0ea5e9")),
            Map.entry("dataforge", new Brand("DF", "#14b8a6")),
            Map.entry("wellnessfood", new Brand("WF", "#84cc16")),
            Map.entry("metrocommerce", new Brand("MC", "#f97316")),
            Map.entry("solidcell", new Brand("SC", "#eab308")),
            Map.entry("skylink", new Brand("SL", "#38bdf8")),
            Map.entry("cubelogic", new Brand("CL", "#a855f7")),
            Map.entry("tastelab", new Brand("TL", "#fb7185")),
            Map.entry("pickandgo", new Brand("PG", "#f43f5e")),
            Map.entry("ecometal", new Brand("EM", "#10b981")),
            Map.entry("nexusmobile", new Brand("NM", "#6366f1")),
            Map.entry("auroralabs", new Brand("AL", "#d946ef")),
            Map.entry("player-company", new Brand("MY", "#c6a875"))
    );

    public String monogram(String stockKey) {
        return brand(stockKey).monogram();
    }

    public String color(String stockKey) {
        return brand(stockKey).color();
    }

    private Brand brand(String stockKey) {
        return BRANDS.getOrDefault(stockKey, new Brand("--", "#94a3b8"));
    }
}