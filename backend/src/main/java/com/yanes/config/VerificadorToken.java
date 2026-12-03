package com.yanes.config;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;

import org.springframework.stereotype.Component;

@Component
public class VerificadorToken {

    public Identidade verificar(String token) throws FirebaseAuthException {
        var identidade = FirebaseAuth.getInstance().verifyIdToken(token, true);
        return new Identidade(identidade.getUid(), identidade.getName(), identidade.getEmail());
    }

    public record Identidade(String uid, String nome, String email) {
    }
}
