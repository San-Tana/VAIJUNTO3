
package vaijunto.src.Test;

import java.math.BigInteger;

import vaijunto.src.Blockchain.ServicoBlockchain;
import vaijunto.src.model.cliente;
import vaijunto.src.Server.servicosServidor;

public class VerificarReservaDireta {

    public static void main(String[] args) throws Exception {

        if (args.length < 2 || args.length > 3) {
            System.out.println(
                    "Uso: EMPRESA USUARIO [ID_GLOBAL_CORRIDA]"
            );
            return;
        }

        String empresa = args[0];
        String usuario = args[1];

        // Carrega os dados locais da empresa.
        String configuracao =
                servicosServidor.configurarEmpresa(empresa);

        if (!configuracao.startsWith("OK|")) {
            throw new IllegalStateException(configuracao);
        }

        cliente passageiro =
                servicosServidor.obterClienteLocal(usuario);

        if (passageiro == null) {
            throw new IllegalStateException(
                    "Passageiro nao encontrado."
            );
        }

        try (ServicoBlockchain blockchain = new ServicoBlockchain()) {

            // Consulta diretamente o saldo na blockchain.
            var saldo = blockchain.consultarSaldo(passageiro);

            System.out.println("\n=== SALDO NA BLOCKCHAIN ===");
            System.out.println(
                    "Carteira: " + passageiro.getEnderecoCarteira()
            );
            System.out.println(
                    "Disponivel: " + saldo.getValue1()
            );
            System.out.println(
                    "Comprometido: " + saldo.getValue2()
            );
            System.out.println(
                    "Total: " + saldo.getValue3()
            );

            // Sem ID de corrida, faz somente a consulta do saldo.
            if (args.length == 2) {
                return;
            }

            String idCorrida = args[2];

            // Recupera o identificador financeiro salvo no cadastro.
            String idReserva;
            
            if (idCorrida.matches(
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-"
                    + "[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-"
                    + "[0-9a-fA-F]{12}")) {
            
                idReserva = idCorrida;
            
            } else {
            
                idReserva =
                    passageiro.obterReservaFinanceiraDireta(idCorrida);
            }

            if (idReserva == null || idReserva.isBlank()) {
                System.out.println(
                        "\nNenhuma reserva financeira associada a essa corrida."
                );
                return;
            }

            System.out.println("\n=== RESERVA FINANCEIRA ===");
            System.out.println("ID da reserva: " + idReserva);

            var reserva =
                    blockchain.consultarReservaFinanceira(idReserva);

            System.out.println(
                    "Existe na blockchain: " + reserva.getValue4()
            );

            if (!Boolean.TRUE.equals(reserva.getValue4())) {
                return;
            }

            System.out.println(
                    "Carteira do passageiro confere: "
                    + reserva.getValue1().equalsIgnoreCase(
                            passageiro.getEnderecoCarteira()
                    )
            );

            System.out.println(
                    "Valor total: " + reserva.getValue2()
            );

            System.out.println(
                    "Quantidade de trechos: " + reserva.getValue3()
            );

            // Consulta o único trecho da corrida direta.
            var trecho = blockchain.consultarTrechoFinanceiro(
                    idReserva,
                    BigInteger.ZERO
            );

            String estado = switch (trecho.getValue4().intValue()) {
                case 0 -> "COMPROMETIDO";
                case 1 -> "PAGO";
                case 2 -> "REEMBOLSADO";
                default -> "DESCONHECIDO";
            };

            System.out.println("\n=== TRECHO FINANCEIRO ===");
            System.out.println(
                    "Carteira do motorista: " + trecho.getValue2()
            );
            System.out.println(
                    "Valor do trecho: " + trecho.getValue3()
            );
            System.out.println(
                    "Estado financeiro: " + estado
            );

            System.out.println(
                    "\nCancelamento financeiro marcado localmente: "
                    + passageiro.cancelamentoFinanceiroDiretoConfirmado(
                            idCorrida
                    )
            );

            System.out.println(
                    "Estado no historico local: "
                    + passageiro.getStatusCorrida(idCorrida)
            );
        }
    }
}
