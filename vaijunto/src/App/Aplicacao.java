package vaijunto.src.App;

import java.io.*;
import java.net.*;
import java.util.Scanner;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import vaijunto.src.model.okays;
import vaijunto.src.model.erros;

public class Aplicacao {
    private static String tokenSessao;
    private static String Usuario;
    private static boolean logado = false;

    // Variáveis dinâmicas para conexão
    private static String hostServidor = "localhost";
    private static int portaServidor = 5000;

    private static String ultimaResposta = "";
    private static List<String> ultimoHistorico = new ArrayList<>();

    public static void main(String[] args) {
        // Captura os argumentos da linha de comando, se existirem
        if (args.length > 0) hostServidor = args[0];
        if (args.length > 1) portaServidor = Integer.parseInt(args[1]);

        System.out.println("Configurado para conectar em: " + hostServidor + ":" + portaServidor);

        Scanner scan = new Scanner(System.in);
        int sair = 0;
        String opcao, resposta;

        while (sair != 1) {
            if (!logado) {
                System.out.print("""
                ------------VAIJUNTO------------
                1. Fazer login
                2. Cadastrar novo usuário
                3. Sair
                Escolher opção(Digite o número da opção): """);
                opcao = scan.nextLine().trim();
            
                if (opcao.equals("1")) {
                    String login = servicosClient.logarCliente(scan);
                    requisicao ("LOGIN|" + login);
                }
                else if (opcao.equals("2")) {
                    String usuario = servicosClient.registroNome(scan);
                    resposta = requisicao("CONSULTAR|" + usuario); // Primeiro revisa o nome de usuário para evitar duplicação
                    if (resposta.equals("OK")) {
                        String registro = servicosClient.registrarCliente(scan, usuario);
                        if (registro.startsWith("ERRO")) 
                            servicosClient.mensagensErros(registro.substring(5));
                        else requisicao("REGISTRO|" + registro);
                    }
                }
                else if (opcao.equals("3")) { sair = 1; }
            }

            else {
                System.out.print("""
                    ------------VAIJUNTO------------
                    1. Procurar corrida
                    2. Nova corrida
                    3. Histórico
                    4. Consultar saldo
                    5. Adicionar créditos
                    6. Sair
                    Escolher opção(Digite o número da opção): """);
                opcao = scan.nextLine().trim();

                if (opcao.equals("1")) {
                    String viajem = servicosClient.buscarCorrida(scan);
                    if (viajem.startsWith("ERRO")) {
                        servicosClient.mensagensErros(viajem.substring(5));
                        continue;
                    }
                    resposta = requisicao("BUSCAR|" + Usuario + "|" + viajem);
                    if (resposta.equals("OK")) {
                        System.out.print("\nDigite o ID da corrida que deseja reservar: ");
                        opcao = scan.nextLine().trim();

                        System.out.println("Dados enviados para reserva: " + opcao + ";" + viajem);

                        if (opcao.startsWith("COM")) {
                            resposta = requisicao("RESERVAR_COMPOSTA|" + Usuario + "|" + opcao);
                        }
                        else {
                            resposta = requisicao("RESERVAR|" + Usuario + "|" + opcao + ";" + viajem);
                        }
                    }
                }
                else if (opcao.equals("2")) {
                    resposta = requisicao("MOTORISTA|" + Usuario);
                    if (resposta.startsWith("ERRO")) {
                        servicosClient.mensagensErros(resposta.substring(5));
                        continue;
                    }
                    String novaViajem = servicosClient.novaViajem(scan);
                    if (novaViajem.startsWith("ERRO")) {
                        servicosClient.mensagensErros(novaViajem.substring(5));
                        continue;
                    }
                    resposta = requisicao("PUBLICAR|" + Usuario + "|" + novaViajem);
                }
                else if (opcao.equals("3")) {
                    resposta = requisicao("HISTORICO|" + Usuario);
                    if (resposta.equals("OK")) {
                        System.out.print("\nDigite o ID da corrida se deseja acessar: ");
                        String idCorrida = scan.nextLine().trim();
                        
                        if (!idCorrida.isEmpty()) {
                            System.out.print("""
                                O que deseja fazer com essa corrida?
                                1. Cancelar reserva
                                2. Concluir corrida (motorista)
                                3. Avaliar usuário
                                4. Contestar avaliação
                                5. Consultar avaliação
                                6. Consultar contestação
                                7. Consultar reputação
                                8. Iniciar corrida (motorista)
                                9. Registrar denúncia
                                10. Registrar ausência
                                11. Consultar ocorrências
                                12. Voltar

                                Escolha: """);
                        
                            opcao = scan.nextLine().trim();
                        
                            switch (opcao) {
                                case "1":
                                    resposta = requisicao(
                                        "FINALIZAR|" + Usuario + "|" + idCorrida
                                    );
                                    break;
                        
                                case "2":
                                    resposta = requisicao(
                                        "CONCLUIR|" + Usuario + "|" + idCorrida
                                    );
                                    break;
                        
                                case "3": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);
                                
                                    if (idGlobalCorrida == null) {
                                        break;
                                    }
                                
                                    System.out.print("ID global do usuário que deseja avaliar: ");
                                    String idAvaliado = scan.nextLine().trim();
                                
                                    System.out.print("Nota (1 a 5): ");
                                    String nota = scan.nextLine().trim();
                                
                                    System.out.print("Comentário: ");
                                    String comentario = scan.nextLine();
                                
                                    resposta = requisicao(
                                        "AVALIAR|" + Usuario + "|" +
                                        idGlobalCorrida + ";" + idAvaliado + ";" +
                                        nota + ";" + comentario
                                    );
                                
                                    break;
                                }
                                
                                case "4": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);
                                
                                    if (idGlobalCorrida == null) {
                                        break;
                                    }
                                
                                    System.out.print("ID global de quem realizou a avaliação: ");
                                    String idAvaliador = scan.nextLine().trim();
                                
                                    System.out.print("Motivo da contestação: ");
                                    String motivo = scan.nextLine();
                                
                                    resposta = requisicao(
                                        "CONTESTAR_AVALIACAO|" + Usuario + "|" +
                                        idGlobalCorrida + ";" + idAvaliador + ";" + motivo
                                    );
                                
                                    break;
                                }
                                
                                case "5": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);
                                
                                    if (idGlobalCorrida == null) {
                                        break;
                                    }
                                
                                    System.out.print("ID global do avaliador: ");
                                    String idAvaliador = scan.nextLine().trim();
                                
                                    System.out.print("ID global do avaliado: ");
                                    String idAvaliado = scan.nextLine().trim();
                                
                                    resposta = requisicao(
                                        "CONSULTAR_AVALIACAO|" + Usuario + "|" +
                                        idGlobalCorrida + ";" + idAvaliador + ";" + idAvaliado
                                    );
                                
                                    if (resposta.equals("OK")) {
                                        System.out.println("Dados da avaliação:");
                                        System.out.println(obterDadosResposta());
                                    }
                                
                                    break;
                                }

                                case "6": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);
                                
