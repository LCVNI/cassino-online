package com.uneb.lp3.cassino.dto.validation;

import com.uneb.lp3.cassino.dto.ApostaRequestDTO;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class ApostaRequestValidator implements ConstraintValidator<ValidApostaRequest, ApostaRequestDTO> {

    @Override
    public boolean isValid(ApostaRequestDTO dto, ConstraintValidatorContext context) {
        if (dto == null) {
            return true;
        }

        if (dto.opcaoId() == null && dto.opcaoIds() == null) {
            adicionarViolacao(context, "opcaoId", "A opção de aposta é obrigatória");
            return false;
        }

        if (dto.opcaoId() != null && dto.opcaoIds() != null) {
            adicionarViolacao(context, "opcaoIds", "Informe apenas uma opção simples ou uma lista de seleções");
            return false;
        }

        if (dto.opcaoIds() != null && dto.opcaoIds().size() < 2) {
            adicionarViolacao(context, "opcaoIds", "A aposta múltipla exige pelo menos duas seleções");
            return false;
        }

        return true;
    }

    private void adicionarViolacao(
            ConstraintValidatorContext context,
            String campo,
            String mensagem) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(mensagem)
                .addPropertyNode(campo)
                .addConstraintViolation();
    }
}
