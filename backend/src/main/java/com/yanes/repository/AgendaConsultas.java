package com.yanes.repository;

import com.google.cloud.Timestamp;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Transaction;

import java.util.concurrent.ExecutionException;

public final class AgendaConsultas {

    private AgendaConsultas() {
    }

    public static boolean agendada(DocumentSnapshot aula) {
        return "AGENDADA".equals(aula.getString("status"));
    }

    public static void bloquearDesativacao(Firestore firestore, Transaction tx, String campo, String id)
            throws InterruptedException, ExecutionException {
        Timestamp agora = Timestamp.now();
        var aulas = firestore.collection("aulas").whereEqualTo(campo, id);
        boolean emUso = tx.get(aulas).get().getDocuments().stream().filter(AgendaConsultas::agendada)
                .anyMatch(aula -> aula.getTimestamp("fim") != null && aula.getTimestamp("fim").compareTo(agora) > 0);
        if (emUso) {
            throw Banco.conflito("Cancele ou reagende as aulas em andamento ou futuras antes de desativar este cadastro.");
        }
    }
}
