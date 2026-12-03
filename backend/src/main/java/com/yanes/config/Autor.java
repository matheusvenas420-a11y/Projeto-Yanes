package com.yanes.config;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

public final class Autor {

    static final String ATRIBUTO = Autor.class.getName();

    private Autor() {
    }

    public static String atual() {
        RequestAttributes requisicao = RequestContextHolder.getRequestAttributes();
        Object usuario = requisicao == null ? null : requisicao.getAttribute(ATRIBUTO, RequestAttributes.SCOPE_REQUEST);
        return usuario instanceof String uid ? uid : "SISTEMA";
    }
}
