package br.org.edu.ifrn.LojaCarro.dto;

/** Dados do cliente devolvidos ao painel administrativo (nunca expõe a senha). */
public record ClienteResponse(Long id, String nome, String email, String perfil) {
}
