package com.yanes.mobile;

import android.annotation.SuppressLint;
import android.bluetooth.le.BluetoothLeScanner;
import android.bluetooth.le.ScanCallback;
import android.bluetooth.le.ScanRecord;
import android.bluetooth.le.ScanResult;
import android.bluetooth.le.ScanSettings;
import android.os.Handler;
import android.os.Looper;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@SuppressLint("MissingPermission") // A atividade verifica as permissões antes de iniciar cada busca.
final class BuscaBle {
    private static final long DURACAO_MS = 10_000;
    private final Handler principal = new Handler(Looper.getMainLooper());
    private BluetoothLeScanner scanner;
    private ScanCallback callback;
    private Runnable tempoLimite;

    interface Ouvinte {
        void recebeu(String identificador, int rssi);
        void terminou(String identificador, int rssi);
        void falhou();
    }

    void iniciar(BluetoothLeScanner bluetoothScanner, Ouvinte ouvinte) {
        parar();
        scanner = bluetoothScanner;
        Map<String, Sinal> sinais = new HashMap<>();
        callback = new ScanCallback() {
            @Override
            public void onScanResult(int tipo, ScanResult resultado) {
                registrar(resultado);
            }

            @Override
            public void onBatchScanResults(List<ScanResult> resultados) {
                resultados.forEach(this::registrar);
            }

            private void registrar(ScanResult resultado) {
                ScanRecord anuncio = resultado.getScanRecord();
                String id = IdentificadorBeacon.doNomeAnunciado(anuncio == null ? null : anuncio.getDeviceName());
                if (id == null) {
                    return;
                }
                principal.post(() -> {
                    if (callback == this) {
                        sinais.computeIfAbsent(id, chave -> new Sinal()).adicionar(resultado.getRssi());
                        String melhor = maisForte(sinais);
                        ouvinte.recebeu(melhor, sinais.get(melhor).rssi());
                    }
                });
            }

            @Override
            public void onScanFailed(int codigo) {
                principal.post(() -> {
                    if (callback == this) {
                        parar();
                        ouvinte.falhou();
                    }
                });
            }
        };
        try {
            scanner.startScan(null, new ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .setReportDelay(0).build(), callback);
        } catch (SecurityException | IllegalStateException erro) {
            parar();
            ouvinte.falhou();
            return;
        }
        tempoLimite = () -> {
            String id = maisForte(sinais);
            parar();
            ouvinte.terminou(id, id == null ? 0 : sinais.get(id).rssi());
        };
        principal.postDelayed(tempoLimite, DURACAO_MS);
    }

    boolean parar() {
        if (callback == null) {
            return false;
        }
        if (tempoLimite != null) {
            principal.removeCallbacks(tempoLimite);
            tempoLimite = null;
        }
        ScanCallback anterior = callback;
        callback = null;
        try {
            scanner.stopScan(anterior);
        } catch (SecurityException | IllegalStateException ignorado) {
            // O Bluetooth pode ter sido desligado ou a permissão revogada durante a busca.
        } finally {
            scanner = null;
        }
        return true;
    }

    private static String maisForte(Map<String, Sinal> sinais) {
        String melhor = null;
        double maiorMedia = Double.NEGATIVE_INFINITY;
        for (Map.Entry<String, Sinal> candidato : sinais.entrySet()) {
            double media = candidato.getValue().media();
            if (media > maiorMedia || (media == maiorMedia && candidato.getKey().compareTo(melhor) < 0)) {
                melhor = candidato.getKey();
                maiorMedia = media;
            }
        }
        return melhor;
    }

    private static final class Sinal {
        private long soma;
        private int amostras;

        void adicionar(int rssi) {
            soma += rssi;
            amostras++;
        }

        double media() {
            return (double) soma / amostras;
        }

        int rssi() {
            return (int) Math.round(media());
        }
    }
}
