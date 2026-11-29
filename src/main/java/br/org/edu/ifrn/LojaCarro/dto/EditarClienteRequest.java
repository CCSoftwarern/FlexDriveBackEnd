package br.org.edu.ifrn.LojaCarro.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Edição de cliente: senha em branco mantém a atual. */
public record EditarClienteRequest(
        @NotBlank(message = "Informe o nome.")
        @Size(min = 2, max = 80, message = "O nome deve ter entre 2 e 80 caracteres.")
        String nome,

        @NotBlank(message = "Informe o e-mail.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 254, message = "E-mail muito longo.")
        @Pattern(regexp = "^\\S+$", message = "O e-mail não pode conter espaços.")
        String email,

        @Pattern(regexp = "^$|^.{6,72}$", message = "A senha deve ter entre 6 e 72 caracteres.")
        String senha) {
}
