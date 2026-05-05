package com.example.myapplication;

import android.app.Application;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.example.myapplication.model.CurrentWeatherResponse;
import com.example.myapplication.model.ForecastResponse;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class MainViewModel extends AndroidViewModel {

    private static final String PREFS_NAME = "WeatherAppPrefs";
    private static final String LAST_CITY_KEY = "last_city";

    // ✅ API KEY (hard-coded, simplest possible way)
    private static final String OWM_API_KEY = "bef7c41c705fc924f1b7a45572c070a4";

    private final WeatherApi weatherApi;
    private final SharedPreferences sharedPreferences;

    private final MutableLiveData<CurrentWeatherResponse> currentWeather = new MutableLiveData<>();
    private final MutableLiveData<ForecastResponse> forecast = new MutableLiveData<>();
    private final MutableLiveData<String> errorMessage = new MutableLiveData<>();
    private final MutableLiveData<Boolean> isLoading = new MutableLiveData<>();

    public MainViewModel(@NonNull Application application) {
        super(application);

        sharedPreferences = application.getSharedPreferences(
                PREFS_NAME,
                Application.MODE_PRIVATE
        );

        Retrofit retrofit = new Retrofit.Builder()
                .baseUrl("https://api.openweathermap.org/data/2.5/")
                .addConverterFactory(GsonConverterFactory.create())
                .build();

        weatherApi = retrofit.create(WeatherApi.class);
    }

    public LiveData<CurrentWeatherResponse> getCurrentWeather() {
        return currentWeather;
    }

    public LiveData<ForecastResponse> getForecast() {
        return forecast;
    }

    public LiveData<String> getErrorMessage() {
        return errorMessage;
    }

    public LiveData<Boolean> getIsLoading() {
        return isLoading;
    }

    public void searchWeather(String city) {
        String trimmedCity = city.trim();

        if (trimmedCity.isEmpty()) {
            errorMessage.setValue("Please enter a city");
            return;
        }

        isLoading.setValue(true);

        // ---------------- CURRENT WEATHER ----------------
        weatherApi
                .getCurrent(trimmedCity, OWM_API_KEY, "metric")
                .enqueue(new Callback<CurrentWeatherResponse>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<CurrentWeatherResponse> call,
                            @NonNull Response<CurrentWeatherResponse> response
                    ) {
                        if (response.isSuccessful() && response.body() != null) {
                            currentWeather.setValue(response.body());
                            saveLastCity(trimmedCity);
                        } else {
                            errorMessage.setValue("Weather error: " + response.message());
                        }

                        if (forecast.getValue() != null) {
                            isLoading.setValue(false);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<CurrentWeatherResponse> call,
                            @NonNull Throwable t
                    ) {
                        errorMessage.setValue("Weather failure: " + t.getMessage());
                        isLoading.setValue(false);
                    }
                });

        // ---------------- FORECAST ----------------
        weatherApi
                .getForecast(trimmedCity, OWM_API_KEY, "metric")
                .enqueue(new Callback<ForecastResponse>() {
                    @Override
                    public void onResponse(
                            @NonNull Call<ForecastResponse> call,
                            @NonNull Response<ForecastResponse> response
                    ) {
                        if (response.isSuccessful() && response.body() != null) {
                            forecast.setValue(response.body());
                        } else {
                            errorMessage.setValue("Forecast error: " + response.message());
                        }

                        if (currentWeather.getValue() != null) {
                            isLoading.setValue(false);
                        }
                    }

                    @Override
                    public void onFailure(
                            @NonNull Call<ForecastResponse> call,
                            @NonNull Throwable t
                    ) {
                        errorMessage.setValue("Forecast failure: " + t.getMessage());
                        isLoading.setValue(false);
                    }
                });
    }

    public String getLastCity() {
        return sharedPreferences.getString(LAST_CITY_KEY, null);
    }

    private void saveLastCity(String city) {
        sharedPreferences.edit()
                .putString(LAST_CITY_KEY, city)
                .apply();
    }
}

