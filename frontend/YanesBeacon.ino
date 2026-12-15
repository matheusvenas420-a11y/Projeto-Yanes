#include <Arduino.h>
#include <BLEDevice.h>
#include <esp_gap_ble_api.h>

namespace {

constexpr char IDENTIFICADOR[] = "YANES-0001";
constexpr uint16_t INTERVALO_BLE = 3200;  // Cada unidade representa 0,625 ms.

esp_ble_adv_params_t parametros{};
esp_ble_adv_data_t dados{};

void tratarEvento(esp_gap_ble_cb_event_t evento, esp_ble_gap_cb_param_t* resposta) {
    if (evento == ESP_GAP_BLE_ADV_DATA_SET_COMPLETE_EVT) {
        if (resposta->adv_data_cmpl.status != ESP_BT_STATUS_SUCCESS) {
            Serial.printf("Erro ao configurar o anuncio BLE (%d).\n", resposta->adv_data_cmpl.status);
            return;
        }

        const esp_err_t erro = esp_ble_gap_start_advertising(&parametros);
        if (erro != ESP_OK) {
            Serial.printf("Erro ao solicitar o inicio do anuncio BLE (%s).\n", esp_err_to_name(erro));
        }
    } else if (evento == ESP_GAP_BLE_ADV_START_COMPLETE_EVT) {
        if (resposta->adv_start_cmpl.status == ESP_BT_STATUS_SUCCESS) {
            Serial.printf("Beacon %s anunciando por BLE a cada 2 s.\n", IDENTIFICADOR);
        } else {
            Serial.printf("Erro ao iniciar o anuncio BLE (%d).\n", resposta->adv_start_cmpl.status);
        }
    }
}

}  // namespace

void setup() {
    Serial.begin(115200);
    BLEDevice::init(IDENTIFICADOR);
    BLEDevice::setCustomGapHandler(tratarEvento);

    parametros.adv_int_min = INTERVALO_BLE;
    parametros.adv_int_max = INTERVALO_BLE;
    parametros.adv_type = ADV_TYPE_NONCONN_IND;
    parametros.own_addr_type = BLE_ADDR_TYPE_PUBLIC;
    parametros.channel_map = ADV_CHNL_ALL;
    parametros.adv_filter_policy = ADV_FILTER_ALLOW_SCAN_ANY_CON_ANY;

    dados.include_name = true;
    dados.flag = ESP_BLE_ADV_FLAG_GEN_DISC | ESP_BLE_ADV_FLAG_BREDR_NOT_SPT;

    const esp_err_t erro = esp_ble_gap_config_adv_data(&dados);
    if (erro != ESP_OK) {
        Serial.printf("Erro ao enviar os dados do anuncio BLE (%s).\n", esp_err_to_name(erro));
    }
}

void loop() {
    delay(1000);
}
