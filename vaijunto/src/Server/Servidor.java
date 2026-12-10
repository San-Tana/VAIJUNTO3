package vaijunto.src.Server;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;

import vaijunto.src.model.erros;
import vaijunto.src.model.identificadorGlobal;
import vaijunto.src.model.okays;
import vaijunto.src.model.cliente;
import vaijunto.src.Blockchain.ServicoBlockchain;

public class Servidor {

    private static Consorcio consorcio;

    public static void main(String[] args) {
        String empresa = args.length > 0 ? args[0] : "EMP_A";

        String respostaConfig = servicosServidor.configurarEmpresa(empresa);

        if (respostaConfig.startsWith("ERRO")) {
            System.out.println(respostaConfig);
            return;
        }
        
        int portaTCP = args.length > 1
                ? Integer.parseInt(args[1]) : 5000;
        int portaREST = args.length > 2
                ? Integer.parseInt(args[2]) : 8081;

        List<URI> parceiros = new ArrayList<>();

        if (args.length > 3 && !args[3].isBlank()) {
            for (String endereco : args[3].split(",")) {
                parceiros.add(URI.create(endereco));
            }
        }

        try {
            consorcio = new Consorcio(empresa, portaREST, parceiros);
            servicosServidor.configurarReservasCompostas(consorcio.obterMapaReservasCompostas());
            servicosServidor.configurarConsorcio(consorcio);

        } catch (IOException e) {
            System.out.println("Erro iniciando REST: "
                    + e.getMessage());
            return;
        }

        // Cria um conjunto de threads que poderão atender clientes simultaneamente.
        ExecutorService executor = Executors.newFixedThreadPool(10);

        try (ServerSocket servidor = new ServerSocket(portaTCP)) {

            System.out.println("Servidor iniciado." +
                "\nEmpresa: " + empresa +
                "\nTCP: " + portaTCP +
                "\nREST: " + portaREST);

            // O servidor fica continuamente aceitando clientes.
            while (true) {

                // Fica esperando até algum cliente se conectar.
                Socket cliente = servidor.accept();

                System.out.println("Novo cliente conectado!");

                // Entrega o atendimento desse cliente para uma thread do ExecutorService.
                executor.submit(() -> atenderCliente(cliente));
            }

        } catch (IOException e) {

            System.out.println("Erro no servidor: " + e.getMessage());

        } finally {

            // Encerra o ExecutorService quando o servidor terminar.
            executor.shutdown();
        }
    }


    // Método responsável por conversar com um cliente específico.
    private static void atenderCliente(Socket cliente) {
        try (Socket socket = cliente;
            BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            PrintWriter saida = new PrintWriter(socket.getOutputStream(), true)) {
            
            String mensagem = entrada.readLine();
            if (mensagem == null) return;

            String operacao[] = mensagem.split("\\|", 3);
            if (operacao.length < 2) {
                saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                return;
            }
            
            String comando = operacao[0];
            String usuario = operacao[1];

            switch (comando) {
                case "LOGIN":
                    saida.println(servicosServidor.login(usuario));
                    break;

                case "REGISTRO":
                    saida.println(servicosServidor.registro(usuario));
                    break;

                case "CONSULTAR":
                    saida.println(servicosServidor.existeUsuario(usuario));
                    break;

                case "MOTORISTA":
                    saida.println(servicosServidor.usuarioMotorista(usuario));
                    break;

                case "HISTORICO":
                    saida.println(consorcio.historico(identificadorGlobal.gerar(consorcio.empresa(), usuario)));
                    break;

                case "BUSCAR":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.BUSCA_INVALIDA);
                    } else {
                        saida.println(consorcio.buscar(operacao[2]));
                    }
                    break;

                case "PUBLICAR":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }

                    String respostaPublicacao = servicosServidor.publicarCorrida(usuario, operacao[2]);

                    saida.println(respostaPublicacao);

                    if (respostaPublicacao.startsWith("OK")) {
                        consorcio.publicou();
                    }

                    break;

