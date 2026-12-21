package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.EventoRequestDTO;
import com.uneb.lp3.cassino.dto.EventoResponseDTO;
import com.uneb.lp3.cassino.dto.PageDTO;
import com.uneb.lp3.cassino.dto.mapper.EventoMapper;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.repository.EventoRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventoService {

    private final EventoRepository eventoRepository;
    private final EventoMapper eventoMapper;

    public EventoService(EventoRepository eventoRepository, EventoMapper eventoMapper) {
        this.eventoRepository = eventoRepository;
        this.eventoMapper = eventoMapper;
    }

    /**
     * Lista eventos de forma paginada com filtros opcionais no banco de dados (UC04).
     * RF02: consulta de eventos; RNF03: lógica de negócio concentrada no Service;
     * RNF14: filtros e paginação executados no banco via Spring Data JPA.
     *
     * @param status filtro opcional por status do evento
     * @param modalidade filtro opcional por trecho da modalidade (case-insensitive)
     * @param page número da página (base zero)
     * @param size quantidade máxima de elementos por página
     * @return página contendo a lista de eventos convertidos em DTO e metadados de paginação
     */
    @Transactional(readOnly = true)
    public PageDTO<EventoResponseDTO> listar(StatusEvento status, String modalidade, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id"));
        String modalidadeNormalizada = (modalidade == null || modalidade.trim().isEmpty()) ? null : modalidade.trim();

        Page<Evento> pagina;
        if (status != null && modalidadeNormalizada != null) {
            pagina = eventoRepository.findByStatusAndModalidadeContainingIgnoreCase(
                    status, modalidadeNormalizada, pageable);
        } else if (status != null) {
            pagina = eventoRepository.findByStatus(status, pageable);
        } else if (modalidadeNormalizada != null) {
            pagina = eventoRepository.findByModalidadeContainingIgnoreCase(modalidadeNormalizada, pageable);
        } else {
            pagina = eventoRepository.findAll(pageable);
        }

        List<EventoResponseDTO> conteudo = pagina.getContent().stream()
                .map(eventoMapper::toDTO)
                .toList();
        return new PageDTO<>(conteudo, pagina.getTotalElements(), pagina.getTotalPages());
    }

    /**
     * Busca um evento pelo seu identificador único (UC04).
     * RF02: consulta individual de evento; RNF03: lança exceção de domínio quando não encontrado.
     *
     * @param id identificador do evento
     * @return DTO com os dados do evento encontrado
     * @throws RegistroNaoEncontradoException se não existir evento com o id informado
     */
    @Transactional(readOnly = true)
    public EventoResponseDTO buscarPorId(Long id) {
        return eventoRepository.findById(id)
                .map(eventoMapper::toDTO)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));
    }

    /**
     * Cria um novo evento com status inicial ABERTO controlado pelo sistema (UC04).
     * RF02: cadastro de eventos; RNF03: regra no Service;
     * RNF27: ignora id/status enviados pelo cliente e define status inicial ABERTO.
     *
     * @param dto dados de entrada validados do evento
     * @return DTO do evento persistido
     */
    @Transactional
    public EventoResponseDTO criar(EventoRequestDTO dto) {
        Evento evento = eventoMapper.toEntity(dto);
        Evento salvo = eventoRepository.save(evento);
        return eventoMapper.toDTO(salvo);
    }

    /**
     * Atualiza os campos editáveis de um evento existente que ainda esteja ABERTO (UC04).
     * RF02: edição de evento; RNF03: valida existência (404) e status ABERTO (409);
     * RNF27: atualiza apenas participantes, modalidade e dataHoraInicio, preservando id e status.
     *
     * @param id identificador do evento a atualizar
     * @param dto novos dados validados do evento
     * @return DTO do evento atualizado
     * @throws RegistroNaoEncontradoException se não existir evento com o id informado
     * @throws RegraNegocioException se o evento não estiver com status ABERTO
     */
    @Transactional
    public EventoResponseDTO atualizar(Long id, EventoRequestDTO dto) {
        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        if (evento.getStatus() != StatusEvento.ABERTO) {
            throw new RegraNegocioException("Apenas eventos com status ABERTO podem ser editados");
        }

        eventoMapper.atualizarEntidade(evento, dto);
        Evento atualizado = eventoRepository.save(evento);
        return eventoMapper.toDTO(atualizado);
    }

    /**
     * Exclui um evento existente que ainda esteja com status ABERTO (UC04).
     * RF02: remoção de evento; RNF03: valida existência (404) e bloqueia exclusão de eventos não abertos (409).
     *
     * @param id identificador do evento a excluir
     * @throws RegistroNaoEncontradoException se não existir evento com o id informado
     * @throws RegraNegocioException se o evento não estiver com status ABERTO
     */
    @Transactional
    public void excluir(Long id) {
        Evento evento = eventoRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        if (evento.getStatus() != StatusEvento.ABERTO) {
            throw new RegraNegocioException("Apenas eventos com status ABERTO podem ser excluídos");
        }

        eventoRepository.delete(evento);
    }
}
