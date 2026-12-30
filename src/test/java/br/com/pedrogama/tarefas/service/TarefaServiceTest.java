package br.com.pedrogama.tarefas.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.pedrogama.tarefas.model.Prioridade;
import br.com.pedrogama.tarefas.model.Responsavel;
import br.com.pedrogama.tarefas.model.Situacao;
import br.com.pedrogama.tarefas.model.Tarefa;
import br.com.pedrogama.tarefas.repository.ResponsavelRepository;
import br.com.pedrogama.tarefas.repository.TarefaRepository;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TarefaServiceTest {

    private static final Long ID = 1L;
    private static final Long RESPONSAVEL_ID = 2L;
    private static final Long OUTRA_ID = 3L;

    private final LocalDate hoje = LocalDate.now(ZoneId.of("America/Fortaleza"));
    private final LocalDate ontem = hoje.minusDays(1);

    @Mock
    private TarefaRepository tarefaRepository;

    @Mock
    private ResponsavelRepository responsavelRepository;

    private TarefaService service;

    @BeforeEach
    void preparar() {
        service = new TarefaService(tarefaRepository, responsavelRepository);
    }

    @Test
    void criaTarefaEmAndamento() {
        Tarefa tarefa = novaTarefa(hoje.plusDays(5));
        responsavelExiste();

        service.criar(tarefa, RESPONSAVEL_ID, null);

        assertEquals(Situacao.EM_ANDAMENTO, tarefa.getSituacao());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoCriaComDeadlinePassado() {
        Tarefa tarefa = novaTarefa(ontem);

        RegraNegocioException erro = assertThrows(RegraNegocioException.class,
                () -> service.criar(tarefa, RESPONSAVEL_ID, null));

        assertEquals("O deadline não pode ser anterior à data de hoje.", erro.getMessage());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void criaComDeadlineHoje() {
        Tarefa tarefa = novaTarefa(hoje);
        responsavelExiste();

        service.criar(tarefa, RESPONSAVEL_ID, null);

        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void editaMantendoDeadlinePassado() {
        tarefaNoBanco(ontem, Situacao.EM_ANDAMENTO);
        responsavelExiste();
        Tarefa editada = tarefaExistente(ontem, Situacao.EM_ANDAMENTO);
        editada.setTitulo("Novo título");

        service.atualizar(editada, RESPONSAVEL_ID, null);

        verify(tarefaRepository).salvar(editada);
    }

    @Test
    void naoEditaTrocandoParaDeadlinePassado() {
        tarefaNoBanco(hoje.plusDays(5), Situacao.EM_ANDAMENTO);
        Tarefa editada = tarefaExistente(ontem, Situacao.EM_ANDAMENTO);

        RegraNegocioException erro = assertThrows(RegraNegocioException.class,
                () -> service.atualizar(editada, RESPONSAVEL_ID, null));

        assertEquals("O deadline não pode ser anterior à data de hoje.", erro.getMessage());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void concluiTarefa() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);

        service.concluir(ID);

        assertEquals(Situacao.CONCLUIDA, tarefa.getSituacao());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoConcluiDuasVezes() {
        tarefaNoBanco(hoje, Situacao.CONCLUIDA);

        assertThrows(RegraNegocioException.class, () -> service.concluir(ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void recusaOperacaoComTarefaInexistente() {
        when(tarefaRepository.buscarPorId(ID)).thenReturn(Optional.empty());
        Tarefa tarefa = tarefaExistente(hoje, Situacao.EM_ANDAMENTO);

        assertThrows(RegraNegocioException.class, () -> service.buscar(ID));
        assertThrows(RegraNegocioException.class, () -> service.atualizar(tarefa, RESPONSAVEL_ID, null));
        assertThrows(RegraNegocioException.class, () -> service.concluir(ID));
        assertThrows(RegraNegocioException.class, () -> service.excluir(ID));

        verify(tarefaRepository, never()).salvar(any());
        verify(tarefaRepository, never()).excluir(any());
    }

    @Test
    void atrasadaSomenteEmAndamentoEComDeadlinePassado() {
        assertTrue(service.estaAtrasada(tarefaExistente(ontem, Situacao.EM_ANDAMENTO)));
        assertFalse(service.estaAtrasada(tarefaExistente(hoje, Situacao.EM_ANDAMENTO)));
        assertFalse(service.estaAtrasada(tarefaExistente(ontem, Situacao.CONCLUIDA)));
    }

    @Test
    void bloqueiaGuardandoOMotivo() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);

        service.bloquear(ID, "  Aguardando o cliente  ", null);

        assertTrue(tarefa.isBloqueada());
        assertEquals("Aguardando o cliente", tarefa.getMotivoBloqueio());
        assertEquals(Situacao.EM_ANDAMENTO, tarefa.getSituacao());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoBloqueiaSemMotivoNemTarefa() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, null, null));
        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, "   ", null));

        assertFalse(tarefa.isBloqueada());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void limitaOMotivoEm500Caracteres() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, "a".repeat(501), null));
        verify(tarefaRepository, never()).salvar(any());

        service.bloquear(ID, "a".repeat(500), null);
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoBloqueiaTarefaConcluida() {
        tarefaNoBanco(hoje, Situacao.CONCLUIDA);

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, "Aguardando o cliente", null));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void naoBloqueiaDuasVezes() {
        Tarefa tarefa = tarefaBloqueadaNoBanco();

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, "Outro motivo", null));

        assertEquals("Aguardando o cliente", tarefa.getMotivoBloqueio());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void desbloqueiaApagandoOMotivo() {
        Tarefa tarefa = tarefaBloqueadaNoBanco();

        service.desbloquear(ID);

        assertFalse(tarefa.isBloqueada());
        assertNull(tarefa.getMotivoBloqueio());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoDesbloqueiaTarefaQueNaoEstaBloqueada() {
        tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);

        assertThrows(RegraNegocioException.class, () -> service.desbloquear(ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void naoConcluiTarefaBloqueada() {
        Tarefa tarefa = tarefaBloqueadaNoBanco();

        RegraNegocioException erro = assertThrows(RegraNegocioException.class, () -> service.concluir(ID));

        assertEquals("Esta tarefa está bloqueada. Desbloqueie antes de concluir.", erro.getMessage());
        assertEquals(Situacao.EM_ANDAMENTO, tarefa.getSituacao());
        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void editarMantemOBloqueio() {
        tarefaBloqueadaNoBanco();
        responsavelExiste();
        // A tela de edição foi aberta antes do bloqueio, então não conhece o motivo.
        Tarefa editada = tarefaExistente(hoje, Situacao.EM_ANDAMENTO);

        service.atualizar(editada, RESPONSAVEL_ID, null);

        assertEquals("Aguardando o cliente", editada.getMotivoBloqueio());
        verify(tarefaRepository).salvar(editada);
    }

    @Test
    void naoBloqueiaNemDesbloqueiaTarefaInexistente() {
        when(tarefaRepository.buscarPorId(ID)).thenReturn(Optional.empty());

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, "Aguardando o cliente", null));
        assertThrows(RegraNegocioException.class, () -> service.desbloquear(ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void criaTarefaQueDependeDeOutra() {
        Tarefa outra = outraNoBanco(Situacao.EM_ANDAMENTO);
        Tarefa tarefa = novaTarefa(hoje);
        responsavelExiste();

        service.criar(tarefa, RESPONSAVEL_ID, OUTRA_ID);

        assertEquals(outra, tarefa.getDependeDe());
        assertTrue(tarefa.isBloqueada());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void bloqueiaEscolhendoOutraTarefaSemMotivo() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        Tarefa outra = outraNoBanco(Situacao.EM_ANDAMENTO);

        service.bloquear(ID, "", OUTRA_ID);

        assertTrue(tarefa.isBloqueada());
        assertEquals(outra, tarefa.getDependeDe());
        assertNull(tarefa.getMotivoBloqueio());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoBloqueiaEsperandoTarefaJaConcluida() {
        tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        outraNoBanco(Situacao.CONCLUIDA);

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, null, OUTRA_ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void soConcluiDepoisDaTarefaDeQueDepende() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        Tarefa outra = outraTarefa(Situacao.EM_ANDAMENTO);
        tarefa.setDependeDe(outra);

        RegraNegocioException erro = assertThrows(RegraNegocioException.class, () -> service.concluir(ID));
        assertEquals("Esta tarefa depende da tarefa 3, que ainda não foi concluída.", erro.getMessage());
        verify(tarefaRepository, never()).salvar(any());

        outra.setSituacao(Situacao.CONCLUIDA);
        service.concluir(ID);

        assertEquals(Situacao.CONCLUIDA, tarefa.getSituacao());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void naoDeixaDuasTarefasEsperandoUmaPelaOutra() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        outraNoBanco(Situacao.EM_ANDAMENTO).setDependeDe(tarefa);

        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, null, OUTRA_ID));
        assertThrows(RegraNegocioException.class, () -> service.bloquear(ID, null, ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void desbloqueiaApagandoADependencia() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        tarefa.setDependeDe(outraTarefa(Situacao.EM_ANDAMENTO));

        service.desbloquear(ID);

        assertFalse(tarefa.isBloqueada());
        assertNull(tarefa.getDependeDe());
        verify(tarefaRepository).salvar(tarefa);
    }

    @Test
    void tarefaConcluidaNaoPassaADependerDeOutra() {
        tarefaNoBanco(hoje, Situacao.CONCLUIDA);
        outraNoBanco(Situacao.EM_ANDAMENTO);
        responsavelExiste();
        Tarefa editada = tarefaExistente(hoje, Situacao.CONCLUIDA);

        assertThrows(RegraNegocioException.class, () -> service.atualizar(editada, RESPONSAVEL_ID, OUTRA_ID));

        verify(tarefaRepository, never()).salvar(any());
    }

    @Test
    void naoExcluiTarefaQueOutraEstaEsperando() {
        tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        when(tarefaRepository.temTarefaEsperando(ID)).thenReturn(true);

        assertThrows(RegraNegocioException.class, () -> service.excluir(ID));

        verify(tarefaRepository, never()).excluir(any());
    }

    private Tarefa novaTarefa(LocalDate deadline) {
        Tarefa tarefa = new Tarefa();
        tarefa.setTitulo("Estudar JSF");
        tarefa.setPrioridade(Prioridade.MEDIA);
        tarefa.setDeadline(deadline);
        return tarefa;
    }

    private Tarefa tarefaExistente(LocalDate deadline, Situacao situacao) {
        Tarefa tarefa = novaTarefa(deadline);
        tarefa.setId(ID);
        tarefa.setSituacao(situacao);
        return tarefa;
    }

    private Tarefa tarefaNoBanco(LocalDate deadline, Situacao situacao) {
        Tarefa tarefa = tarefaExistente(deadline, situacao);
        when(tarefaRepository.buscarPorId(ID)).thenReturn(Optional.of(tarefa));
        return tarefa;
    }

    private Tarefa tarefaBloqueadaNoBanco() {
        Tarefa tarefa = tarefaNoBanco(hoje, Situacao.EM_ANDAMENTO);
        tarefa.setMotivoBloqueio("Aguardando o cliente");
        return tarefa;
    }

    private Tarefa outraTarefa(Situacao situacao) {
        Tarefa outra = tarefaExistente(hoje, situacao);
        outra.setId(OUTRA_ID);
        return outra;
    }

    private Tarefa outraNoBanco(Situacao situacao) {
        Tarefa outra = outraTarefa(situacao);
        when(tarefaRepository.buscarPorId(OUTRA_ID)).thenReturn(Optional.of(outra));
        return outra;
    }

    private void responsavelExiste() {
        when(responsavelRepository.buscarPorId(RESPONSAVEL_ID)).thenReturn(Optional.of(new Responsavel()));
    }
}
