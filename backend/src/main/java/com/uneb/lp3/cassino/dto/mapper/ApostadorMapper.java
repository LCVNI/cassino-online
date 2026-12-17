package com.uneb.lp3.cassino.dto.mapper;

import com.uneb.lp3.cassino.dto.ApostadorRequestDTO;
import com.uneb.lp3.cassino.dto.ApostadorResponseDTO;
import com.uneb.lp3.cassino.model.Apostador;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import org.springframework.stereotype.Component;

@Component
public class ApostadorMapper {

    public ApostadorResponseDTO toDTO(Apostador apostador) {
        return new ApostadorResponseDTO(
                apostador.getId(),
                apostador.getNome(),
                apostador.getEmail(),
                apostador.getDataNascimento(),
                apostador.getSaldo(),
                apostador.getLimiteDiario()
        );
    }

    public Apostador toEntity(ApostadorRequestDTO dto) {
        return new Apostador(
                dto.nome().trim(),
                dto.email().trim().toLowerCase(Locale.ROOT),
                dto.dataNascimento(),
                BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
        );
    }

    public void atualizarEntidade(Apostador apostador, ApostadorRequestDTO dto) {
        apostador.setNome(dto.nome().trim());
        apostador.setEmail(dto.email().trim().toLowerCase(Locale.ROOT));
        apostador.setDataNascimento(dto.dataNascimento());
    }
}
