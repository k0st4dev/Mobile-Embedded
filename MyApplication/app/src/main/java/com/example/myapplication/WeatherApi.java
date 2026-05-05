package com.example.myapplication;

import com.example.myapplication.model.CurrentWeatherResponse;
import com.example.myapplication.model.ForecastResponse;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Query;

public interface WeatherApi {
    @GET("weather")
    Call<CurrentWeatherResponse> getCurrent(
        @Query("q") String city,
        @Query("appid") String apiKey,
        @Query("units") String units
    );

    @GET("forecast")
    Call<ForecastResponse> getForecast(
        @Query("q") String city,
        @Query("appid") String apiKey,
        @Query("units") String units
    );
}
