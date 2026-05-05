#include "mbed.h"
#include <cmath>
#include <cstdio>

// --- Thermistor on A0 ---
AnalogIn therm_in(A0);

// --- USB serial (ST-LINK Virtual COM Port) ---
// Note: USBTX/USBRX are provided by Mbed for Nucleo boards
BufferedSerial pc(USBTX, USBRX, 9600);

// --- Shield UART (Arduino pins) ---
// D1 = TX, D0 = RX for Arduino header UART on Nucleo-144 (USART6 on NUCLEO-F767ZI) :contentReference[oaicite:1]{index=1}
BufferedSerial bt(ARDUINO_UNO_D1, ARDUINO_UNO_D0, 9600);

// Thermistor constants (your style)
static constexpr float ADC_RES = 65535.0f;  // AnalogIn::read_u16() max
static constexpr float Rb      = 100000.0f; // series resistor (100k)
static constexpr float R0      = 100000.0f; // thermistor at T0 (100k)
static constexpr float T0      = 298.15f;   // 25C in Kelvin
static constexpr float K       = 273.15f;   // K offset
static constexpr float BETA    = 4250.0f;   // typical 4250

static float read_temp_c()
{
    float counts = (float)therm_in.read_u16();
    if (counts < 1.0f) counts = 1.0f; // avoid divide by zero

    float Rtherm = Rb * ((ADC_RES / counts) - 1.0f);
    float TK = 1.0f / ((std::log(Rtherm / R0) / BETA) + (1.0f / T0));
    return TK - K;
}

static void write_str(BufferedSerial &s, const char *buf, size_t len)
{
    // Blocking write (simple + reliable for debugging)
    while (len > 0) {
        ssize_t w = s.write(buf, len);
        if (w > 0) {
            buf += w;
            len -= (size_t)w;
        } else {
            ThisThread::sleep_for(5ms);
        }
    }
}

int main()
{
    // 8N1, no flow control (most BLE/UART modules expect this)
    pc.set_format(8, BufferedSerial::None, 1);
    bt.set_format(8, BufferedSerial::None, 1);

    const char head[] = "TEMP: ";

    while (true) {
        float t = read_temp_c();

        // fixed-point temp * 100 with rounding
        int t100 = (int)(t * 100.0f + (t >= 0 ? 0.5f : -0.5f));

        char msg[64];
        int n = std::snprintf(
            msg, sizeof(msg),
            "%s%d.%02d C\r\n",
            head,
            t100 / 100,
            std::abs(t100 % 100)
        );

        if (n > 0) {
            write_str(pc, msg, (size_t)n); // always visible on USB serial
            write_str(bt, msg, (size_t)n); // goes to Bluetooth UART module
        }

        ThisThread::sleep_for(1000ms);
    }
}

// #include "mbed.h"

// // USB serial console (what you call "console")
// BufferedSerial pc(USBTX, USBRX, 115200);

// // Top-right UART header (GND/VCC/TX/RX) -> use these UART pins
// // Try PA_2/PA_3 first
// BufferedSerial bt(PA_2, PA_3, 9600);

// static void write_line(BufferedSerial &s, const char *msg) {
//     s.write(msg, strlen(msg));
// }

// int main() {
//     pc.set_format(8, BufferedSerial::None, 1);
//     bt.set_format(8, BufferedSerial::None, 1);

//     const char msg_pc[] = "PC_OK\r\n";
//     const char msg_bt[] = "BT_OK\r\n";

//     while (true) {
//         write_line(pc, msg_pc);   // should appear on USB console @115200
//         write_line(bt, msg_bt);   // should appear in PuTTY BT @9600
//         ThisThread::sleep_for(500ms);
//     }
// }
