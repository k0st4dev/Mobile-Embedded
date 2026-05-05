package com.example.myapplication.model;

import com.google.gson.annotations.SerializedName;

public class Main {
    @SerializedName("temp")
    public float temp;

    @SerializedName("humidity")
    public int humidity;
}
