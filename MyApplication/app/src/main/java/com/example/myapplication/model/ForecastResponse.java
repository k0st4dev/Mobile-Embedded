package com.example.myapplication.model;

import com.google.gson.annotations.SerializedName;

import java.util.List;

public class ForecastResponse {

    @SerializedName("list")
    public List<ListItem> list;

    // Inner class representing a single forecast item in the list
    public static class ListItem {

        @SerializedName("dt")
        public long dt;

        @SerializedName("main")
        public Main main;

        @SerializedName("weather")
        public List<Weather> weather;

        public static class Main {
            @SerializedName("temp")
            public double temp;
        }

        public static class Weather {
            @SerializedName("description")
            public String description;
        }
    }
}
