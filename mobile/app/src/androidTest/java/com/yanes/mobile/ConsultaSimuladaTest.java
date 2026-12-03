package com.yanes.mobile;

import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import androidx.test.core.app.ActivityScenario;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeNotNull;

@RunWith(AndroidJUnit4.class)
public class ConsultaSimuladaTest {
    @Test
    public void mostraC303UsandoABaseInformadaNoTeste() {
        String base = InstrumentationRegistry.getArguments().getString("yanesApi");
        assumeNotNull(base);
        AtomicReference<String> sala = new AtomicReference<>();
        AtomicReference<String> estado = new AtomicReference<>();
        try (ActivityScenario<MainActivity> tela = ActivityScenario.launch(MainActivity.class)) {
            tela.onActivity(app -> {
                app.getPreferences(MainActivity.MODE_PRIVATE).edit().putString("url_api", base).apply();
                assertTrue(app.findViewById(R.id.testar_beacon).performClick());
            });
            long limite = SystemClock.uptimeMillis() + 16_000;
            do {
                tela.onActivity(app -> {
                    estado.set(((TextView) app.findViewById(R.id.estado)).getText().toString());
                    if (app.findViewById(R.id.resultado).getVisibility() == View.VISIBLE) {
                        sala.set(((TextView) app.findViewById(R.id.codigo_sala)).getText().toString());
                    }
                });
                if (sala.get() != null) {
                    break;
                }
                SystemClock.sleep(100);
            } while (SystemClock.uptimeMillis() < limite);
            assertEquals(estado.get(), "C303", sala.get());
        }
    }
}
