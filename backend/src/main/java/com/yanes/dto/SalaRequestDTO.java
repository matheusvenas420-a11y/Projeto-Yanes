package com.yanes.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public class SalaRequestDTO {

    @NotBlank(message = "O código é obrigatório.")
    @Size(max = 30)
    private String codigo;

    @NotBlank(message = "O nome é obrigatório.")
    @Size(max = 100)
    private String nome;

    private String bloco;
    public String identificadorBLE;

    private Integer andar;

    @Positive(message = "A capacidade deve ser maior que zero.")
    private Integer capacidade;

    private String descricao;

    public SalaRequestDTO() {
    }

    public String getCodigo() {
        return codigo;
    }

    public void setCodigo(String codigo) {
        this.codigo = codigo;
    }

    public String getNome() {
        return nome;
    }

    public void setNome(String nome) {
        this.nome = nome;
    }

    public String getBloco() {
        return bloco;
    }

    public void setBloco(String bloco) {
        this.bloco = bloco;
    }

    public Integer getAndar() {
        return andar;
    }

    public void setAndar(Integer andar) {
        this.andar = andar;
    }

    public Integer getCapacidade() {
        return capacidade;
    }

    public void setCapacidade(Integer capacidade) {
        this.capacidade = capacidade;
    }

    public String getDescricao() {
        return descricao;
    }

    public void setDescricao(String descricao) {
        this.descricao = descricao;
    }
}