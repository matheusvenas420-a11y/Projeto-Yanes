package com.yanes.mobile;

import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class ApiYanes {
    private static final int LIMITE_RESPOSTA = 256 * 1024;

    private ApiYanes() {
    }

    static String validarUrl(String valor, boolean permitirHttp) {
        try {
            URI uri = new URI(valor.trim());
            boolean protocoloValido = "https".equalsIgnoreCase(uri.getScheme())
                    || (permitirHttp && "http".equalsIgnoreCase(uri.getScheme()));
            if (!protocoloValido || uri.getHost() == null || uri.getUserInfo() != null || uri.getRawQuery() != null
                    || uri.getRawFragment() != null || uri.getPort() == 0 || uri.getPort() > 65535) {
                throw new IllegalArgumentException("URL base inválida.");
            }
            return uri.toASCIIString().replaceFirst("/+$", "");
        } catch (URISyntaxException erro) {
            throw new IllegalArgumentException("URL base inválida.", erro);
        }
    }

    static AgendaSala consultar(String base, String id) throws IOException, JSONException, ErroHttp {
        HttpURLConnection conexao = (HttpURLConnection) new URL(base + "/api/beacons/consulta?identificadorBLE=" + android.net.Uri.encode(id)).openConnection();
        try {
            conexao.setInstanceFollowRedirects(false);
            conexao.setConnectTimeout(6_000);
            conexao.setReadTimeout(8_000);
            conexao.setRequestProperty("Accept", "application/json");
            int status = conexao.getResponseCode();
            if (status != HttpURLConnection.HTTP_OK) {
                throw new ErroHttp(status);
            }
            try (InputStream entrada = conexao.getInputStream(); ByteArrayOutputStream saida = new ByteArrayOutputStream()) {
                byte[] bloco = new byte[4096];
                int lidos;
                while ((lidos = entrada.read(bloco)) != -1) {
                    if (saida.size() + lidos > LIMITE_RESPOSTA) {
                        throw new JSONException("Resposta maior que o limite esperado.");
                    }
                    saida.write(bloco, 0, lidos);
                }
                return AgendaSala.ler(new String(saida.toByteArray(), StandardCharsets.UTF_8), id);
            }
        } finally {
            conexao.disconnect();
        }
    }

    static final class ErroHttp extends Exception {
        final int status;

        ErroHttp(int status) {
            this.status = status;
        }
    }
}
