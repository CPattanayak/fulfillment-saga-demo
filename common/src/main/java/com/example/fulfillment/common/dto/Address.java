package com.example.fulfillment.common.dto;

import java.io.Serializable;

public class Address implements Serializable {
    private String line1;
    private String city;
    private String country;
    private double latitude;
    private double longitude;

    public Address() {}

    public Address(String line1, String city, String country, double latitude, double longitude) {
        this.line1 = line1;
        this.city = city;
        this.country = country;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getLine1() { return line1; }
    public void setLine1(String line1) { this.line1 = line1; }
    public String getCity() { return city; }
    public void setCity(String city) { this.city = city; }
    public String getCountry() { return country; }
    public void setCountry(String country) { this.country = country; }
    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }
    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }
}
