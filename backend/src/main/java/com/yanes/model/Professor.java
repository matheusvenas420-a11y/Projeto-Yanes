package com.yanes.model;

import com.google.cloud.Timestamp;

public record Professor(String id, String matricula, String nome, boolean ativo, Timestamp criadoEm) {
}
