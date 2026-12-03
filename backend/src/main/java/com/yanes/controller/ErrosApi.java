package com.yanes.controller;

import com.google.api.gax.rpc.ApiException;
import com.google.api.gax.rpc.StatusCode;
import com.google.cloud.firestore.FirestoreException;

import java.util.concurrent.ExecutionException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice
public class ErrosApi {

    private static final Logger LOG = LoggerFactory.getLogger(ErrosApi.class);

    @ExceptionHandler(ResponseStatusException.class)
    public ProblemDetail regra(ResponseStatusException erro) {
        return erro.getBody();
    }

    @ExceptionHandler(ExecutionException.class)
    public ProblemDetail falhaBanco(ExecutionException erro) {
        for (Throwable causa = erro.getCause(); causa != null; causa = causa.getCause()) {
            if (causa instanceof ResponseStatusException regra) {
                return regra.getBody();
            }
            if (causa instanceof ApiException api && temporaria(api.getStatusCode().getCode().name())) {
                return indisponivel();
            }
            if (causa instanceof FirestoreException firestore && temporaria(firestore.getStatus().getCode().name())) {
                return indisponivel();
            }
        }
        LOG.error("Falha ao executar uma operação no Firestore", erro);
        return ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, "Não foi possível concluir a operação.");
    }

    @ExceptionHandler(InterruptedException.class)
    public ProblemDetail interrompido() {
        Thread.currentThread().interrupt();
        return indisponivel();
    }

    private static boolean temporaria(String codigo) {
        return codigo.equals(StatusCode.Code.ABORTED.name()) || codigo.equals(StatusCode.Code.UNAVAILABLE.name())
                || codigo.equals(StatusCode.Code.DEADLINE_EXCEEDED.name()) || codigo.equals(StatusCode.Code.RESOURCE_EXHAUSTED.name());
    }

    private static ProblemDetail indisponivel() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "Operação temporariamente indisponível. Tente novamente.");
    }
}
