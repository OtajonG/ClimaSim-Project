package com.climasim.data.models;

public class SectorData {
    public final String sector;
    public final String indicator;
    public final String country;
    public final int    year;
    public final String variable; // "historic" or "target"
    public final double value;
    public final String unit;

    public SectorData(String sector, String indicator, String country,
                      int year, String variable, double value, String unit) {
        this.sector    = sector;
        this.indicator = indicator;
        this.country   = country;
        this.year      = year;
        this.variable  = variable;
        this.value     = value;
        this.unit      = unit;
    }
}