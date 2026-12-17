package com.uneb.lp3.cassino.service;

import com.uneb.lp3.cassino.dto.OpcaoApostaRequestDTO;
import com.uneb.lp3.cassino.dto.OpcaoApostaResponseDTO;
import com.uneb.lp3.cassino.dto.mapper.OpcaoApostaMapper;
import com.uneb.lp3.cassino.enums.StatusEvento;
import com.uneb.lp3.cassino.exception.DadoInvalidoException;
import com.uneb.lp3.cassino.exception.RegistroNaoEncontradoException;
import com.uneb.lp3.cassino.exception.RegraNegocioException;
import com.uneb.lp3.cassino.model.Evento;
import com.uneb.lp3.cassino.model.OpcaoAposta;
import com.uneb.lp3.cassino.repository.EventoRepository;
import com.uneb.lp3.cassino.repository.OpcaoApostaRepository;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OpcaoApostaService {

    private static final BigDecimal ODD_MAXIMA = new BigDecimal("9999.99");

    private final OpcaoApostaRepository opcaoApostaRepository;
    private final EventoRepository eventoRepository;
    private final OpcaoApostaMapper opcaoApostaMapper;
    private final VerificadorApostasOpcao verificadorApostasOpcao;

    public OpcaoApostaService(
            OpcaoApostaRepository opcaoApostaRepository,
            EventoRepository eventoRepository,
            OpcaoApostaMapper opcaoApostaMapper,
            VerificadorApostasOpcao verificadorApostasOpcao) {
        this.opcaoApostaRepository = opcaoApostaRepository;
        this.eventoRepository = eventoRepository;
        this.opcaoApostaMapper = opcaoApostaMapper;
        this.verificadorApostasOpcao = verificadorApostasOpcao;
    }

    /**
     * Lista todas as opções de aposta vinculadas a um evento ordenadas por identificador (UC05).
     * RF03: consulta de opções de aposta; RNF03: valida existência do evento no Service (404).
     *
     * @param eventoId identificador do evento
     * @return lista de opções de aposta do evento convertidas em DTO
     * @throws RegistroNaoEncontradoException se não existir evento com o eventoId informado
     */
    @Transactional(readOnly = true)
    public List<OpcaoApostaResponseDTO> listarPorEvento(Long eventoId) {
        if (!eventoRepository.existsById(eventoId)) {
            throw new RegistroNaoEncontradoException(eventoId);
        }

        return opcaoApostaRepository.findByEventoIdOrderByIdAsc(eventoId).stream()
                .map(opcaoApostaMapper::toDTO)
                .toList();
    }

    /**
     * Cadastra uma nova opção de aposta para um evento com status ABERTO (UC05).
     * RF03: criação de opção de aposta; RN05: odd deve ser estritamente maior que 1,00 com até 4 inteiros e 2 decimais;
     * RNF03: valida existência do evento (404), status ABERTO (409) e unicidade de descrição no evento (409).
     *
     * @param eventoId identificador do evento ao qual a opção pertence
     * @param dto dados validados da opção de aposta
     * @return DTO da opção de aposta persistida
     * @throws DadoInvalidoException se a descrição for ausente/inválida ou a odd violar RN05/precisão
     * @throws RegistroNaoEncontradoException se não existir evento com o eventoId informado
     * @throws RegraNegocioException se o evento não estiver ABERTO ou houver descrição duplicada no evento
     */
    @Transactional
    public OpcaoApostaResponseDTO criar(Long eventoId, OpcaoApostaRequestDTO dto) {
        validarDados(dto);

        Evento evento = eventoRepository.findById(eventoId)
                .orElseThrow(() -> new RegistroNaoEncontradoException(eventoId));

        if (evento.getStatus() != StatusEvento.ABERTO) {
            throw new RegraNegocioException("Apenas eventos com status ABERTO podem receber opções de aposta");
        }

        String descricao = dto.descricao().trim();
        if (opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCase(eventoId, descricao)) {
            throw new RegraNegocioException("Já existe uma opção de aposta com esta descrição para este evento");
        }

        OpcaoAposta opcao = opcaoApostaMapper.toEntity(dto, evento);
        evento.adicionarOpcao(opcao);
        OpcaoAposta salva = opcaoApostaRepository.save(opcao);
        return opcaoApostaMapper.toDTO(salva);
    }

    /**
     * Atualiza descrição e odd de uma opção de aposta cujo evento ainda esteja ABERTO (UC05).
     * RF03: edição de opção de aposta; RN05: odd deve ser estritamente maior que 1,00 com até 4 inteiros e 2 decimais;
     * RNF03: valida existência da opção (404), status ABERTO do evento (409) e unicidade de descrição (409).
     *
     * @param id identificador da opção de aposta
     * @param dto novos dados validados da opção de aposta
     * @return DTO da opção de aposta atualizada
     * @throws DadoInvalidoException se a descrição for ausente/inválida ou a odd violar RN05/precisão
     * @throws RegistroNaoEncontradoException se não existir opção de aposta com o id informado
     * @throws RegraNegocioException se o evento não estiver ABERTO ou houver descrição duplicada no evento
     */
    @Transactional
    public OpcaoApostaResponseDTO atualizar(Long id, OpcaoApostaRequestDTO dto) {
        validarDados(dto);

        OpcaoAposta opcao = opcaoApostaRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        if (opcao.getEvento().getStatus() != StatusEvento.ABERTO) {
            throw new RegraNegocioException("Apenas opções de eventos com status ABERTO podem ser alteradas");
        }

        String descricao = dto.descricao().trim();
        if (opcaoApostaRepository.existsByEventoIdAndDescricaoIgnoreCaseAndIdNot(
                opcao.getEvento().getId(), descricao, id)) {
            throw new RegraNegocioException("Já existe uma opção de aposta com esta descrição para este evento");
        }

        opcaoApostaMapper.atualizarEntidade(opcao, dto);
        OpcaoAposta atualizada = opcaoApostaRepository.save(opcao);
        return opcaoApostaMapper.toDTO(atualizada);
    }

    /**
     * Exclui uma opção de aposta de um evento ABERTO que não possua apostas vinculadas (UC05).
     * RF03: exclusão de opção de aposta; RNF03: valida existência (404), status ABERTO do evento (409)
     * e ausência de apostas vinculadas via {@link VerificadorApostasOpcao} (409).
     *
     * @param id identificador da opção de aposta a remover
     * @throws RegistroNaoEncontradoException se não existir opção de aposta com o id informado
     * @throws RegraNegocioException se o evento não estiver ABERTO ou existirem apostas vinculadas
     */
    @Transactional
    public void excluir(Long id) {
        OpcaoAposta opcao = opcaoApostaRepository.findById(id)
                .orElseThrow(() -> new RegistroNaoEncontradoException(id));

        if (opcao.getEvento().getStatus() != StatusEvento.ABERTO) {
            throw new RegraNegocioException("Apenas opções de eventos com status ABERTO podem ser removidas");
        }

        if (verificadorApostasOpcao.possuiApostasVinculadas(id)) {
            throw new RegraNegocioException("Não é possível remover uma opção de aposta com apostas vinculadas");
        }

        opcaoApostaRepository.delete(opcao);
    }

    private void validarDados(OpcaoApostaRequestDTO dto) {
        if (dto == null) {
            throw new DadoInvalidoException("Os dados da opção de aposta são obrigatórios");
        }
        if (dto.descricao() == null || dto.descricao().trim().isEmpty()) {
            throw new DadoInvalidoException("A descrição é obrigatória");
        }
        if (dto.descricao().trim().length() > 100) {
            throw new DadoInvalidoException("A descrição deve ter no máximo 100 caracteres");
        }
        validarOdd(dto.odd());
    }

    private void validarOdd(BigDecimal odd) {
        if (odd == null || odd.compareTo(BigDecimal.ONE) <= 0) {
            throw new DadoInvalidoException("A odd deve ser maior que 1,00");
        }
        if (odd.stripTrailingZeros().scale() > 2 || odd.compareTo(ODD_MAXIMA) > 0) {
            throw new DadoInvalidoException("A odd deve ter no máximo 4 dígitos inteiros e 2 decimais");
        }
    }
}
