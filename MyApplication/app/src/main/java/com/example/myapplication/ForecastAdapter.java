package com.example.myapplication;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.example.myapplication.model.ForecastResponse;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Objects;

public class ForecastAdapter extends ListAdapter<ForecastResponse.ListItem, ForecastAdapter.ForecastViewHolder> {

    public ForecastAdapter() {
        super(DIFF_CALLBACK);
    }

    private static final DiffUtil.ItemCallback<ForecastResponse.ListItem> DIFF_CALLBACK =
            new DiffUtil.ItemCallback<>() {
                @Override
                public boolean areItemsTheSame(@NonNull ForecastResponse.ListItem oldItem, @NonNull ForecastResponse.ListItem newItem) {
                    return oldItem.dt == newItem.dt;
                }

                @Override
                public boolean areContentsTheSame(@NonNull ForecastResponse.ListItem oldItem, @NonNull ForecastResponse.ListItem newItem) {
                    if (oldItem.main.temp != newItem.main.temp) return false;
                    boolean oldHasWeather = oldItem.weather != null && !oldItem.weather.isEmpty();
                    boolean newHasWeather = newItem.weather != null && !newItem.weather.isEmpty();
                    if (oldHasWeather != newHasWeather) return false;
                    if (oldHasWeather) {
                        String oldDesc = oldItem.weather.get(0).description;
                        String newDesc = newItem.weather.get(0).description;
                        return Objects.equals(oldDesc, newDesc);
                    }
                    return true; // Neither has weather
                }
            };

    @NonNull
    @Override
    public ForecastViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.list_item_forecast, parent, false);
        return new ForecastViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ForecastViewHolder holder, int position) {
        ForecastResponse.ListItem item = getItem(position);
        holder.bind(item);
    }

    public static class ForecastViewHolder extends RecyclerView.ViewHolder {
        private final TextView dateTextView;
        private final TextView weatherTextView;
        private final TextView tempTextView;
        private final SimpleDateFormat outputFormat;

        public ForecastViewHolder(@NonNull View itemView) {
            super(itemView);
            dateTextView = itemView.findViewById(R.id.tv_forecast_date);
            weatherTextView = itemView.findViewById(R.id.tv_forecast_weather);
            tempTextView = itemView.findViewById(R.id.tv_forecast_temp);
            outputFormat = new SimpleDateFormat("EEE, MMM d, HH:mm", Locale.getDefault());
        }

        public void bind(ForecastResponse.ListItem item) {
            if (item == null) return;

            Context context = itemView.getContext();

            if (item.dt > 0) {
                Date date = new Date(item.dt * 1000L);
                dateTextView.setText(outputFormat.format(date));
            } else {
                dateTextView.setText(context.getString(R.string.date_not_available));
            }

            if (item.weather != null && !item.weather.isEmpty()) {
                weatherTextView.setText(context.getString(R.string.weather_format, item.weather.get(0).description));
            } else {
                weatherTextView.setText(context.getString(R.string.weather_not_available));
            }

            if (item.main != null) {
                tempTextView.setText(context.getString(R.string.temp_format, item.main.temp));
            } else {
                tempTextView.setText(context.getString(R.string.temp_not_available));
            }
        }
    }
}
