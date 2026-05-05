package com.example.myapplication;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;

public class BtSppClient {

    // Standard SPP UUID (RFCOMM Serial Port Profile)
    private static final UUID SPP_UUID =
            UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");

    private BluetoothSocket socket;
    private Thread readerThread;

    public interface Listener {
        void onConnected(BluetoothDevice device);
        void onLineReceived(String line);
        void onError(String error);
        void onDisconnected();
    }

    public void connectToPairedByNameContains(String[] nameKeywords, Listener listener) {
        BluetoothAdapter adapter = BluetoothAdapter.getDefaultAdapter();
        if (adapter == null) {
            listener.onError("Bluetooth not supported on this device.");
            return;
        }
        if (!adapter.isEnabled()) {
            listener.onError("Bluetooth is OFF. Turn it ON in settings.");
            return;
        }

        BluetoothDevice target = findBondedDevice(adapter.getBondedDevices(), nameKeywords);
        if (target == null) {
            listener.onError("Target device not paired. Pair it first in Android Settings → Bluetooth.");
            return;
        }

        new Thread(() -> {
            try {
                socket = target.createRfcommSocketToServiceRecord(SPP_UUID);
                adapter.cancelDiscovery();
                socket.connect();
                listener.onConnected(target);

                startReader(socket.getInputStream(), listener);

            } catch (IOException e) {
                listener.onError("SPP connect failed: " + e.getMessage());
                close(listener);
            }
        }).start();
    }

    private void startReader(InputStream input, Listener listener) {
        readerThread = new Thread(() -> {
            try (BufferedInputStream in = new BufferedInputStream(input)) {
                byte[] buf = new byte[256];
                StringBuilder sb = new StringBuilder();

                while (!Thread.currentThread().isInterrupted()) {
                    int n = in.read(buf);
                    if (n < 0) break;

                    sb.append(new String(buf, 0, n, StandardCharsets.UTF_8));

                    int idx;
                    while ((idx = sb.indexOf("\n")) >= 0) {
                        String line = sb.substring(0, idx).trim(); // removes \r too
                        sb.delete(0, idx + 1);

                        if (!line.isEmpty()) {
                            listener.onLineReceived(line);
                        }
                    }
                }
            } catch (IOException e) {
                listener.onError("Read error: " + e.getMessage());
            } finally {
                close(listener);
            }
        });
        readerThread.start();
    }

    private BluetoothDevice findBondedDevice(Set<BluetoothDevice> bonded, String[] keywords) {
        if (bonded == null) return null;
        for (BluetoothDevice d : bonded) {
            String name = d.getName();
            if (name == null) continue;
            for (String k : keywords) {
                if (name.toLowerCase().contains(k.toLowerCase())) return d;
            }
        }
        return null;
    }

    public void disconnect(Listener listener) {
        close(listener);
    }

    private void close(Listener listener) {
        try { if (readerThread != null) readerThread.interrupt(); } catch (Exception ignored) {}
        try { if (socket != null) socket.close(); } catch (Exception ignored) {}
        readerThread = null;
        socket = null;
        listener.onDisconnected();
    }
}