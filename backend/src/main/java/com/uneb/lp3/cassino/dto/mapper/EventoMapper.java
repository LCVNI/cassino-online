package com.uneb.lp3.cassino.dto.mapper;

import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.model.Evento;
import org.springframework.stereotype.Component;

@Component
public class EventoMapper {

    public EventoResponseDTO toDTO(Evento evento) {
        return new EventoResponseDTO(
                evento.getId(),
                evento.getParticipantes(),
                evento.getModalidade(),
                evento.getDataHoraInicio(),
                evento.getStatus()
        );
    }

    public Evento toEntity(EventoRequestDTO dto) {
        return new Evento(
                dto.participantes(),
                dto.modalidade(),
                dto.dataHoraInicio(),
                StatusEvento.ABERTO
        );
    }

    public void atualizarEntidade(Evento evento, EventoRequestDTO dto) {
        evento.setParticipantes(dto.participantes());
        evento.setModalidade(dto.modalidade());
        evento.setDataHoraInicio(dto.dataHoraInicio());
    }
}
