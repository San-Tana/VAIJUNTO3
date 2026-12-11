
package vaijunto.src.model;

import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;

public class cliente {

    public enum StatusHistorico {
        PUBLICADA,
        RESERVADA,
        CONCLUIDA,
        CANCELADA_POR_PASSAGEIRO,
        CANCELADA_POR_MOTORISTA
    }

    // Identidade da conta
    private String usuario;
    private String senha;
    private String cpf;
    private final String empresa;

    public motorista veiculo;

    // Histórico local de corridas
    private Map<String, StatusHistorico> corridas;

    // Identificadores das reservas financeiras de corridas diretas.
    private Map<String, String> reservasFinanceirasDiretas;

    // Corridas cujo cancelamento financeiro já foi confirmado.
    private Set<String> cancelamentosFinanceirosDiretos;

    // Identidade permanente na blockchain
    private String idIdentidade;

    // Dados públicos e referência da carteira
    private String enderecoCarteira;
    private String caminhoCarteira;
    

    public cliente(
            String usuario,
            String senha,
            String cpf,
            String empresa
    ) {
        this.usuario = usuario;
        this.senha = senha;
        this.cpf = cpf;
        this.empresa = empresa;

        this.idIdentidade = UUID.randomUUID().toString();
        this.corridas = new HashMap<>();
    }

    public cliente(
            String usuario,
            String senha,
            String cpf,
            String empresa,
            motorista veiculo
    ) {
        this(usuario, senha, cpf, empresa);
        this.veiculo = veiculo;
    }

    public String getUsuario() { return usuario; }
    public String getSenha() { return senha; }
    public String getCpf() { return cpf; }
    public String getEmpresa() { return empresa; }
    public String getIdIdentidade() { return idIdentidade; }
    public motorista getVeiculo() { return veiculo; }

    public String getEnderecoCarteira() {
        return enderecoCarteira;
    }

    public String getCaminhoCarteira() {
        return caminhoCarteira;
    }

    public String getIdGlobal() {
        return identificadorGlobal.gerar(empresa, usuario);
    }

    public void garantirIdentidade() {
        if (idIdentidade == null || idIdentidade.isBlank()) {
            idIdentidade = UUID.randomUUID().toString();
        }
    }

    public void setCarteira(
            String enderecoCarteira,
            String caminhoCarteira
    ) {
        if (enderecoCarteira == null || enderecoCarteira.isBlank()
                || caminhoCarteira == null || caminhoCarteira.isBlank()) {
            throw new IllegalArgumentException(
                    "Dados da carteira inválidos."
            );
        }

        this.enderecoCarteira = enderecoCarteira;
        this.caminhoCarteira = caminhoCarteira;
    }

    public void setUsuario(String novo) {
        this.usuario = novo;
    }

    public void setSenha(String nova) {
        this.senha = nova;
    }

    public void addCorrida(String id, StatusHistorico status) {
        corridas.put(id, status);
    }

    public Map<String, StatusHistorico> getCorridas() {
        return Collections.unmodifiableMap(corridas);
    }

    public StatusHistorico getStatusCorrida(String ID) {
        return corridas.get(ID);
    }

    // Inicializa os campos caso o cliente tenha sido carregado
    // de um JSON antigo que ainda não possuía essas informações.
    private void garantirControleFinanceiroDireto() {

        if (reservasFinanceirasDiretas == null) {
            reservasFinanceirasDiretas = new HashMap<>();
        }

        if (cancelamentosFinanceirosDiretos == null) {
            cancelamentosFinanceirosDiretos = new HashSet<>();
        }
    }

    // Associa uma corrida direta ao seu identificador financeiro.
    public void registrarReservaFinanceiraDireta(
            String idCorrida,
            String idReserva
    ) {

        garantirControleFinanceiroDireto();

        reservasFinanceirasDiretas.put(idCorrida, idReserva);

        // Uma nova reserva inicia um novo ciclo de cancelamento.
        cancelamentosFinanceirosDiretos.remove(idCorrida);
    }

    public String obterReservaFinanceiraDireta(String idCorrida) {

        garantirControleFinanceiroDireto();

        return reservasFinanceirasDiretas.get(idCorrida);
    }

    public boolean cancelamentoFinanceiroDiretoConfirmado(
            String idCorrida
    ) {

        garantirControleFinanceiroDireto();

        return cancelamentosFinanceirosDiretos.contains(idCorrida);
    }

    public void marcarCancelamentoFinanceiroDireto(String idCorrida) {

        garantirControleFinanceiroDireto();

        cancelamentosFinanceirosDiretos.add(idCorrida);
    }

    public void atualizarStatusCorrida(
            String ID,
            StatusHistorico novoStatus
    ) {
        if (corridas.containsKey(ID)) {
            corridas.put(ID, novoStatus);
        }
    }

    // Usada em caso de falha de reserva
    public void removerCorrida(String id) {
        corridas.remove(id);
    }

    @Override
    public String toString() {
        String resultado = idIdentidade + ";"
                + usuario + ";"
                + empresa + ";"
                + veiculo;

        if (!corridas.isEmpty()) {
            resultado += ";"
                    + String.join("&", corridas.keySet());
        }

        return resultado;
    }
}
