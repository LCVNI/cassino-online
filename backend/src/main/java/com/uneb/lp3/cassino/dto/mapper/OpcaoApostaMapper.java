package com.uneb.lp3.cassino.dto.mapper;

import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

@Component
public class OpcaoApostaMapper {

    public OpcaoApostaResponseDTO toDTO(OpcaoAposta opcao) {
        return new OpcaoApostaResponseDTO(
                opcao.getId(),
                opcao.getEvento().getId(),
                opcao.getDescricao(),
                opcao.getOdd()
        );
    }

    public OpcaoAposta toEntity(OpcaoApostaRequestDTO dto, Evento evento) {
        return new OpcaoAposta(
                evento,
                dto.descricao().trim(),
                normalizarOdd(dto.odd())
        );
    }

    public void atualizarEntidade(OpcaoAposta opcao, OpcaoApostaRequestDTO dto) {
        opcao.setDescricao(dto.descricao().trim());
        opcao.setOdd(normalizarOdd(dto.odd()));
    }

    private BigDecimal normalizarOdd(BigDecimal odd) {
        return odd.setScale(2, RoundingMode.UNNECESSARY);
    }
}
