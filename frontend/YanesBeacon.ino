// Firmware gerado pelo Sala Certa! para ESP32 Arduino Core 4.0 ou superior.
#include <Arduino.h>
#include <esp_arduino_version.h>
#include <BLE.h>

#if ESP_ARDUINO_VERSION_MAJOR < 4
#error "Atualize o pacote ESP32 by Espressif Systems para a versão 4.0 ou superior."
#endif

namespace {

constexpr char IDENTIFICADOR[] = "YANES-0001";
constexpr uint16_t INTERVALO_MS = 2000;

}

void setup() {
    Serial.begin(115200);
    const BTStatus inicio = BLE.begin(IDENTIFICADOR);
    if (inicio != BTStatus::OK) {
        Serial.printf("Falha ao iniciar BLE: %d\n", static_cast<int>(inicio));
        return;
    }

    BLEAdvertising anuncio = BLE.getAdvertising();
    anuncio.setType(BLEAdvType::NonConnectable);
    anuncio.setScanResponse(false);
    anuncio.setInterval(INTERVALO_MS, INTERVALO_MS);

    BLEAdvertisementData dados;
    dados.setFlags(BLEAdvFlag::GeneralDisc | BLEAdvFlag::BrEdrNotSupported);
    dados.setName(IDENTIFICADOR);
    anuncio.setAdvertisementData(dados);

    const BTStatus status = anuncio.start();
    if (status == BTStatus::OK) {
        Serial.printf("Beacon %s anunciando por BLE a cada 2 s.\n", IDENTIFICADOR);
    } else {
        Serial.printf("Falha ao iniciar anuncio BLE: %d\n", static_cast<int>(status));
    }
}

void loop() {
    delay(1000);
}
