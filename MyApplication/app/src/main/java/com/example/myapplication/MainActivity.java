package com.example.myapplication;

import android.Manifest;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends AppCompatActivity {

    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    // Accepts: "TEMP: 21.95 C" OR "TEMP: -3.10 C"
    private static final Pattern TEMP_PATTERN =
            Pattern.compile("(-?\\d+(?:\\.\\d+)?)");

    private MainViewModel viewModel;
    private ForecastAdapter forecastAdapter;

    // Views
    private EditText etCity;
    private Button btnSearch;
    private TextView tvCity, tvWeather, tvTemp;
    private Button btnConnect;
    private TextView tvBtStatus, tvEmbeddedTemp;
    private RecyclerView rvForecast;
    private ProgressBar progressBar;
    private MaterialCardView weatherCard;

    // Bluetooth
    private BluetoothSocket mSocket;
    private Thread btThread;

    private final ActivityResultLauncher<Intent> requestEnableBluetoothLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
                if (result.getResultCode() == RESULT_OK) {
                    startBluetoothFlow();
                } else {
                    updateBluetoothStatus(getString(R.string.bt_status_disabled),
                            ContextCompat.getColor(this, R.color.bt_status_disconnected));
                    Toast.makeText(this, R.string.bt_required_message, Toast.LENGTH_SHORT).show();
                }
            });

    private final ActivityResultLauncher<String[]> requestBluetoothPermissionsLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), permissions -> {
                boolean allGranted = true;
                for (Boolean isGranted : permissions.values()) {
                    if (!isGranted) {
                        allGranted = false;
                        break;
                    }
                }

                if (allGranted) {
                    startBluetoothFlow();
                } else {
                    Toast.makeText(this, R.string.bt_permission_required_message, Toast.LENGTH_LONG).show();
                }
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        viewModel = new ViewModelProvider(this).get(MainViewModel.class);

        bindViews();
        setupRecyclerView();
        setupObservers();

        btnSearch.setOnClickListener(v -> viewModel.searchWeather(etCity.getText().toString()));
        btnConnect.setOnClickListener(v -> startBluetoothFlow());

        String lastCity = viewModel.getLastCity();
        if (lastCity != null && !lastCity.isEmpty()) {
            etCity.setText(lastCity);
            viewModel.searchWeather(lastCity);
        }

        updateBluetoothStatus(getString(R.string.bt_status_disconnected),
                ContextCompat.getColor(this, R.color.bt_status_disconnected));
    }

    private void bindViews() {
        etCity = findViewById(R.id.et_city);
        btnSearch = findViewById(R.id.btn_search);
        tvCity = findViewById(R.id.tv_city);
        tvWeather = findViewById(R.id.tv_weather);
        tvTemp = findViewById(R.id.tv_temp);
        btnConnect = findViewById(R.id.btn_connect);
        tvBtStatus = findViewById(R.id.tv_bt_status);
        tvEmbeddedTemp = findViewById(R.id.tv_embedded_temp);
        rvForecast = findViewById(R.id.rv_forecast);
        progressBar = findViewById(R.id.progress_bar);
        weatherCard = findViewById(R.id.weather_card);
    }

    private void setupRecyclerView() {
        rvForecast.setLayoutManager(new LinearLayoutManager(this));
        forecastAdapter = new ForecastAdapter();
        rvForecast.setAdapter(forecastAdapter);
    }

    private void setupObservers() {
        viewModel.getCurrentWeather().observe(this, weather -> {
            if (weather != null) {
                tvCity.setText(getString(R.string.city_format, weather.name));
                if (weather.weather != null && !weather.weather.isEmpty()) {
                    tvWeather.setText(getString(R.string.weather_format, weather.weather.get(0).description));
                } else {
                    tvWeather.setText(getString(R.string.weather_not_available));
                }
                if (weather.main != null) {
                    tvTemp.setText(getString(R.string.temp_format, weather.main.temp));
                } else {
                    tvTemp.setText(getString(R.string.temp_not_available));
                }
            }
        });

        viewModel.getForecast().observe(this, forecast -> {
            if (forecast != null && forecast.list != null) {
                forecastAdapter.submitList(forecast.list);
            }
        });

        viewModel.getErrorMessage().observe(this, error -> {
            if (error != null) {
                Toast.makeText(this, error, Toast.LENGTH_SHORT).show();
            }
        });

        viewModel.getIsLoading().observe(this, isLoading -> {
            if (isLoading != null) {
                progressBar.setVisibility(isLoading ? View.VISIBLE : View.GONE);
                weatherCard.setVisibility(isLoading ? View.GONE : View.VISIBLE);
            }
        });
    }

    private void startBluetoothFlow() {
        BluetoothAdapter bluetoothAdapter = BluetoothAdapter.getDefaultAdapter();
        if (bluetoothAdapter == null) {
            updateBluetoothStatus(getString(R.string.bt_status_not_supported),
                    ContextCompat.getColor(this, R.color.bt_status_disconnected));
            return;
        }
        if (!hasBluetoothPermissions()) {
            requestBluetoothPermissions();
            return;
        }
        if (!bluetoothAdapter.isEnabled()) {
            Intent enableBtIntent = new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE);
            requestEnableBluetoothLauncher.launch(enableBtIntent);
            return;
        }
        showPairedDevicesDialog(bluetoothAdapter);
    }

    private boolean hasBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
                    && ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED;
        } else {
            return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        }
    }

    private void requestBluetoothPermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            requestBluetoothPermissionsLauncher.launch(
                    new String[]{Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN}
            );
        } else {
            requestBluetoothPermissionsLauncher.launch(new String[]{Manifest.permission.ACCESS_FINE_LOCATION});
        }
    }

    private void showPairedDevicesDialog(BluetoothAdapter adapter) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, R.string.bt_permission_missing_connect, Toast.LENGTH_SHORT).show();
            return;
        }

        Set<BluetoothDevice> pairedDevices = adapter.getBondedDevices();
        if (pairedDevices == null || pairedDevices.isEmpty()) {
            Toast.makeText(this, R.string.bt_no_paired_devices, Toast.LENGTH_SHORT).show();
            return;
        }

        ArrayList<String> deviceNames = new ArrayList<>();
        final ArrayList<BluetoothDevice> devices = new ArrayList<>(pairedDevices);

        for (BluetoothDevice device : devices) {
            String name = (device.getName() != null) ? device.getName() : getString(R.string.bt_unknown_device);
            deviceNames.add(name + "\n" + device.getAddress());
        }

        ArrayAdapter<String> adapterList = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, deviceNames);

        new AlertDialog.Builder(this)
                .setTitle(R.string.bt_select_device_title)
                .setAdapter(adapterList, (dialog, which) -> {
                    BluetoothDevice selected = devices.get(which);
                    String name = (selected.getName() != null) ? selected.getName() : getString(R.string.bt_unknown_device);
                    updateBluetoothStatus(getString(R.string.bt_status_connecting, name),
                            ContextCompat.getColor(this, R.color.bt_status_connecting));
                    connectToDevice(selected);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void connectToDevice(BluetoothDevice device) {
        closeBluetoothConnection();

        btThread = new Thread(() -> {
            BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
            if (adapter != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED) {
                    return;
                }
                adapter.cancelDiscovery();
            }

            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                    runOnUiThread(() -> updateBluetoothStatus(getString(R.string.bt_permission_missing_connect),
                            ContextCompat.getColor(this, R.color.bt_status_disconnected)));
                    return;
                }

                mSocket = device.createRfcommSocketToServiceRecord(SPP_UUID);
                mSocket.connect();

                String devName = (device.getName() != null) ? device.getName() : getString(R.string.bt_unknown_device);
                runOnUiThread(() -> updateBluetoothStatus(getString(R.string.bt_status_connected, devName),
                        ContextCompat.getColor(this, R.color.bt_status_connected)));

                InputStream in = mSocket.getInputStream();

                StringBuilder buffer = new StringBuilder();
                byte[] data = new byte[256];

                while (!Thread.currentThread().isInterrupted()) {
                    int n = in.read(data);
                    if (n == -1) break;

                    String chunk = new String(data, 0, n, StandardCharsets.UTF_8);
                    buffer.append(chunk);

                    int idx;
                    while ((idx = buffer.indexOf("\n")) != -1) {
                        String line = buffer.substring(0, idx).trim(); // removes \r too
                        buffer.delete(0, idx + 1);

                        // Parse a number anywhere in the line (handles "TEMP: 21.95 C" and "21.95")
                        Double parsedTemp = parseFirstDouble(line);
                        if (parsedTemp != null) {
                            double temp = parsedTemp;
                            runOnUiThread(() -> tvEmbeddedTemp.setText(
                                    getString(R.string.embedded_temp_format, temp)
                            ));
                        } else {
                            // optional: show raw line for debugging
                            // runOnUiThread(() -> Toast.makeText(this, "RX: " + line, Toast.LENGTH_SHORT).show());
                        }
                    }
                }

            } catch (IOException e) {
                runOnUiThread(() -> updateBluetoothStatus(getString(R.string.bt_status_connection_failed),
                        ContextCompat.getColor(this, R.color.bt_status_disconnected)));
            } finally {
                closeBluetoothConnection();
            }
        });

        btThread.start();
    }

    private Double parseFirstDouble(String s) {
        if (s == null) return null;
        Matcher m = TEMP_PATTERN.matcher(s);
        if (m.find()) {
            try {
                return Double.parseDouble(m.group(1));
            } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private void closeBluetoothConnection() {
        if (btThread != null) {
            btThread.interrupt();
            btThread = null;
        }
        if (mSocket != null) {
            try { mSocket.close(); } catch (IOException ignored) {}
            mSocket = null;
        }
        runOnUiThread(() -> updateBluetoothStatus(getString(R.string.bt_status_disconnected),
                ContextCompat.getColor(this, R.color.bt_status_disconnected)));
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        closeBluetoothConnection();
    }

    private void updateBluetoothStatus(String text, int color) {
        tvBtStatus.setText(text);
        tvBtStatus.setTextColor(color);
    }
}
