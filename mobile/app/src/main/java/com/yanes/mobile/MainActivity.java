package com.yanes.mobile;

import android.Manifest;
import android.annotation.SuppressLint;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothManager;
import android.bluetooth.le.BluetoothLeScanner;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.StringRes;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.location.LocationManagerCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONException;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final String URL_PADRAO = BuildConfig.DEBUG ? "http://127.0.0.1:8081" : "";
    private static final String BEACON_TESTE = "YANES-0001";
    private final BuscaBle busca = new BuscaBle();
    private final ExecutorService rede = Executors.newSingleThreadExecutor();
    private String identificador;
    private Integer rssiSelecionado;
    private boolean encerrada;

    private final ActivityResultLauncher<String[]> solicitarPermissoes = registerForActivityResult(
            new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                if (temPermissoes()) {
                    iniciarBusca(true);
                } else {
                    mostrarPermissaoNegada();
                }
            });
    private final ActivityResultLauncher<Intent> solicitarBluetooth = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(), resultado -> {
                if (resultado.getResultCode() == RESULT_OK) {
                    iniciarBusca(false);
                } else {
                    mostrarBluetoothDesligado();
                }
            });

    @Override
    protected void onCreate(Bundle salvo) {
        super.onCreate(salvo);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets sistema = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            view.setPadding(sistema.left, sistema.top, sistema.right, sistema.bottom);
            return insets;
        });
        ViewCompat.setAccessibilityHeading(findViewById(R.id.titulo_aula_atual), true);
        ViewCompat.setAccessibilityHeading(findViewById(R.id.titulo_proximas), true);

        findViewById(R.id.buscar_sala).setOnClickListener(view -> iniciarBusca(true));
        findViewById(R.id.configurar_api).setOnClickListener(view -> configurarApi());
        if (BuildConfig.DEBUG) {
            View simular = findViewById(R.id.testar_beacon);
            simular.setVisibility(View.VISIBLE);
            simular.setOnClickListener(view -> consultar(BEACON_TESTE, null));
        }
        if (salvo != null && salvo.getString("beacon") != null) {
            consultar(salvo.getString("beacon"), salvo.containsKey("rssi") ? salvo.getInt("rssi") : null);
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putString("beacon", identificador);
        if (rssiSelecionado != null) {
            estado.putInt("rssi", rssiSelecionado);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (busca.parar()) {
            findViewById(R.id.sinal).setVisibility(View.GONE);
            mostrarEstado(R.string.estado_busca_interrompida, false);
        }
    }

    @Override
    protected void onDestroy() {
        encerrada = true;
        rede.shutdownNow();
        super.onDestroy();
    }

    private String[] permissoes() {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new String[]{Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT,
                        Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION}
                : new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
    }

    private boolean temPermissoes() {
        for (String permissao : permissoes()) {
            if (ContextCompat.checkSelfPermission(this, permissao) != PackageManager.PERMISSION_GRANTED) {
                return false;
            }
        }
        return true;
    }

    @SuppressLint("MissingPermission") // As permissões são verificadas antes de acessar o Bluetooth.
    private void iniciarBusca(boolean pedirAtivacao) {
        identificador = null;
        rssiSelecionado = null;
        findViewById(R.id.resultado).setVisibility(View.GONE);
        findViewById(R.id.sinal).setVisibility(View.GONE);
        BluetoothManager gerenciador = getSystemService(BluetoothManager.class);
        BluetoothAdapter adaptador = gerenciador == null ? null : gerenciador.getAdapter();
        if (adaptador == null || !getPackageManager().hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)) {
            mostrarEstado(R.string.estado_sem_ble, false);
            return;
        }
        if (!temPermissoes()) {
            solicitarPermissoes.launch(permissoes());
            return;
        }
        try {
            if (!adaptador.isEnabled()) {
                mostrarBluetoothDesligado();
                if (pedirAtivacao) {
                    solicitarBluetooth.launch(new Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE));
                }
                return;
            }
            LocationManager localizacao = getSystemService(LocationManager.class);
            if (localizacao != null && !LocationManagerCompat.isLocationEnabled(localizacao)) {
                mostrarEstado(R.string.estado_localizacao_desligada, false);
                mostrarAtalho(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                return;
            }
            BluetoothLeScanner scanner = adaptador.getBluetoothLeScanner();
            if (scanner == null) {
                mostrarEstado(R.string.estado_erro_busca, false);
                return;
            }
            mostrarEstado(R.string.estado_buscando, true);
            busca.iniciar(scanner, new BuscaBle.Ouvinte() {
                @Override
                public void recebeu(String id, int rssi) {
                    mostrarSinal(id, rssi);
                }

                @Override
                public void terminou(String id, int rssi) {
                    if (id == null) {
                        verificarFalhaBusca(adaptador, R.string.estado_sem_beacon);
                    } else {
                        consultar(id, rssi);
                    }
                }

                @Override
                public void falhou() {
                    verificarFalhaBusca(adaptador, R.string.estado_erro_busca);
                }
            });
        } catch (SecurityException erro) {
            mostrarPermissaoNegada();
        }
    }

    @SuppressLint("MissingPermission")
    private void verificarFalhaBusca(BluetoothAdapter adaptador, @StringRes int mensagem) {
        try {
            if (!temPermissoes()) {
                mostrarPermissaoNegada();
            } else if (!adaptador.isEnabled()) {
                mostrarBluetoothDesligado();
            } else {
                mostrarEstado(mensagem, false);
            }
        } catch (SecurityException erro) {
            mostrarPermissaoNegada();
        }
    }

    private void mostrarPermissaoNegada() {
        mostrarEstado(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? R.string.estado_permissao_negada : R.string.estado_permissao_antiga, false);
        mostrarAtalho(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", getPackageName(), null)));
    }

    private void mostrarBluetoothDesligado() {
        mostrarEstado(R.string.estado_bluetooth_desligado, false);
        mostrarAtalho(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS));
    }

    private void mostrarAtalho(Intent intent) {
        View botao = findViewById(R.id.abrir_ajustes);
        botao.setVisibility(View.VISIBLE);
        botao.setOnClickListener(view -> startActivity(intent));
    }

    private void consultar(String id, Integer rssi) {
        identificador = id;
        rssiSelecionado = rssi;
        findViewById(R.id.resultado).setVisibility(View.GONE);
        mostrarSinal(id, rssi);
        String base = urlApi();
        if (base.isEmpty()) {
            mostrarEstado(R.string.estado_configure_api, false);
            configurarApi();
            return;
        }
        mostrarEstado(R.string.estado_carregando, true);
        rede.execute(() -> {
            try {
                AgendaSala agenda = ApiYanes.consultar(base, id);
                publicar(() -> mostrarAgenda(agenda));
            } catch (ApiYanes.ErroHttp erro) {
                String mensagem = erro.status == HttpURLConnection.HTTP_NOT_FOUND
                        ? getString(R.string.estado_sala_desconhecida, id) : getString(R.string.estado_erro_api, erro.status);
                publicar(() -> mostrarEstado(mensagem, false));
            } catch (IOException erro) {
                publicar(() -> mostrarEstado(R.string.estado_erro_rede, false));
            } catch (JSONException erro) {
                publicar(() -> mostrarEstado(R.string.estado_resposta_invalida, false));
            }
        });
    }

    private void publicar(Runnable atualizacao) {
        runOnUiThread(() -> {
            if (!encerrada) {
                atualizacao.run();
            }
        });
    }

    private String urlApi() {
        return getPreferences(MODE_PRIVATE).getString("url_api", URL_PADRAO);
    }

    private void configurarApi() {
        EditText entrada = new EditText(this);
        entrada.setSingleLine();
        entrada.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        entrada.setHint(R.string.url_api);
        entrada.setText(urlApi());
        int margem = Math.round(24 * getResources().getDisplayMetrics().density);
        LinearLayout conteudo = new LinearLayout(this);
        conteudo.setPadding(margem, 0, margem, 0);
        conteudo.addView(entrada, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialogo = new MaterialAlertDialogBuilder(this).setTitle(R.string.url_api)
                .setView(conteudo).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.salvar, null).show();
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String base;
            try {
                base = ApiYanes.validarUrl(entrada.getText().toString(), BuildConfig.DEBUG);
            } catch (IllegalArgumentException erro) {
                entrada.setError(getString(BuildConfig.DEBUG ? R.string.url_invalida_debug : R.string.url_invalida_release));
                return;
            }
            getPreferences(MODE_PRIVATE).edit().putString("url_api", base).apply();
            dialogo.dismiss();
            if (identificador == null) {
                mostrarEstado(R.string.estado_api_configurada, false);
            } else {
                consultar(identificador, rssiSelecionado);
            }
        });
    }

    private void mostrarSinal(String id, Integer rssi) {
        TextView sinal = findViewById(R.id.sinal);
        sinal.setText(rssi == null ? getString(R.string.sinal_simulado, id) : getString(R.string.sinal_ble, id, rssi));
        sinal.setVisibility(View.VISIBLE);
    }

    private void mostrarEstado(@StringRes int mensagem, boolean ocupado) {
        mostrarEstado(getString(mensagem), ocupado);
    }

    private void mostrarEstado(String mensagem, boolean ocupado) {
        ((TextView) findViewById(R.id.estado)).setText(mensagem);
        findViewById(R.id.progresso).setVisibility(ocupado ? View.VISIBLE : View.GONE);
        findViewById(R.id.buscar_sala).setEnabled(!ocupado);
        findViewById(R.id.configurar_api).setEnabled(!ocupado);
        findViewById(R.id.testar_beacon).setEnabled(!ocupado);
        findViewById(R.id.abrir_ajustes).setVisibility(View.GONE);
    }

    private void mostrarAgenda(AgendaSala agenda) {
        ((TextView) findViewById(R.id.codigo_sala)).setText(agenda.codigo);
        ((TextView) findViewById(R.id.nome_sala)).setText(agenda.nome);
        ((TextView) findViewById(R.id.disponibilidade)).setText(agenda.disponivel ? R.string.disponivel : R.string.ocupada);
        LinearLayout atual = findViewById(R.id.aula_atual);
        atual.removeAllViews();
        if (agenda.atual == null) {
            mostrarVazio(atual, R.string.sem_aula_atual);
        } else {
            mostrarAula(atual, agenda.atual);
        }
        LinearLayout proximas = findViewById(R.id.proximas_aulas);
        proximas.removeAllViews();
        if (agenda.proximas.isEmpty()) {
            mostrarVazio(proximas, R.string.sem_proximas_aulas);
        } else {
            agenda.proximas.forEach(aula -> mostrarAula(proximas, aula));
        }
        mostrarEstado(R.string.estado_agenda, false);
        findViewById(R.id.resultado).setVisibility(View.VISIBLE);
    }

    private void mostrarVazio(LinearLayout lista, @StringRes int mensagem) {
        TextView vazio = new TextView(this);
        vazio.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodyMedium);
        vazio.setText(mensagem);
        lista.addView(vazio);
    }

    private void mostrarAula(LinearLayout lista, AgendaSala.Aula aula) {
        View linha = getLayoutInflater().inflate(R.layout.item_aula, lista, false);
        ((TextView) linha.findViewById(R.id.disciplina)).setText(aula.disciplina.isEmpty()
                ? getString(R.string.disciplina_indisponivel) : aula.disciplina);
        ((TextView) linha.findViewById(R.id.horario)).setText(getString(R.string.intervalo_aula,
                horarioLocal(aula.inicio), horarioLocal(aula.fim)));
        TextView detalhes = linha.findViewById(R.id.detalhes);
        String complementos = aula.professor.isEmpty() || aula.turma.isEmpty()
                ? aula.professor + aula.turma : aula.professor + " · " + aula.turma;
        detalhes.setText(complementos);
        detalhes.setVisibility(complementos.isEmpty() ? View.GONE : View.VISIBLE);
        lista.addView(linha);
    }

    private String horarioLocal(String iso) {
        SimpleDateFormat parser = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.ROOT);
        parser.setLenient(false);
        String semFracao = iso.replaceFirst("\\.[0-9]+(?=Z$|[+-][0-9]{2}:[0-9]{2}$)", "");
        ParsePosition posicao = new ParsePosition(0);
        Date data = parser.parse(semFracao, posicao);
        if (data == null || posicao.getIndex() != semFracao.length()) {
            return iso;
        }
        return android.text.format.DateFormat.getDateFormat(this).format(data)
                + " " + android.text.format.DateFormat.getTimeFormat(this).format(data);
    }
}