                                    if (idGlobalCorrida == null) {
                                        break;
                                    }
                                
                                    System.out.print("ID global do avaliador: ");
                                    String idAvaliador = scan.nextLine().trim();
                                
                                    System.out.print("ID global do avaliado: ");
                                    String idAvaliado = scan.nextLine().trim();
                                
                                    resposta = requisicao(
                                        "CONSULTAR_CONTESTACAO|" + Usuario + "|" +
                                        idGlobalCorrida + ";" + idAvaliador + ";" + idAvaliado
                                    );
                                
                                    if (resposta.equals("OK")) {
                                        System.out.println("Dados da contestação:");
                                        System.out.println(obterDadosResposta());
                                    }
                                
                                    break;
                                }
                        
                                case "7": {
                                    System.out.print("ID global do usuário: ");
                                    String idUsuario = scan.nextLine().trim();
                        
                                    resposta = requisicao(
                                        "CONSULTAR_REPUTACAO|" + Usuario + "|" + idUsuario
                                    );
                        
                                    if (resposta.equals("OK")) {
                                        servicosClient.exibirReputacao(
                                            idUsuario,
                                            obterDadosResposta()
                                        );
                                    }
                                    break;
                                }
                        
                                case "8": {
                                    resposta = requisicao(
                                        "INICIAR|" + Usuario + "|" + idCorrida
                                    );
                                    break;
                                }
                                
                                case "9": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);

                                    if (idGlobalCorrida == null) {
                                        break;
                                    }

                                    System.out.print("ID global do usuário denunciado: ");
                                    String idDenunciado = scan.nextLine().trim();

                                    System.out.print("Descrição da denúncia: ");
                                    String descricao = scan.nextLine().trim();

                                    resposta = requisicao(
                                        "REGISTRAR_DENUNCIA|" + Usuario + "|"
                                        + idGlobalCorrida + ";"
                                        + idDenunciado + ";"
                                        + descricao
                                    );

                                    break;
                                }

                                case "10": {
                                    String idGlobalCorrida =
                                        selecionarCorridaParaAvaliacao(idCorrida, scan);

                                    if (idGlobalCorrida == null) {
                                        break;
                                    }

                                    System.out.print("ID global do usuário ausente: ");
                                    String idAusente = scan.nextLine().trim();

                                    System.out.print("Descrição da ausência: ");
                                    String descricao = scan.nextLine().trim();

                                    resposta = requisicao(
                                        "REGISTRAR_AUSENCIA|" + Usuario + "|"
                                        + idGlobalCorrida + ";"
                                        + idAusente + ";"
                                        + descricao
                                    );

                                    break;
                                }

                                case "11": {

                                    System.out.print("ID global do usuário: ");

                                    String idUsuario = scan.nextLine().trim();

                                    resposta = requisicao(
                                        "CONSULTAR_OCORRENCIAS|" + Usuario + "|"
                                        + idUsuario
                                    );

                                    if (resposta.equals("OK")) {

                                        servicosClient.exibirOcorrencias(
                                                idUsuario,
                                                obterDadosResposta()
                                        );
                                    }

                                    break;
                                }

                                case "12":
                                    break;
                        
                                default:
                                    System.out.println("Opção inválida.");
                            }
                        }
                    }
                }
                
                else if (opcao.equals("4")) {
                
                    resposta = requisicao(
                        "CONSULTAR_SALDO|" + Usuario
                    );
                
                    if (resposta.equals("OK")) {
                        servicosClient.exibirSaldo(obterDadosResposta());
                    }
                }
                
                else if (opcao.equals("5")) {
                
                    String quantidade =
                            servicosClient.solicitarCreditos(scan);
                
                    if (quantidade.startsWith("ERRO|")) {
                        servicosClient.mensagensErros(
                            quantidade.substring(5)
                        );
                        continue;
                    }
                
                    resposta = requisicao(
                        "ADICIONAR_CREDITOS|" + Usuario + "|" + quantidade
                    );
                
                    if (resposta.equals("OK")) {
                
                        System.out.println(
                            "Créditos adicionados com sucesso!"
                        );
                
                        resposta = requisicao(
                            "CONSULTAR_SALDO|" + Usuario
                        );
                
                        if (resposta.equals("OK")) {
                            servicosClient.exibirSaldo(obterDadosResposta());
                        }
                    }
                }
                
                else if (opcao.equals("6")) sair = 1;
            }
        }
        
        scan.close();
    }

    private static String requisicao(String mensagem) {

        // Acrescenta o token às operações que exigem autenticação.
        if (tokenSessao != null && !tokenSessao.isBlank()) {
    
            String[] partes = mensagem.split("\\|", 3);
    
            if (partes.length >= 2
                    && !partes[0].equals("LOGIN")
                    && !partes[0].equals("REGISTRO")
                    && !partes[0].equals("CONSULTAR")) {
    
                partes[1] += ";" + tokenSessao;
    
                mensagem = partes.length == 3
                        ? partes[0] + "|" + partes[1] + "|" + partes[2]
                        : partes[0] + "|" + partes[1];
            }
        }

        try (Socket socket = new Socket(hostServidor, portaServidor)) {

            System.out.println("Conectado ao servidor!");

            // Saída: envia dados para o servidor
            PrintWriter saida = new PrintWriter(socket.getOutputStream(), true);

            // Entrada: recebe dados do servidor
            BufferedReader entrada = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            // Envia mensagem
            saida.println(mensagem);

            // Recebe resposta
            String linha = entrada.readLine();
            if (linha == null) {
                System.out.println("Servidor fechou a conexão sem enviar resposta.");
                return "ERRO";
            }

            ultimaResposta = linha;

            String resposta[] = linha.split("\\|", 3);

            if (resposta[0].equals("OK")) {
                if (resposta[1].equals(okays.USUARIO_LOGADO)
                        || resposta[1].equals(okays.USUARIO_REGISTRADO)) {
                
                    if (resposta.length < 3) {
                        return "ERRO";
                    }
                
                    String[] dadosSessao = resposta[2].split(";", 2);

                    System.out.println("\n=== DEBUG SESSÃO ===");
                    System.out.println("Separador encontrado: " + resposta[2].contains(";"));
                    System.out.println("Quantidade de campos: " + dadosSessao.length);
                    System.out.println("Usuário recebido: " +
                        (dadosSessao.length > 0 && !dadosSessao[0].isBlank()));
                    System.out.println("Token recebido: " +
                        (dadosSessao.length > 1 && !dadosSessao[1].isBlank()));

                    if (dadosSessao.length == 2) {
                        Usuario = dadosSessao[0];
                        tokenSessao = dadosSessao[1];
                        logado = true;
                    }

                    System.out.println("Estado de logado: " + logado);
                    System.out.println("====================\n");                    
                
                    if (dadosSessao.length != 2) {
                        return "ERRO";
                    }
                
                    Usuario = dadosSessao[0];
                    tokenSessao = dadosSessao[1];
                    logado = true;
                }
                else if (resposta[1].startsWith("HISTORICO_")) {
                    ultimoHistorico.clear();
                
                    if (resposta.length >= 3 && !resposta[2].isEmpty()) {
                        ultimoHistorico = new ArrayList<>(
                            Arrays.asList(resposta[2].split("~", -1))
                        );
                
                        if (resposta[1].equals("HISTORICO_PARCIAL")) {
                            System.out.println("\nAviso: histórico parcial. Alguns servidores não responderam.");
                        }
                
                        servicosClient.exibirCorridas(ultimoHistorico);
                    }
                }
                else if (resposta[1].equals(okays.CORRIDA_ENCONTRADA)) {
                    List<String> corridas = Arrays.asList(resposta[2].split("~"));
                    servicosClient.exibirCorridas(corridas);
                }
                servicosClient.mensagensOkays(resposta[1]);

                return "OK";
            }
            else if (resposta[0].equals("ERRO")) {
            
                if (resposta.length >= 2
                        && resposta[1].equals(erros.SESSAO_INVALIDA)) {
            
                    Usuario = null;
                    tokenSessao = null;
                    logado = false;
                }
            
                if (resposta.length >= 2) {
                    servicosClient.mensagensErros(resposta[1]);
                }
            }

            return "ERRO";

        } catch (IOException e) {
            System.out.println("Erro no cliente: " + e.getMessage());
            return "ERRO";
        }
    }

    private static String obterDadosResposta() {
        String[] resposta = ultimaResposta.split("\\|", 3);

        if (resposta.length < 2 || !resposta[0].equals("OK")) {
            return "";
        }

        return resposta.length == 3 ? resposta[2] : resposta[1];
    }

    private static String buscarCorridaHistorico(String idCorrida) {
        for (String registro : ultimoHistorico) {
            String[] dados = registro.split(";", 6);

            if (dados.length >= 2 && dados[1].equals(idCorrida)) {
                return registro;
            }
        }

        return null;
    }

    private static String selecionarCorridaParaAvaliacao(String idCorrida, Scanner scan) {
        String registro = buscarCorridaHistorico(idCorrida);
    
        if (registro == null) {
            System.out.println("Corrida não encontrada no histórico.");
            return null;
        }
    
        String[] dados = registro.split(";", 6);
    
        // Corrida direta: o próprio ID já pode ser utilizado.
        if (dados[0].equals("DIRETA")) {
            return dados[1];
        }
    
        // Corrida composta: precisamos escolher uma etapa.
        if (dados[0].equals("COMPOSTA")) {
            String[] etapas = dados[5].split("#", -1);
    
            System.out.println("\nEtapas disponíveis para avaliação:");
    
            for (int i = 0; i < etapas.length; i++) {
                String[] etapa = etapas[i].split(";", 7);
    
                if (etapa.length < 7) {
                    continue;
                }
    
                System.out.println(
                    (i + 1) + ". " +
                    etapa[1] + " -> " + etapa[2] +
                    " | Motorista: " + etapa[5]
                );
            }
    
            System.out.print("\nEscolha a etapa: ");
    
            try {
                int escolha = Integer.parseInt(scan.nextLine().trim());
    
                if (escolha < 1 || escolha > etapas.length) {
                    System.out.println("Etapa inválida.");
                    return null;
                }
    
                String[] etapaSelecionada =
                    etapas[escolha - 1].split(";", 7);
    
                if (etapaSelecionada.length < 7) {
                    System.out.println("Dados da etapa inválidos.");
                    return null;
                }
    
                return etapaSelecionada[0];
    
            } catch (NumberFormatException e) {
                System.out.println("Escolha inválida.");
                return null;
            }
        }
    
        return null;
    }
    
}