                case "RESERVAR":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }

                    String[] dadosReserva = operacao[2].split(";", -1);

                    if (dadosReserva.length != 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }

                    String id = dadosReserva[0];
                    String origem = dadosReserva[1];
                    String destino = dadosReserva[2];

                    try {
                        String resultado = consorcio.reservarDireta(usuario, id, origem, destino);

                        System.out.println("Resposta da reserva: " + resultado);
                        saida.println(resultado);

                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                    break;
                    
                case "RESERVAR_COMPOSTA":
                    if (operacao.length < 3 || usuario == null || usuario.isBlank()
                        || operacao[2] == null || operacao[2].isBlank()) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }

                    try {
                        String resultado = consorcio.reservarComposta(
                            usuario,
                            operacao[2]
                        );

                        System.out.println("Resposta da reserva composta: " + resultado);
                        saida.println(resultado);

                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }

                    break;

                case "CONCLUIR":
                    if (operacao.length < 3 || operacao[2].isBlank()) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        String idGlobal = operacao[2];
                
                        String empresaCorrida =
                            identificadorGlobal.obterEmpresa(idGlobal);
                
                        String idLocal =
                            identificadorGlobal.obterIdLocal(idGlobal);
                
                        if (!consorcio.empresa().equals(empresaCorrida)) {
                            saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                            break;
                        }
                
                        saida.println(
                            servicosServidor.concluirCorridaMotorista(
                                usuario,
                                idLocal,
                                idGlobal
                            )
                        );
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;

                case "AVALIAR":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    String[] dadosAvaliacao = operacao[2].split(";", 4);
                
                    if (dadosAvaliacao.length != 4) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        cliente avaliador =
                            servicosServidor.obterClienteLocal(usuario);
                
                        if (avaliador == null) {
                            saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                            break;
                        }
                
                        String idGlobalCorrida = dadosAvaliacao[0];
                        String idGlobalAvaliado = dadosAvaliacao[1];
                        int nota = Integer.parseInt(dadosAvaliacao[2]);
                        String comentario = dadosAvaliacao[3];
                
                        try (ServicoBlockchain blockchain =
                                servicosServidor.criarBlockchain()) {
                
                            blockchain.registrarAvaliacao(
                                avaliador,
                                idGlobalCorrida,
                                idGlobalAvaliado,
                                nota,
                                comentario
                            );
                        }
                
                        saida.println("OK|" + okays.AVALIACAO_REGISTRADA);
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;

                case "CONTESTAR_AVALIACAO":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    String[] dadosContestacao = operacao[2].split(";", 3);
                
                    if (dadosContestacao.length != 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        cliente avaliado =
                            servicosServidor.obterClienteLocal(usuario);
                
                        if (avaliado == null) {
                            saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                            break;
                        }
                
                        String idGlobalCorrida = dadosContestacao[0];
                        String idGlobalAvaliador = dadosContestacao[1];
                        String motivo = dadosContestacao[2];
                
                        try (ServicoBlockchain blockchain =
                                servicosServidor.criarBlockchain()) {
                
                            String enderecoAvaliador =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalAvaliador
                                );
                
                            blockchain.contestarAvaliacao(
                                avaliado,
                                idGlobalCorrida,
                                enderecoAvaliador,
                                motivo
                            );
                        }
                
                        saida.println("OK|" + okays.CONTESTACAO_REGISTRADA);
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;

                case "CONSULTAR_AVALIACAO":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    String[] dadosConsultaAvaliacao = operacao[2].split(";", 3);
                
                    if (dadosConsultaAvaliacao.length != 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        String idGlobalCorrida = dadosConsultaAvaliacao[0];
                        String idGlobalAvaliador = dadosConsultaAvaliacao[1];
                        String idGlobalAvaliado = dadosConsultaAvaliacao[2];
                
                        try (ServicoBlockchain blockchain =
                                servicosServidor.criarBlockchain()) {
                
                            String enderecoAvaliador =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalAvaliador
                                );
                
                            String enderecoAvaliado =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalAvaliado
                                );
                
                            var avaliacao = blockchain.consultarAvaliacao(
                                idGlobalCorrida,
                                enderecoAvaliador,
                                enderecoAvaliado
                            );
                
                            saida.println(
                                "OK|" + new com.google.gson.Gson().toJson(avaliacao)
                            );
                        }
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;
                
                case "CONSULTAR_CONTESTACAO":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    String[] dadosConsultaContestacao = operacao[2].split(";", 3);
                
                    if (dadosConsultaContestacao.length != 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        String idGlobalCorrida = dadosConsultaContestacao[0];
                        String idGlobalAvaliador = dadosConsultaContestacao[1];
                        String idGlobalAvaliado = dadosConsultaContestacao[2];
                
                        try (ServicoBlockchain blockchain =
                                servicosServidor.criarBlockchain()) {
                
                            String enderecoAvaliador =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalAvaliador
                                );
                
                            String enderecoAvaliado =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalAvaliado
                                );
                
                            var contestacao =
                                blockchain.consultarContestacaoAvaliacao(
                                    idGlobalCorrida,
                                    enderecoAvaliador,
                                    enderecoAvaliado
                                );
                
                            saida.println(
                                "OK|" + new com.google.gson.Gson().toJson(contestacao)
                            );
                        }
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;
                
                case "CONSULTAR_REPUTACAO":
                    if (operacao.length < 3 || operacao[2].isBlank()) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }
                
                    try {
                        String idGlobalUsuario = operacao[2];
                
                        try (ServicoBlockchain blockchain =
                                servicosServidor.criarBlockchain()) {
                
                            String enderecoUsuario =
                                blockchain.consultarEnderecoPorIdGlobal(
                                    idGlobalUsuario
                                );
                
                            var reputacao =
                                blockchain.consultarReputacao(enderecoUsuario);
                
                            saida.println(
                                "OK|" + new com.google.gson.Gson().toJson(reputacao)
                            );
                        }
                
                    } catch (Exception e) {
                        e.printStackTrace();
                        saida.println("ERRO|" + erros.FALHA_INTERNA);
                    }
                
                    break;
                
                

                case "FINALIZAR":
                    if (operacao.length < 3) {
                        saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
                        break;
                    }

                    String idCancelamento = operacao[2];
                    String respostaCancelamento;

                    // Cancelamento de itinerário composto.
                    if (idCancelamento.startsWith("COM")) {

                        respostaCancelamento = consorcio.cancelarComposta(
                            usuario,
                            idCancelamento
                        );

                    } else {

                        // Cancelamento de corrida direta.
                        respostaCancelamento =
                            consorcio.cancelarDireta(usuario, idCancelamento);
                    }

                    if (respostaCancelamento.startsWith("OK")) {
                        consorcio.publicou();
                    }

                    saida.println(respostaCancelamento);
                    break;

                default:
                    saida.println("ERRO|" + erros.MENSAGEM_INVALIDA);
            }
            
        } catch (Exception e) {
            System.out.println("Erro ao atender cliente: ");
            e.printStackTrace();
        }
    }
}